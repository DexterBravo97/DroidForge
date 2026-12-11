package com.droidforge.decoder

import com.droidforge.dex.DexEngine

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.Properties

data class ApkMetadata(
    val appName: String,
    val packageName: String,
    val versionName: String,
    val versionCode: String,
    val minSdk: Int?,
    val targetSdk: Int?,
    val permissions: List<String>,
    val activities: List<String>
)

data class DecodedFile(
    val relativePath: String,
    val sizeBytes: Long
)

data class ApkDecodeResult(
    val sourceName: String,
    val outputDirectory: File,
    val metadata: ApkMetadata,
    val files: List<DecodedFile>,
    val totalFileCount: Int,
    val decodedXmlCount: Int,
    val warnings: List<String>,
    val extractedBytes: Long
)

/** Extracts an APK locally and converts compiled Android XML files to readable XML. */
class ApkDecoder(private val context: Context) {
    companion object {
        private const val MAX_ENTRIES = 30_000
        private const val MAX_ENTRY_BYTES = 256L * 1024L * 1024L
        private const val MAX_XML_BYTES = 8L * 1024L * 1024L
        private const val MAX_TOTAL_BYTES = 1024L * 1024L * 1024L
        private const val BUFFER_SIZE = 32 * 1024
    }

    fun decode(apkUri: Uri, options: ApkDecodeOptions = ApkDecodeOptions()): ApkDecodeResult {
        val sourceName = queryDisplayName(apkUri) ?: "selected.apk"
        val temporaryApk = File(context.cacheDir, "droidforge-${System.nanoTime()}.apk")
        var createdWorkspace: File? = null
        try {
            val apkInput = if (apkUri.scheme == "file") {
                val path = apkUri.path ?: error("The selected APK path is invalid.")
                File(path).takeIf { it.isFile }?.inputStream()
            } else {
                context.contentResolver.openInputStream(apkUri)
            }
            apkInput?.use { input ->
                FileOutputStream(temporaryApk).use { output -> input.copyTo(output, BUFFER_SIZE) }
            } ?: error("Could not open the selected APK.")

            require(temporaryApk.length() > 0L) { "The selected APK is empty." }
            val metadata = readMetadata(temporaryApk)
            val baseName = sourceName.substringBeforeLast('.', sourceName)
                .replace(Regex("[^A-Za-z0-9._-]"), "_")
                .trim('.', '_', '-')
                .ifBlank { "decoded-apk" }
            val workspaceRoot = File(context.filesDir, "decoded-apks").apply { mkdirs() }
            val outputDirectory = File(workspaceRoot, "$baseName-${System.currentTimeMillis()}")
            check(outputDirectory.mkdirs()) { "Could not create the decoded workspace." }
            createdWorkspace = outputDirectory

            val originalDirectory = File(outputDirectory, ".droidforge-original").apply { mkdirs() }
            // Keep the untouched source APK and project metadata inside app-private storage.
            // ApkBuildEngine deliberately excludes .droidforge-original from generated APKs.
            temporaryApk.copyTo(File(originalDirectory, "source.apk"), overwrite = true)
            val projectProperties = Properties().apply {
                setProperty("sourceName", sourceName)
                setProperty("appName", metadata.appName)
                setProperty("packageName", metadata.packageName)
                setProperty("versionName", metadata.versionName)
                setProperty("versionCode", metadata.versionCode)
                setProperty("minSdk", metadata.minSdk?.toString() ?: "")
                setProperty("targetSdk", metadata.targetSdk?.toString() ?: "")
                setProperty("decodedAt", System.currentTimeMillis().toString())
            }
            FileOutputStream(File(originalDirectory, "project.properties")).use {
                projectProperties.store(it, "DroidForge private APK project")
            }
            val warnings = mutableListOf<String>()
            val seenEntries = mutableSetOf<String>()
            var entryCount = 0
            var decodedXmlCount = 0
            var extractedBytes = 0L
            var manifestFound = false

            ZipFile(temporaryApk).use { zip ->
                val entries = zip.entries()
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    entryCount++
                    require(entryCount <= MAX_ENTRIES) { "APK contains too many entries (limit: $MAX_ENTRIES)." }
                    val relativePath = validateEntryName(entry)
                    if (relativePath.isEmpty()) continue
                    require(seenEntries.add(relativePath)) { "APK contains a duplicate entry: $relativePath" }

                    val target = safeChild(outputDirectory, relativePath)
                    if (entry.isDirectory) {
                        target.mkdirs()
                        continue
                    }
                    require(entry.size < 0L || entry.size <= MAX_ENTRY_BYTES) {
                        "APK entry is too large to extract: $relativePath"
                    }
                    target.parentFile?.mkdirs()

                    val isManifest = relativePath == "AndroidManifest.xml"
                    val isXml = relativePath.endsWith(".xml", ignoreCase = true)
                    val isStandardResourceXml = relativePath.startsWith("res/") && isXml
                    val shouldHandleXml = isManifest || isStandardResourceXml ||
                        (options.decodeAdditionalXml && isXml)

                    if (isManifest) manifestFound = true

                    if (shouldHandleXml && (isManifest || options.decompileResources)) {
                        if (entry.size >= 0L && entry.size > MAX_XML_BYTES) {
                            require(!isManifest) { "AndroidManifest.xml exceeds the 8 MB decoding safety limit." }
                            val copied = zip.getInputStream(entry).use {
                                copyEntry(it, target, entry.size, extractedBytes)
                            }
                            extractedBytes += copied
                            warnings += "Skipped XML decoding for $relativePath because it exceeds 8 MB; original file was extracted unchanged."
                        } else {
                            val bytes = zip.getInputStream(entry).use { readEntry(it, entry.size, extractedBytes) }
                            extractedBytes += bytes.size
                            val originalName = if (isManifest) "AndroidManifest.axml" else relativePath
                            val original = File(originalDirectory, originalName)
                            original.parentFile?.mkdirs()
                            original.writeBytes(bytes)

                            if (options.decompileResources && options.useBuiltInFramework) {
                                try {
                                    target.writeText(BinaryXmlDecoder.decode(bytes), Charsets.UTF_8)
                                    decodedXmlCount++
                                } catch (exception: Exception) {
                                    target.writeBytes(bytes)
                                    warnings += "Could not decode $relativePath; original binary XML was preserved."
                                }
                            } else {
                                target.writeBytes(bytes)
                            }
                        }
                    } else {
                        val copied = zip.getInputStream(entry).use { copyEntry(it, target, entry.size, extractedBytes) }
                        extractedBytes += copied
                    }
                    require(extractedBytes <= MAX_TOTAL_BYTES) {
                        "APK expands beyond the 1 GB safety limit. Extraction stopped."
                    }
                }
            }

            require(manifestFound) { "This file does not contain an AndroidManifest.xml entry." }

            if (options.createNoMedia) {
                File(outputDirectory, ".nomedia").writeBytes(byteArrayOf())
            }

            // DEX processing is performed on the caller's IO dispatcher.
            // All-DEX mode includes root and nested DEX entries.
            val dexCandidates = when {
                options.decompileAllDex -> DexEngine.findDexFiles(outputDirectory)
                options.decompileClassesDex -> DexEngine.findDexFiles(outputDirectory)
                    .filter {
                        it.parentFile == outputDirectory &&
                            it.name.matches(Regex("classes(?:\\d+)?\\.dex", RegexOption.IGNORE_CASE))
                    }
                else -> emptyList()
            }
            dexCandidates.forEach { dexFile ->
                try {
                    DexEngine.disassemble(dexFile, outputDirectory)
                } catch (exception: Exception) {
                    warnings += "Could not disassemble ${dexFile.name}: ${exception.message ?: exception.javaClass.simpleName}"
                }
            }
            if ((options.decompileAllDex || options.decompileClassesDex) && dexCandidates.isEmpty()) {
                warnings += "No matching DEX files were found for the selected decompilation options."
            }

            var visibleFileCount = 0
            val filePreview = mutableListOf<DecodedFile>()
            outputDirectory.walkTopDown().forEach { file ->
                val relative = file.relativeTo(outputDirectory).invariantSeparatorsPath
                if (file.isFile &&
                    !relative.startsWith(".droidforge-original/") &&
                    relative != ".droidforge-original" &&
                    !relative.startsWith(".droidforge-smali/") &&
                    relative != ".droidforge-smali" &&
                    relative != ".nomedia") {
                    visibleFileCount++
                    // The workspace reads the real directory lazily. Keep only a small
                    // preview here instead of materialising and sorting every file path.
                    if (filePreview.size < 500) {
                        filePreview += DecodedFile(relative, file.length())
                    }
                }
            }

            return ApkDecodeResult(
                sourceName = sourceName,
                outputDirectory = outputDirectory,
                metadata = metadata,
                files = filePreview.sortedBy { it.relativePath.lowercase() },
                totalFileCount = visibleFileCount,
                decodedXmlCount = decodedXmlCount,
                warnings = warnings,
                extractedBytes = extractedBytes
            )
        } catch (exception: Exception) {
            createdWorkspace?.deleteRecursively()
            throw exception
        } finally {
            temporaryApk.delete()
        }
    }

    private fun readMetadata(apkFile: File): ApkMetadata {
        val flags = PackageManager.GET_ACTIVITIES or PackageManager.GET_PERMISSIONS
        @Suppress("DEPRECATION")
        val info: PackageInfo? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageArchiveInfo(
                apkFile.absolutePath,
                PackageManager.PackageInfoFlags.of(flags.toLong())
            )
        } else {
            context.packageManager.getPackageArchiveInfo(apkFile.absolutePath, flags)
        }
        requireNotNull(info) { "Android could not read this APK. The file may be invalid or unsupported." }
        val applicationInfo = info.applicationInfo
        if (applicationInfo != null) {
            applicationInfo.sourceDir = apkFile.absolutePath
            applicationInfo.publicSourceDir = apkFile.absolutePath
        }
        val appName = applicationInfo?.let {
            runCatching { context.packageManager.getApplicationLabel(it).toString() }.getOrNull()
        }?.takeIf { it.isNotBlank() } ?: info.packageName ?: "Unknown application"

        @Suppress("DEPRECATION")
        val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.longVersionCode.toString()
        } else {
            info.versionCode.toString()
        }

        return ApkMetadata(
            appName = appName,
            packageName = info.packageName ?: "Unknown",
            versionName = info.versionName ?: "Not specified",
            versionCode = versionCode,
            minSdk = applicationInfo?.minSdkVersion,
            targetSdk = applicationInfo?.targetSdkVersion,
            permissions = info.requestedPermissions?.toList().orEmpty().sorted(),
            activities = info.activities?.mapNotNull { it.name }?.sorted().orEmpty()
        )
    }

    private fun queryDisplayName(uri: Uri): String? {
        if (uri.scheme == "file") return uri.lastPathSegment?.substringAfterLast('/')
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
    }

    private fun validateEntryName(entry: ZipEntry): String {
        val name = entry.name.replace('\\', '/')
        require(!name.startsWith('/') && !name.startsWith("../") && !name.contains("/../")) {
            "Unsafe path found inside APK: ${entry.name}"
        }
        require(!name.split('/').any { it == ".." || it == "." }) {
            "Unsafe path found inside APK: ${entry.name}"
        }
        return name.trimStart('/')
    }

    private fun safeChild(root: File, relativePath: String): File {
        val rootPath = root.canonicalFile.path + File.separator
        val child = File(root, relativePath).canonicalFile
        require(child.path.startsWith(rootPath)) { "Unsafe output path: $relativePath" }
        return child
    }

    private fun readEntry(input: java.io.InputStream, declaredSize: Long, alreadyExtracted: Long): ByteArray {
        val output = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(BUFFER_SIZE)
        var entryBytes = 0L
        input.buffered().use { stream ->
            while (true) {
                val count = stream.read(buffer)
                if (count < 0) break
                entryBytes += count
                require(entryBytes <= MAX_XML_BYTES) { "Compiled XML entry exceeds the 32 MB safety limit." }
                require(alreadyExtracted + entryBytes <= MAX_TOTAL_BYTES) { "APK expands beyond the 1 GB safety limit." }
                output.write(buffer, 0, count)
            }
        }
        if (declaredSize >= 0L) require(entryBytes == declaredSize) { "APK entry size did not match its ZIP header." }
        return output.toByteArray()
    }

    private fun copyEntry(
        input: java.io.InputStream,
        target: File,
        declaredSize: Long,
        alreadyExtracted: Long
    ): Long {
        var entryBytes = 0L
        BufferedInputStream(input).use { source ->
            BufferedOutputStream(FileOutputStream(target)).use { output ->
                val buffer = ByteArray(BUFFER_SIZE)
                while (true) {
                    val count = source.read(buffer)
                    if (count < 0) break
                    entryBytes += count
                    require(entryBytes <= MAX_ENTRY_BYTES) { "APK entry exceeds the 256 MB safety limit." }
                    require(alreadyExtracted + entryBytes <= MAX_TOTAL_BYTES) { "APK expands beyond the 1 GB safety limit." }
                    output.write(buffer, 0, count)
                }
            }
        }
        if (declaredSize >= 0L) require(entryBytes == declaredSize) { "APK entry size did not match its ZIP header." }
        return entryBytes
    }
}
