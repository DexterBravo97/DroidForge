package com.droidforge.decoder

import java.nio.charset.StandardCharsets
import java.util.Locale

/**
 * Small, dependency-free Android binary XML (AXML) reader.
 *
 * It handles the chunk types normally needed to turn an APK manifest and compiled
 * resource XML files into readable XML. Resource IDs without a resources.arsc
 * symbol map are intentionally printed as hexadecimal references.
 */
object BinaryXmlDecoder {
    private const val RES_XML_TYPE = 0x0003
    private const val RES_STRING_POOL_TYPE = 0x0001
    private const val RES_XML_START_NAMESPACE_TYPE = 0x0100
    private const val RES_XML_END_NAMESPACE_TYPE = 0x0101
    private const val RES_XML_START_ELEMENT_TYPE = 0x0102
    private const val RES_XML_END_ELEMENT_TYPE = 0x0103
    private const val RES_XML_CDATA_TYPE = 0x0104
    private const val UTF8_FLAG = 0x00000100
    private const val NO_INDEX = 0xFFFFFFFFL
    private const val ANDROID_NAMESPACE = "http://schemas.android.com/apk/res/android"

    fun decode(bytes: ByteArray): String {
        require(bytes.isNotEmpty()) { "XML file is empty." }

        if (bytes.size < 8 || u16(bytes, 0) != RES_XML_TYPE) {
            val plain = String(bytes, StandardCharsets.UTF_8).removePrefix("\uFEFF")
            require(plain.trimStart().startsWith("<")) {
                "File is not Android binary XML or readable text XML."
            }
            return plain
        }

        val declaredSize = u32(bytes, 4).toInt()
        val documentEnd = declaredSize.coerceIn(8, bytes.size)
        var offset = u16(bytes, 2)
        var strings: List<String> = emptyList()
        val namespaceByPrefix = linkedMapOf<String, String>()
        val pendingNamespaces = mutableListOf<Pair<String, String>>()
        val declaredPrefixes = mutableSetOf<String>()
        val elementStack = mutableListOf<String>()
        val output = StringBuilder("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n")
        var rootSeen = false

        while (offset + 8 <= documentEnd) {
            val chunkType = u16(bytes, offset)
            val headerSize = u16(bytes, offset + 2)
            val chunkSizeLong = u32(bytes, offset + 4)
            require(chunkSizeLong >= headerSize && chunkSizeLong >= 8) {
                "Invalid AXML chunk size at byte $offset."
            }
            require(chunkSizeLong <= (documentEnd - offset).toLong()) {
                "AXML chunk extends beyond the document."
            }
            val chunkSize = chunkSizeLong.toInt()
            val extension = offset + headerSize

            when (chunkType) {
                RES_STRING_POOL_TYPE -> {
                    strings = readStringPool(bytes, offset, headerSize, chunkSize)
                }

                RES_XML_START_NAMESPACE_TYPE -> {
                    if (extension + 8 <= offset + chunkSize) {
                        val prefix = stringAt(strings, u32(bytes, extension).toInt()) ?: ""
                        val uri = stringAt(strings, u32(bytes, extension + 4).toInt()) ?: ""
                        namespaceByPrefix[prefix] = uri
                        pendingNamespaces += prefix to uri
                    }
                }

                RES_XML_END_NAMESPACE_TYPE -> Unit

                RES_XML_START_ELEMENT_TYPE -> {
                    require(extension + 20 <= offset + chunkSize) {
                        "Invalid AXML start-element chunk."
                    }
                    val namespaceIndex = u32(bytes, extension).toInt()
                    val nameIndex = u32(bytes, extension + 4).toInt()
                    val attributeStart = u16(bytes, extension + 8)
                    val attributeSize = u16(bytes, extension + 10)
                    val attributeCount = u16(bytes, extension + 12)
                    require(attributeSize >= 20) { "Unsupported AXML attribute size: $attributeSize" }

                    val rawName = stringAt(strings, nameIndex) ?: "unknown"
                    val elementNamespace = stringAt(strings, namespaceIndex)
                    val elementName = qualifiedName(rawName, elementNamespace, namespaceByPrefix)
                    val attributesOffset = extension + attributeStart
                    require(attributesOffset.toLong() + attributeCount.toLong() * attributeSize <= (offset + chunkSize).toLong()) {
                        "AXML attributes extend beyond their chunk."
                    }

                    val attributes = mutableListOf<Pair<String, String>>()
                    val namespaceDeclarations = mutableListOf<Pair<String, String>>()

                    if (!rootSeen) {
                        namespaceDeclarations += pendingNamespaces
                        rootSeen = true
                    }
                    pendingNamespaces.clear()

                    if (!elementNamespace.isNullOrEmpty()) {
                        ensureNamespaceDeclaration(elementNamespace, namespaceByPrefix, declaredPrefixes, namespaceDeclarations)
                    }

                    for (index in 0 until attributeCount) {
                        val attrOffset = attributesOffset + index * attributeSize
                        val attrNamespaceIndex = u32(bytes, attrOffset).toInt()
                        val attrNameIndex = u32(bytes, attrOffset + 4).toInt()
                        val rawValueIndex = u32(bytes, attrOffset + 8)
                        val valueType = bytes[attrOffset + 15].toInt() and 0xFF
                        val valueData = u32(bytes, attrOffset + 16).toInt()
                        val attrRawName = stringAt(strings, attrNameIndex) ?: "unknown"
                        val attrNamespace = stringAt(strings, attrNamespaceIndex)
                        val attrName = qualifiedName(attrRawName, attrNamespace, namespaceByPrefix)

                        if (!attrNamespace.isNullOrEmpty()) {
                            ensureNamespaceDeclaration(attrNamespace, namespaceByPrefix, declaredPrefixes, namespaceDeclarations)
                        }

                        val value = if (rawValueIndex != NO_INDEX) {
                            stringAt(strings, rawValueIndex.toInt()) ?: ""
                        } else {
                            typedValue(valueType, valueData, strings)
                        }
                        attributes += attrName to value
                    }

                    val indent = "  ".repeat(elementStack.size)
                    output.append(indent).append('<').append(elementName)
                    for ((prefix, uri) in namespaceDeclarations.distinctBy { it.first }) {
                        val declarationName = if (prefix.isEmpty()) "xmlns" else "xmlns:$prefix"
                        output.append(' ').append(declarationName).append("=\"")
                            .append(escapeAttribute(uri)).append('"')
                        if (prefix.isNotEmpty()) declaredPrefixes += prefix
                    }
                    for ((name, value) in attributes) {
                        output.append(' ').append(name).append("=\"")
                            .append(escapeAttribute(value)).append('"')
                    }
                    output.append(">\n")
                    elementStack.add(elementName)
                }

                RES_XML_END_ELEMENT_TYPE -> {
                    if (elementStack.isNotEmpty()) {
                        val elementName = elementStack.removeAt(elementStack.lastIndex)
                        output.append("  ".repeat(elementStack.size))
                            .append("</").append(elementName).append(">\n")
                    }
                }

                RES_XML_CDATA_TYPE -> {
                    if (extension + 12 <= offset + chunkSize) {
                        val textIndex = u32(bytes, extension).toInt()
                        val text = stringAt(strings, textIndex).orEmpty()
                        if (text.isNotEmpty()) {
                            output.append("  ".repeat(elementStack.size))
                                .append(escapeText(text)).append('\n')
                        }
                    }
                }
            }
            offset += chunkSize
        }

        require(rootSeen && elementStack.isEmpty()) {
            "Could not find a complete XML document in the AXML data."
        }
        return output.toString()
    }

