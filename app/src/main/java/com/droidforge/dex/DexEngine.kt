package com.droidforge.dex

import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.lang.reflect.InvocationTargetException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale

data class DexInspection(
    val file: File,
    val version: String,
    val fileSize: Long,
    val stringCount: Long,
    val typeCount: Long,
    val fieldCount: Long,
    val methodCount: Long,
    val classCount: Long
)

data class SmaliOutput(
    val dexFile: File,
    val outputDirectory: File,
    val smaliFileCount: Int,
    val totalBytes: Long
)

/**
 * Android-side adapter for Google's BSD-3-Clause smali/baksmali libraries.
 *
 * Reflection isolates DroidForge from minor API signature changes between
 * smali releases. All callers must run these operations on Dispatchers.IO.
 */
object DexEngine {
    private const val API_LEVEL = 35
    private const val MAX_DEX_BYTES = 512L * 1024L * 1024L
    private const val MAX_SMALI_FILES = 100_000
    private const val MAX_SMALI_BYTES = 1024L * 1024L * 1024L
    private const val SOURCE_MARKER = ".droidforge-source-dex"

    fun findDexFiles(projectRoot: File): List<File> {
        if (!projectRoot.isDirectory) return emptyList()
        return projectRoot.walkTopDown()
            .maxDepth(16)
            .onEnter { directory ->
                directory == projectRoot ||
                    (!directory.name.startsWith(".") &&
                     !directory.name.startsWith(".droidforge-"))
            }
            .filter { it.isFile && it.extension.equals("dex", ignoreCase = true) }
            .take(500)
            .sortedBy { it.relativeTo(projectRoot).invariantSeparatorsPath.lowercase(Locale.ROOT) }
            .toList()
    }

    fun inspectDex(file: File): DexInspection {
        val inspection = readHeader(file)
        loadDex(file)
        return inspection
    }

    private fun readHeader(file: File): DexInspection {
        require(file.isFile) { "DEX file does not exist." }
        require(file.length() >= 0x70L) { "File is too small to be a valid DEX file." }
        require(file.length() <= MAX_DEX_BYTES) { "DEX file exceeds the 512 MB safety limit." }

        val header = ByteArray(0x70)
        FileInputStream(file).use { input ->
            var offset = 0
            while (offset < header.size) {
                val read = input.read(header, offset, header.size - offset)
                if (read < 0) break
                offset += read
            }
            require(offset == header.size) { "Could not read the complete DEX header." }
        }

        require(header[0] == 'd'.code.toByte() &&
            header[1] == 'e'.code.toByte() &&
            header[2] == 'x'.code.toByte() &&
            header[3] == '\n'.code.toByte() &&
            header[7] == 0.toByte()
        ) { "This file does not have a valid DEX magic header." }

        val version = String(header.copyOfRange(4, 7), Charsets.US_ASCII)
        require(version.all { it.isDigit() }) { "Unsupported DEX version marker." }

        val buffer = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
        val declaredFileSize = buffer.getInt(32).toLong() and 0xffffffffL
        val headerSize = buffer.getInt(36)
        val endianTag = buffer.getInt(40)
        require(headerSize == 0x70) { "Unsupported DEX header size: $headerSize." }
        require(endianTag == 0x12345678) { "Unsupported DEX endian format." }
        require(declaredFileSize in 0x70L..file.length()) { "DEX header declares an invalid file size." }

        return DexInspection(
            file = file,
            version = version,
            fileSize = file.length(),
            stringCount = buffer.getInt(56).toLong() and 0xffffffffL,
            typeCount = buffer.getInt(64).toLong() and 0xffffffffL,
            fieldCount = buffer.getInt(80).toLong() and 0xffffffffL,
            methodCount = buffer.getInt(88).toLong() and 0xffffffffL,
            classCount = buffer.getInt(96).toLong() and 0xffffffffL
        )
    }

