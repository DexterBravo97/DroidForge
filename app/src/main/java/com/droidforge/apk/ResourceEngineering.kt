package com.droidforge.apk

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.Charset
import java.util.Locale

 data class ResourceFile(
    val file: File,
    val relativePath: String,
    val category: String,
    val sizeBytes: Long
)

data class ResourcePackageInfo(val packageId: Long, val packageName: String)

data class ResourceTableSummary(
    val fileSize: Long,
    val packageCountDeclared: Long,
    val packages: List<ResourcePackageInfo>,
    val topLevelChunkCount: Int
)

/**
 * Resource inventory and safe replacement helpers for a decoded APK workspace.
 * This release inventories resources.arsc and replaces raw image/binary resource files.
 * It deliberately does not claim to recompile edited XML or rebuild resources.arsc.
 */
object ResourceEngineering {
    private val replaceableExtensions = setOf("png", "webp", "jpg", "jpeg", "gif", "bmp", "avif", "mp3", "ogg", "wav", "mp4", "json", "txt", "bin")
    private const val MAX_REPLACEMENT_BYTES = 128L * 1024L * 1024L

    fun listResources(projectRoot: File, query: String = ""): List<ResourceFile> {
        val resRoot = File(projectRoot, "res")
        if (!resRoot.isDirectory) return emptyList()
        val needle = query.trim()
        return resRoot.walkTopDown()
            .onEnter { it == resRoot || !it.name.startsWith(".") }
            .filter { it.isFile && !it.name.startsWith(".") }
            .map { file ->
                val relative = file.relativeTo(projectRoot).invariantSeparatorsPath
                val category = relative.removePrefix("res/").substringBefore('/').ifBlank { "other" }
                ResourceFile(file, relative, category, file.length())
            }
            .filter { needle.isBlank() || it.relativePath.contains(needle, true) }
            .take(20_000)
            .sortedBy { it.relativePath.lowercase(Locale.ROOT) }
            .toList()
    }

    fun canReplace(file: File): Boolean = file.extension.lowercase(Locale.ROOT) in replaceableExtensions

    fun originalBackup(projectRoot: File, target: File): File {
        val root = projectRoot.canonicalFile
        val selected = target.canonicalFile
        require(selected.path.startsWith(root.path + File.separator)) {
            "Selected resource is outside this project."
        }
        val relative = selected.relativeTo(root).invariantSeparatorsPath
        return File(root, ".droidforge-backups/resources/$relative")
    }

    fun hasOriginalBackup(projectRoot: File, target: File): Boolean =
        runCatching { originalBackup(projectRoot, target).isFile }.getOrDefault(false)

    /** Restores the first original copy while retaining it as a reusable backup. */
    fun restoreOriginal(projectRoot: File, target: File): File {
        require(target.isFile) { "Selected resource no longer exists." }
        val backup = originalBackup(projectRoot, target)
        require(backup.isFile) { "No original backup exists for this resource." }
        val temporary = File(target.parentFile, target.name + ".droidforge-restore")
        backup.inputStream().buffered().use { input ->
            temporary.outputStream().buffered().use { output -> input.copyTo(output, 64 * 1024) }
        }
        require(temporary.length() == backup.length()) { "Original resource restore verification failed." }
        if (!temporary.renameTo(target)) {
            temporary.copyTo(target, overwrite = true)
            temporary.delete()
        }
        return target
    }