    private fun readStringPool(bytes: ByteArray, offset: Int, headerSize: Int, chunkSize: Int): List<String> {
        require(headerSize >= 28 && offset + headerSize <= bytes.size) { "Invalid AXML string-pool header." }
        val stringCount = u32(bytes, offset + 8).toInt()
        val flags = u32(bytes, offset + 16).toInt()
        val stringsStart = u32(bytes, offset + 20).toInt()
        require(stringCount in 0..200_000) { "Unreasonable AXML string count." }
        require(offset + headerSize + stringCount * 4 <= offset + chunkSize) {
            "AXML string offsets extend beyond the string pool."
        }
        val isUtf8 = flags and UTF8_FLAG != 0
        val result = ArrayList<String>(stringCount)
        repeat(stringCount) { index ->
            val stringOffset = u32(bytes, offset + headerSize + index * 4).toInt()
            var cursor = offset + stringsStart + stringOffset
            require(cursor in offset until (offset + chunkSize)) { "Invalid AXML string offset." }
            if (isUtf8) {
                val (_, afterUtf16Length) = readLength8(bytes, cursor)
                val (byteLength, afterByteLength) = readLength8(bytes, afterUtf16Length)
                cursor = afterByteLength
                require(byteLength >= 0 && cursor.toLong() + byteLength <= (offset + chunkSize).toLong()) {
                    "Invalid UTF-8 string length in AXML."
                }
                result += String(bytes, cursor, byteLength, StandardCharsets.UTF_8)
            } else {
                val (charLength, afterLength) = readLength16(bytes, cursor)
                cursor = afterLength
                val byteLength = charLength * 2
                require(charLength >= 0 && cursor.toLong() + byteLength <= (offset + chunkSize).toLong()) {
                    "Invalid UTF-16 string length in AXML."
                }
                result += String(bytes, cursor, byteLength, StandardCharsets.UTF_16LE)
            }
        }
        return result
    }