    fun disassemble(file: File, projectRoot: File): SmaliOutput {
        readHeader(file)
        val base = file.nameWithoutExtension
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .ifBlank { "dex" }
        val parent = File(projectRoot, ".droidforge-smali").apply { mkdirs() }
        var output = File(parent, base)
        var suffix = 2
        while (output.exists() && (output.listFiles()?.isNotEmpty() == true)) {
            output = File(parent, "$base-$suffix")
            suffix++
        }
        if (output.exists()) output.deleteRecursively()
        check(output.mkdirs()) { "Could not create Smali output directory." }

        try {
            val dex = loadDex(file)
            val optionsClass = Class.forName("com.android.tools.smali.baksmali.BaksmaliOptions")
            val options = optionsClass.getDeclaredConstructor().newInstance()
            setField(options, "apiLevel", API_LEVEL)
            setField(options, "parameterRegisters", true)
            setField(options, "localsDirective", false)
            setField(options, "sequentialLabels", true)
            setField(options, "debugInfo", true)
            setField(options, "codeOffsets", false)
            setField(options, "accessorComments", true)
            setField(options, "implicitReferences", false)
            setField(options, "normalizeVirtualMethods", false)

            val baksmaliClass = Class.forName("com.android.tools.smali.baksmali.Baksmali")
            val method = baksmaliClass.methods.firstOrNull {
                it.name == "disassembleDexFile" &&
                    it.parameterTypes.size == 4 &&
                    it.parameterTypes[1] == File::class.java &&
                    it.parameterTypes[2] == Integer.TYPE &&
                    it.parameterTypes[0].isAssignableFrom(dex.javaClass)
            } ?: error("The installed baksmali library does not expose the expected disassembly API.")

            val result = method.invoke(null, dex, output, 2, options) as? Boolean
            check(result == true) { "Baksmali reported that disassembly did not complete successfully." }

            val files = collectSmaliFiles(output)
            check(files.isNotEmpty()) { "No Smali files were produced. The DEX may contain no classes." }
            val bytes = files.sumOf { it.length() }
            File(output, SOURCE_MARKER).writeText(file.absolutePath, Charsets.UTF_8)
            return SmaliOutput(file, output, files.size, bytes)
        } catch (error: Throwable) {
            output.deleteRecursively()
            throw unwrap(error)
        }
    }

    fun assemble(smaliDirectory: File, projectRoot: File): File {
        require(smaliDirectory.isDirectory) { "Smali source directory does not exist." }
        val smaliFiles = collectSmaliFiles(smaliDirectory)
        require(smaliFiles.isNotEmpty()) { "No .smali files were found to assemble." }
        require(smaliFiles.size <= MAX_SMALI_FILES) {
            "Smali project contains more than $MAX_SMALI_FILES files."
        }
        val totalBytes = smaliFiles.sumOf { it.length() }
        require(totalBytes <= MAX_SMALI_BYTES) {
            "Smali source exceeds the 1 GB assembly safety limit."
        }

        val outputDirectory = File(projectRoot, "dex-output").apply { mkdirs() }
        val output = uniqueFile(outputDirectory, "${smaliDirectory.name}-rebuilt", "dex")

        try {
            val optionsClass = Class.forName("com.android.tools.smali.smali.SmaliOptions")
            val options = optionsClass.getDeclaredConstructor().newInstance()
            setField(options, "apiLevel", API_LEVEL)
            setField(options, "outputDexFile", output.absolutePath)
            setField(options, "jobs", 2)
            setField(options, "allowOdexOpcodes", false)
            setField(options, "verboseErrors", true)

            val smaliClass = Class.forName("com.android.tools.smali.smali.Smali")
            val method = smaliClass.methods.firstOrNull {
                it.name == "assemble" &&
                    it.parameterTypes.size == 2 &&
                    it.parameterTypes[1].isAssignableFrom(ArrayList::class.java)
            } ?: error("The installed smali library does not expose the expected assembly API.")

            val paths = smaliFiles.map { it.absolutePath }
            val result = method.invoke(null, options, paths) as? Boolean
            check(result == true && output.isFile && output.length() > 0L) {
                "Smali assembler did not produce a valid DEX output."
            }
            return output
        } catch (error: Throwable) {
            output.delete()
            throw unwrap(error)
        }
    }


