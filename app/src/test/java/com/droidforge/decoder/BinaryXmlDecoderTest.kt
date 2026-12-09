package com.droidforge.decoder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets

class BinaryXmlDecoderTest {
    @Test
    fun returnsReadableXmlUnchanged() {
        val xml = "<manifest package=\"com.example\" />"
        assertEquals(xml, BinaryXmlDecoder.decode(xml.toByteArray(StandardCharsets.UTF_8)))
    }

    @Test
    fun decodesBinaryManifestPackageAttribute() {
        val decoded = BinaryXmlDecoder.decode(minimalBinaryManifest())
        assertTrue(decoded.contains("<manifest"))
        assertTrue(decoded.contains("package=\"com.example.demo\""))
        assertTrue(decoded.contains("xmlns:android=\"http://schemas.android.com/apk/res/android\""))
        assertTrue(decoded.contains("</manifest>"))
    }

    private fun minimalBinaryManifest(): ByteArray {
        val strings = listOf(
            "android",
            "http://schemas.android.com/apk/res/android",
            "manifest",
            "package",
            "com.example.demo"
        )
        val chunks = listOf(
            stringPool(strings),
            node(0x0100, u32(0) + u32(1)),
            node(
                0x0102,
                u32(0xFFFFFFFFL) + u32(2) + u16(20) + u16(20) + u16(1) + u16(0) + u16(0) + u16(0) +
                    u32(0xFFFFFFFFL) + u32(3) + u32(4) + u16(8) + byteArrayOf(0, 3) + u32(4)
            ),
            node(0x0103, u32(0xFFFFFFFFL) + u32(2)),
            node(0x0101, u32(0) + u32(1))
        )
        val body = chunks.fold(ByteArray(0)) { acc, chunk -> acc + chunk }
        return u16(0x0003) + u16(8) + u32((8 + body.size).toLong()) + body
    }

    private fun stringPool(strings: List<String>): ByteArray {
        val data = ByteArrayOutputStream()
        val offsets = mutableListOf<Int>()
        strings.forEach { value ->
            offsets += data.size()
            val encoded = value.toByteArray(StandardCharsets.UTF_8)
            data.write(length8(value.length))
            data.write(length8(encoded.size))
            data.write(encoded)
            data.write(0)
        }
        val headerSize = 28
        val stringsStart = headerSize + strings.size * 4
        val size = stringsStart + data.size()
        val header = u16(0x0001) + u16(headerSize) + u32(size.toLong()) +
            u32(strings.size.toLong()) + u32(0) + u32(0x100) +
            u32(stringsStart.toLong()) + u32(0)
        val offsetBytes = offsets.fold(ByteArray(0)) { acc, value -> acc + u32(value.toLong()) }
        return header + offsetBytes + data.toByteArray()
    }

    private fun node(type: Int, extension: ByteArray): ByteArray {
        val size = 16 + extension.size
        return u16(type) + u16(16) + u32(size.toLong()) + u32(1) + u32(0xFFFFFFFFL) + extension
    }

    private fun length8(value: Int): ByteArray = if (value < 0x80) {
        byteArrayOf(value.toByte())
    } else {
        byteArrayOf(((value shr 8) or 0x80).toByte(), value.toByte())
    }

    private fun u16(value: Int): ByteArray = byteArrayOf(value.toByte(), (value shr 8).toByte())

    private fun u32(value: Long): ByteArray = byteArrayOf(
        value.toByte(),
        (value shr 8).toByte(),
        (value shr 16).toByte(),
        (value shr 24).toByte()
    )
}
