package com.droidforge.apk

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.KeyStore
import java.security.PrivateKey
import java.security.cert.X509Certificate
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
    val warnings: List<String>
)

data class ApkSignatureReport(
    val apk: File,
    val verified: Boolean,
    val v1: Boolean,
    val v2: Boolean,
    val v3: Boolean,
    val signerSubject: String?,
    val errors: List<String>,
    val warnings: List<String>
)

/**
 * Safe workspace APK repackager for v0.7.0.
 * It restores original compiled AXML from .droidforge-original, includes user-replaced
 * non-XML resources and swaps in the latest assembled DEX outputs where available.
 * XML source edits and resources.arsc edits are not compiled in this release.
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
            warnings += "Decoded XML source edits are not recompiled in v0.7.0; original compiled AXML was restored."
            warnings += "resources.arsc is preserved unchanged. Resource table editing and AAPT2 linking are not included yet."
            if (replacedDex.isEmpty()) warnings += "No assembled DEX replacement was found; original DEX files were included."
            return ApkBuildResult(output, count, replacedDex, preservedXml, warnings)
        } catch (error: Exception) {
            output.delete()
            throw error
        }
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
                .setCreatedBy("DroidForge v0.7.0")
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
        return ApkSignatureReport(
            apk = apk,
            verified = result.isVerified,
            v1 = result.isVerifiedUsingV1Scheme,
            v2 = result.isVerifiedUsingV2Scheme,
            v3 = result.isVerifiedUsingV3Scheme,
            signerSubject = result.signerCertificates.firstOrNull()?.subjectX500Principal?.name,
            errors = result.allErrors.map { it.toString() },
            warnings = result.warnings.map { it.toString() }
        )
    }
}
