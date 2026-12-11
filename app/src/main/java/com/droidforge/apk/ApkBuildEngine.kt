package com.droidforge.apk

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.X509Certificate
import java.security.MessageDigest
import java.util.zip.ZipFile
import java.util.Locale
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import com.android.apksig.ApkSigner
import com.android.apksig.ApkVerifier

 data class ApkBuildResult(
    val unsignedApk: File,
    val entryCount: Int,
    val replacedDexEntries: List<String>,
    val preservedBinaryXmlEntries: List<String>,
    val warnings: List<String>,
    val validation: ApkArchiveValidation
)

data class ApkArchiveValidation(
    val entryCount: Int,
    val dexEntryCount: Int,
    val manifestSize: Long,
    val duplicateEntries: Boolean
)

data class ApkSignatureReport(
    val apk: File,
    val verified: Boolean,
    val v1: Boolean,
    val v2: Boolean,
    val v3: Boolean,
    val signerSubject: String?,
    val signerIssuer: String?,
    val certificateSerialHex: String?,
    val certificateValidFrom: String?,
    val certificateValidUntil: String?,
    val certificateValidNow: Boolean?,
    val certificateSha256: String?,
    val errors: List<String>,
    val warnings: List<String>
)

/**
 * Safe workspace APK repackager for DroidForge v0.9.0.
 * It restores original compiled AXML from .droidforge-original, includes user-replaced
 * non-XML resources and swaps in the latest assembled DEX outputs where available.
 * Text XML source edits and resources.arsc edits are not compiled in this release.
 */
object ApkBuildEngine {
    private const val MAX_ENTRIES = 30_000
    private const val MAX_TOTAL_BYTES = 1_500L * 1024L * 1024L
    private const val BUFFER_SIZE = 64 * 1024
    private val internalDirectories = setOf(
        ".droidforge-original", ".droidforge-smali", ".droidforge-backups",
        "dex-output", "build-output", ".git"
    )

    fun buildUnsigned(projectRoot: File): ApkBuildResult {
        require(projectRoot.isDirectory) { "APK project directory does not exist." }
        val manifest = File(projectRoot, "AndroidManifest.xml")
        val originalManifest = File(projectRoot, ".droidforge-original/AndroidManifest.axml")
        require(originalManifest.isFile || ResourceEngineering.isCompiledBinaryXml(manifest)) {
            "The original compiled AndroidManifest.xml is missing. Decode the original APK again before building."
        }

        val files = projectRoot.walkTopDown()
            .onEnter { dir ->
                dir == projectRoot || dir.name !in internalDirectories && !dir.name.startsWith(".droidforge-")
            }
            .filter { it.isFile }
            .filterNot { isWorkspaceTemporaryFile(it) }
            .filter { file -> runCatching { file.canonicalPath.startsWith(projectRoot.canonicalPath + File.separator) }.getOrDefault(false) }
            .toList()
        require(files.size <= MAX_ENTRIES) { "Project contains more than $MAX_ENTRIES files." }

        val dexReplacements = findAssembledDexReplacements(projectRoot)
        val outputDir = File(projectRoot, "build-output").apply { mkdirs() }
        val output = uniqueOutput(outputDir, "${projectRoot.name}-unsigned", "apk")
        val preservedXml = mutableListOf<String>()
        val replacedDex = mutableListOf<String>()
        val warnings = mutableListOf<String>()
        var totalBytes = 0L
        var count = 0

        try {
            ZipOutputStream(BufferedOutputStream(FileOutputStream(output), BUFFER_SIZE)).use { zip ->
                files.sortedBy { it.relativeTo(projectRoot).invariantSeparatorsPath }.forEach { file ->
                    val relative = file.relativeTo(projectRoot).invariantSeparatorsPath
                    if (shouldSkipSignatureEntry(relative)) return@forEach
                    val source = when {
                        relative == "AndroidManifest.xml" -> {
                            if (originalManifest.isFile) preservedXml += "AndroidManifest.xml"
                            originalManifest.takeIf { it.isFile } ?: file
                        }
                        relative.startsWith("res/") && relative.endsWith(".xml", true) -> {
                            val backup = File(projectRoot, ".droidforge-original/$relative")
                            when {
                                backup.isFile -> {
                                    preservedXml += relative
                                    backup
                                }
                                ResourceEngineering.isCompiledBinaryXml(file) -> file
                                else -> error("Original compiled XML backup is missing for $relative. Re-decode the original APK before building.")
                            }
                        }
                        relative.endsWith(".xml", true) -> {
                            val backup = File(projectRoot, ".droidforge-original/$relative")
                            if (backup.isFile && ResourceEngineering.isCompiledBinaryXml(backup)) {
                                preservedXml += relative
                                backup
                            } else {
                                file
                            }
                        }
                        relative.endsWith(".dex", true) -> dexReplacements[relative]?.also { replacedDex += relative } ?: file
                        else -> file
                    }
                    totalBytes += source.length()
                    require(totalBytes <= MAX_TOTAL_BYTES) { "Project exceeds the 1.5 GB build safety limit." }
                    val entry = ZipEntry(relative).apply { time = file.lastModified().coerceAtLeast(0L) }
                    if (relative.startsWith("lib/") && relative.endsWith(".so", true)) {
                        val crc = CRC32()
                        source.inputStream().buffered().use { input ->
                            val buffer = ByteArray(BUFFER_SIZE)
                            while (true) {
                                val read = input.read(buffer)
                                if (read < 0) break
                                crc.update(buffer, 0, read)
                            }
                        }
                        entry.method = ZipEntry.STORED
                        entry.size = source.length()
                        entry.compressedSize = source.length()
                        entry.crc = crc.value
                    } else {
                        entry.method = ZipEntry.DEFLATED
                    }
                    zip.putNextEntry(entry)
                    BufferedInputStream(FileInputStream(source), BUFFER_SIZE).use { input ->
                        input.copyTo(zip, BUFFER_SIZE)
                    }
                    zip.closeEntry()
                    count++
                }
            }
            require(count > 0 && output.length() > 0L) { "APK packaging produced an empty archive." }
            val validation = validateBuiltApk(output)
            warnings += "Edited text XML is not compiled into binary AXML by this build; original compiled XML is restored."
            warnings += "resources.arsc is preserved unchanged; full resource-table recompilation is not included."
            if (replacedDex.isEmpty()) warnings += "No assembled DEX replacement was found; original DEX files were included."
            return ApkBuildResult(output, count, replacedDex, preservedXml, warnings, validation)
        } catch (error: Exception) {
            output.delete()
            throw error
        }
    }