    fun replaceResource(projectRoot: File, target: File, replacement: File): File {
        val canonicalRoot = projectRoot.canonicalFile
        val canonicalTarget = target.canonicalFile
        require(canonicalTarget.path.startsWith(canonicalRoot.path + File.separator)) {
            "Selected resource is outside this project."
        }
        require(target.isFile && canReplace(target)) {
            "This release supports replacing image and raw binary resources only."
        }
        if (target.name.endsWith(".9.png", true)) {
            require(replacement.name.endsWith(".9.png", true)) { "Nine-patch resources must be replaced with another .9.png file." }
        }
        require(replacement.isFile && replacement.length() in 1..MAX_REPLACEMENT_BYTES) {
            "Replacement file is empty or exceeds the 128 MB safety limit."
        }
        require(target.extension.equals(replacement.extension, ignoreCase = true)) {
            "Replacement file must use the same extension as the selected resource."
        }
        val relative = target.relativeTo(projectRoot).invariantSeparatorsPath
        val backup = File(projectRoot, ".droidforge-backups/resources/$relative")
        backup.parentFile?.mkdirs()
        if (!backup.exists()) target.copyTo(backup, overwrite = false)

        val temporary = File(target.parentFile, target.name + ".droidforge-new")
        replacement.inputStream().buffered().use { input ->
            temporary.outputStream().buffered().use { output -> input.copyTo(output, 64 * 1024) }
        }
        require(temporary.length() == replacement.length()) { "Replacement copy verification failed." }
        if (!temporary.renameTo(target)) {
            temporary.copyTo(target, overwrite = true)
            temporary.delete()
        }
        return backup
    }

    fun inspectResourceTable(file: File): ResourceTableSummary {
        require(file.isFile) { "resources.arsc was not found." }
        require(file.length() >= 12L) { "resources.arsc is too small." }
        RandomAccessFile(file, "r").use { raf ->
            val header = ByteArray(12)
            raf.readFully(header)
            val buffer = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
            val type = buffer.short.toInt() and 0xffff
            val headerSize = buffer.short.toInt() and 0xffff
            val declaredSize = buffer.int.toLong() and 0xffffffffL
            val packageCount = buffer.int.toLong() and 0xffffffffL
            require(type == 0x0002) { "resources.arsc has an unexpected table chunk type." }
            require(headerSize >= 12 && declaredSize in headerSize.toLong()..file.length()) {
                "resources.arsc contains an invalid table header."
            }
            require(packageCount <= 10_000L) { "Unreasonable resource package count." }

            val packages = mutableListOf<ResourcePackageInfo>()
            var offset = headerSize.toLong()
            var chunks = 0
            while (offset + 8 <= declaredSize && chunks < 100_000) {
                raf.seek(offset)
                val chunkHeader = ByteArray(8)
                raf.readFully(chunkHeader)
                val chunk = ByteBuffer.wrap(chunkHeader).order(ByteOrder.LITTLE_ENDIAN)
                val chunkType = chunk.short.toInt() and 0xffff
                val chunkHeaderSize = chunk.short.toInt() and 0xffff
                val chunkSize = chunk.int.toLong() and 0xffffffffL
                require(chunkHeaderSize >= 8 && chunkSize >= chunkHeaderSize && offset + chunkSize <= declaredSize) {
                    "Invalid resource-table chunk at offset $offset."
                }
                if (chunkType == 0x0200 && chunkHeaderSize >= 268) {
                    raf.seek(offset + 8)
                    val packageHeader = ByteArray(260)
                    raf.readFully(packageHeader)
                    val packageBuffer = ByteBuffer.wrap(packageHeader).order(ByteOrder.LITTLE_ENDIAN)
                    val packageId = packageBuffer.int.toLong() and 0xffffffffL
                    val nameBytes = packageHeader.copyOfRange(4, 260)
                    val name = String(nameBytes, Charset.forName("UTF-16LE"))
                        .substringBefore('\u0000').trim()
                    packages += ResourcePackageInfo(packageId, name.ifBlank { "Unnamed package" })
                }
                offset += chunkSize
                chunks++
            }
            return ResourceTableSummary(file.length(), packageCount, packages, chunks)
        }
    }

    fun isCompiledBinaryXml(file: File): Boolean {
        if (!file.isFile || file.length() < 2) return false
        return runCatching {
            file.inputStream().use { input ->
                val low = input.read()
                val high = input.read()
                low == 0x03 && high == 0x00
            }
        }.getOrDefault(false)
    }
}