    private fun readLength8(bytes: ByteArray, offset: Int): Pair<Int, Int> {
        val first = bytes[offset].toInt() and 0xFF
        return if (first and 0x80 != 0) {
            val second = bytes[offset + 1].toInt() and 0xFF
            (((first and 0x7F) shl 8) or second) to (offset + 2)
        } else {
            first to (offset + 1)
        }
    }

    private fun readLength16(bytes: ByteArray, offset: Int): Pair<Int, Int> {
        val first = u16(bytes, offset)
        return if (first and 0x8000 != 0) {
            val second = u16(bytes, offset + 2)
            (((first and 0x7FFF) shl 16) or second) to (offset + 4)
        } else {
            first to (offset + 2)
        }
    }

    private fun typedValue(type: Int, data: Int, strings: List<String>): String = when (type) {
        0x00 -> ""
        0x01 -> "@0x${data.toUInt().toString(16).padStart(8, '0')}"
        0x02 -> "?0x${data.toUInt().toString(16).padStart(8, '0')}"
        0x03 -> stringAt(strings, data).orEmpty()
        0x04 -> Float.fromBits(data).toString()
        0x05, 0x06 -> "0x${data.toUInt().toString(16)}"
        0x10 -> data.toString()
        0x11 -> "0x${data.toUInt().toString(16)}"
        0x12 -> if (data != 0) "true" else "false"
        in 0x1C..0x1F -> String.format(Locale.ROOT, "#%08X", data)
        else -> data.toString()
    }

    private fun ensureNamespaceDeclaration(
        uri: String,
        namespaceByPrefix: MutableMap<String, String>,
        declaredPrefixes: Set<String>,
        declarations: MutableList<Pair<String, String>>
    ) {
        val prefix = prefixForNamespace(uri, namespaceByPrefix)
        if (prefix !in declaredPrefixes && declarations.none { it.first == prefix }) {
            declarations += prefix to uri
        }
    }

    private fun qualifiedName(name: String, namespace: String?, namespaceByPrefix: MutableMap<String, String>): String {
        if (namespace.isNullOrEmpty()) return name
        val prefix = prefixForNamespace(namespace, namespaceByPrefix)
        return if (prefix.isEmpty()) name else "$prefix:$name"
    }

    private fun prefixForNamespace(uri: String, namespaceByPrefix: MutableMap<String, String>): String {
        return namespaceByPrefix.entries.firstOrNull { it.value == uri }?.key
            ?: if (uri == ANDROID_NAMESPACE) {
                namespaceByPrefix["android"] = uri
                "android"
            } else {
                val prefix = "ns${namespaceByPrefix.size}"
                namespaceByPrefix[prefix] = uri
                prefix
            }
    }

    private fun stringAt(strings: List<String>, index: Int): String? =
        if (index < 0 || index >= strings.size) null else strings[index]

    private fun u16(bytes: ByteArray, offset: Int): Int {
        require(offset >= 0 && offset + 2 <= bytes.size) { "Unexpected end of AXML data." }
        return (bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)
    }

    private fun u32(bytes: ByteArray, offset: Int): Long {
        require(offset >= 0 && offset + 4 <= bytes.size) { "Unexpected end of AXML data." }
        return (bytes[offset].toLong() and 0xFF) or
            ((bytes[offset + 1].toLong() and 0xFF) shl 8) or
            ((bytes[offset + 2].toLong() and 0xFF) shl 16) or
            ((bytes[offset + 3].toLong() and 0xFF) shl 24)
    }

    private fun escapeAttribute(value: String): String = value
        .replace("&", "&amp;")
        .replace("\"", "&quot;")
        .replace("<", "&lt;")
        .replace("\n", "&#10;")
        .replace("\r", "&#13;")
        .replace("\t", "&#9;")

    private fun escapeText(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
}