    /** Validates the generated ZIP/APK container before reporting a successful build. */
    fun validateBuiltApk(apk: File): ApkArchiveValidation {
        require(apk.isFile && apk.length() > 0L) { "Built APK is missing or empty." }
        ZipFile(apk).use { zip ->
            val names = HashSet<String>()
            var entries = 0
            var dexEntries = 0
            var manifestSize = -1L
            val enumeration = zip.entries()
            while (enumeration.hasMoreElements()) {
                val entry = enumeration.nextElement()
                entries++
                require(entries <= MAX_ENTRIES) { "Built APK contains too many ZIP entries." }
                val name = entry.name.replace('\\', '/')
                require(!name.startsWith('/') && !name.split('/').any { it == ".." || it == "." }) {
                    "Built APK contains an unsafe ZIP path: $name"
                }
                require(names.add(name)) { "Built APK contains a duplicate ZIP entry: $name" }
                require(!name.startsWith(".droidforge-")) { "Internal DroidForge workspace data was included in the APK: $name" }
                if (name.endsWith(".dex", ignoreCase = true)) dexEntries++
                if (name == "AndroidManifest.xml") manifestSize = entry.size
            }
            require(manifestSize > 0L) { "Built APK does not contain a valid AndroidManifest.xml entry." }
            return ApkArchiveValidation(entries, dexEntries, manifestSize, duplicateEntries = false)
        }
    }

    private fun isWorkspaceTemporaryFile(file: File): Boolean {
        val name = file.name.lowercase(Locale.ROOT)
        return name == ".nomedia" ||
            name.endsWith(".droidforge-backup") ||
            name.endsWith(".droidforge-tmp") ||
            name.endsWith(".droidforge-new") ||
            name.endsWith(".droidforge-restore") ||
            name.startsWith(".droidforge-")
    }

    private fun findAssembledDexReplacements(projectRoot: File): Map<String, File> {
        val dexOutput = File(projectRoot, "dex-output")
        if (!dexOutput.isDirectory) return emptyMap()
        val smaliRoot = File(projectRoot, ".droidforge-smali")
        if (!smaliRoot.isDirectory) return emptyMap()
        val result = linkedMapOf<String, File>()
        val resultTimes = linkedMapOf<String, Long>()
        smaliRoot.listFiles().orEmpty().filter { it.isDirectory }.forEach { smaliDir ->
            val marker = File(smaliDir, ".droidforge-source-dex")
            val sourcePath = runCatching { marker.readText(Charsets.UTF_8).trim() }.getOrNull()
                ?.takeIf { it.isNotBlank() } ?: return@forEach
            val source = File(sourcePath)
            if (!source.isFile || !source.canonicalPath.startsWith(projectRoot.canonicalPath + File.separator)) return@forEach
            val prefix = "${smaliDir.name}-rebuilt"
            val rebuilt = dexOutput.listFiles().orEmpty()
                .filter { it.isFile && it.extension.equals("dex", true) && (it.nameWithoutExtension == prefix || it.nameWithoutExtension.startsWith("$prefix-")) }
                .maxByOrNull { it.lastModified() } ?: return@forEach
            val relative = source.relativeTo(projectRoot).invariantSeparatorsPath
            if (rebuilt.lastModified() >= (resultTimes[relative] ?: Long.MIN_VALUE)) {
                result[relative] = rebuilt
                resultTimes[relative] = rebuilt.lastModified()
            }
        }
        return result
    }