    fun findExistingOutputs(projectRoot: File): List<SmaliOutput> {
        val parent = File(projectRoot, ".droidforge-smali")
        if (!parent.isDirectory) return emptyList()
        return parent.listFiles()
            .orEmpty()
            .asSequence()
            .filter { it.isDirectory }
            .mapNotNull { directory ->
                val marker = File(directory, SOURCE_MARKER)
                val sourcePath = runCatching { marker.readText(Charsets.UTF_8).trim() }.getOrNull()
                    ?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val files = collectSmaliFiles(directory)
                if (files.isEmpty()) null
                else SmaliOutput(
                    dexFile = File(sourcePath),
                    outputDirectory = directory,
                    smaliFileCount = files.size,
                    totalBytes = files.sumOf { it.length() }
                )
            }
            .sortedByDescending { it.outputDirectory.lastModified() }
            .take(100)
            .toList()
    }

    fun listSmaliFiles(directory: File, query: String = "", limit: Int = 5_000): List<File> {
        if (!directory.isDirectory) return emptyList()
        val needle = query.trim()
        return collectSmaliFiles(directory)
            .asSequence()
            .filter { needle.isBlank() || it.name.contains(needle, ignoreCase = true) ||
                it.relativeTo(directory).invariantSeparatorsPath.contains(needle, ignoreCase = true) }
            .take(limit.coerceIn(1, 10_000))
            .toList()
    }

    private fun loadDex(file: File): Any {
        val dexFactory = Class.forName("com.android.tools.smali.dexlib2.DexFileFactory")
        val opcodesClass = Class.forName("com.android.tools.smali.dexlib2.Opcodes")
        val opcodes = runCatching {
            opcodesClass.getMethod("getDefault").invoke(null)
        }.getOrElse {
            opcodesClass.getMethod("forApi", Integer.TYPE).invoke(null, API_LEVEL)
        }
        val loader = dexFactory.methods.firstOrNull {
            it.name == "loadDexFile" &&
                it.parameterTypes.size == 2 &&
                it.parameterTypes[0] == File::class.java &&
                it.parameterTypes[1].isAssignableFrom(opcodesClass)
        } ?: error("The installed dexlib2 library does not expose loadDexFile(File, Opcodes).")
        return loader.invoke(null, file, opcodes)
            ?: error("Dexlib2 returned an empty DEX object.")
    }

    private fun collectSmaliFiles(directory: File): List<File> {
        val result = ArrayList<File>()
        directory.walkTopDown()
            .maxDepth(64)
            .onEnter { dir -> dir == directory || !dir.name.startsWith(".") }
            .forEach { file ->
                if (file.isFile && file.extension.equals("smali", ignoreCase = true)) {
                    result += file
                    require(result.size <= MAX_SMALI_FILES) {
                        "Smali project exceeds the $MAX_SMALI_FILES file safety limit."
                    }
                }
            }
        return result.sortedBy { it.relativeTo(directory).invariantSeparatorsPath }
    }

    private fun setField(target: Any, name: String, value: Any) {
        runCatching { target.javaClass.getField(name).set(target, value) }
    }

    private fun uniqueFile(directory: File, baseName: String, extension: String): File {
        var candidate = File(directory, "$baseName.$extension")
        var index = 2
        while (candidate.exists()) {
            candidate = File(directory, "$baseName-$index.$extension")
            index++
        }
        return candidate
    }

    private fun unwrap(error: Throwable): Exception {
        val cause = if (error is InvocationTargetException) error.targetException else error
        return if (cause is Exception) cause else IOException(cause.message ?: "DEX operation failed.", cause)
    }
}