    private fun shouldSkipSignatureEntry(path: String): Boolean {
        if (!path.startsWith("META-INF/", true)) return false
        val name = path.substringAfterLast('/').uppercase(Locale.ROOT)
        return name == "MANIFEST.MF" || name.endsWith(".SF") || name.endsWith(".RSA") ||
            name.endsWith(".DSA") || name.endsWith(".EC") || name.startsWith("SIG-")
    }

    private fun uniqueOutput(directory: File, base: String, extension: String): File {
        var output = File(directory, "$base.$extension")
        var suffix = 2
        while (output.exists()) {
            output = File(directory, "$base-$suffix.$extension")
            suffix++
        }
        return output
    }
}

/** Imports JKS/PKCS12 keystores only for the duration of the signing operation. */
object ApkSigningEngine {
    fun sign(
        inputApk: File,
        outputApk: File,
        keyStoreFile: File,
        storePassword: CharArray,
        alias: String,
        keyPassword: CharArray,
        keyStoreType: String
    ): File {
        require(inputApk.isFile && inputApk.length() > 0L) { "Unsigned APK does not exist." }
        require(keyStoreFile.isFile) { "Keystore file does not exist." }
        require(alias.isNotBlank()) { "Enter the keystore alias." }
        try {
            val keyStore = KeyStore.getInstance(keyStoreType)
            keyStoreFile.inputStream().buffered().use { keyStore.load(it, storePassword) }
            require(keyStore.containsAlias(alias)) { "Keystore alias '$alias' was not found." }
            val key = keyStore.getKey(alias, if (keyPassword.isNotEmpty()) keyPassword else storePassword) as? PrivateKey
                ?: error("The selected alias does not contain a private signing key.")
            val chain = keyStore.getCertificateChain(alias)?.mapNotNull { it as? X509Certificate }
                ?: listOfNotNull(keyStore.getCertificate(alias) as? X509Certificate)
            require(chain.isNotEmpty()) { "No X.509 certificate was found for this alias." }

            outputApk.parentFile?.mkdirs()
            val signerConfig = ApkSigner.SignerConfig.Builder(alias, key, chain).build()
            ApkSigner.Builder(listOf(signerConfig))
                .setInputApk(inputApk)
                .setOutputApk(outputApk)
                .setV1SigningEnabled(true)
                .setV2SigningEnabled(true)
                .setV3SigningEnabled(true)
                .setV4SigningEnabled(false)
                .setCreatedBy("DroidForge v0.9.0")
                .build()
                .sign()
            require(outputApk.isFile && outputApk.length() > 0L) { "APK signer did not create an output file." }
            return outputApk
        } finally {
            storePassword.fill('\u0000')
            keyPassword.fill('\u0000')
        }
    }

    fun verify(apk: File): ApkSignatureReport {
        require(apk.isFile && apk.length() > 0L) { "APK file does not exist or is empty." }
        val result = ApkVerifier.Builder(apk).build().verify()
        val certificate = result.signerCertificates.firstOrNull()
        val fingerprint = certificate?.encoded?.let { encoded ->
            MessageDigest.getInstance("SHA-256").digest(encoded).joinToString(":") {
                "%02X".format(Locale.ROOT, it.toInt() and 0xff)
            }
        }
        val validNow = certificate?.let { cert -> runCatching { cert.checkValidity(); true }.getOrDefault(false) }
        return ApkSignatureReport(
            apk = apk,
            verified = result.isVerified,
            v1 = result.isVerifiedUsingV1Scheme,
            v2 = result.isVerifiedUsingV2Scheme,
            v3 = result.isVerifiedUsingV3Scheme,
            signerSubject = certificate?.subjectX500Principal?.name,
            signerIssuer = certificate?.issuerX500Principal?.name,
            certificateSerialHex = certificate?.serialNumber?.toString(16)?.uppercase(Locale.ROOT),
            certificateValidFrom = certificate?.notBefore?.toInstant()?.toString(),
            certificateValidUntil = certificate?.notAfter?.toInstant()?.toString(),
            certificateValidNow = validNow,
            certificateSha256 = fingerprint,
            errors = result.allErrors.map { it.toString() },
            warnings = result.warnings.map { it.toString() }
        )
    }
}
