package com.droidforge.apk

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipFile
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.Rule

class ApkBuildEngineTest {
    @get:Rule val temp = TemporaryFolder()

    @Test
    fun buildRestoresCompiledXmlAndUsesLatestAssembledDex() {
        val root = temp.newFolder("decoded-project")
        val manifest = File(root, "AndroidManifest.xml").apply { writeText("<manifest />") }
        val originalXml = byteArrayOf(0x03, 0x00, 0x08, 0x00, 0x08, 0x00, 0x00, 0x00)
        File(root, ".droidforge-original/AndroidManifest.axml").apply { parentFile!!.mkdirs(); writeBytes(originalXml) }
        File(root, ".droidforge-original/source.apk").apply { writeBytes(byteArrayOf(8, 8, 8, 8)) }
        File(root, ".droidforge-original/project.properties").apply { writeText("appName=Test App\\npackageName=com.example.test\\n") }
        File(root, "res/layout/main.xml").apply { parentFile!!.mkdirs(); writeText("<LinearLayout />") }
        val compiledLayout = byteArrayOf(0x03, 0x00, 0x08, 0x00, 0x08, 0x00, 0x00, 0x00)
        File(root, ".droidforge-original/res/layout/main.xml").apply { parentFile!!.mkdirs(); writeBytes(compiledLayout) }
        File(root, "res/drawable/icon.png").apply { parentFile!!.mkdirs(); writeBytes(byteArrayOf(1, 2, 3)) }
        File(root, "res/drawable/icon.png.droidforge-backup").writeBytes(byteArrayOf(9, 9, 9))
        File(root, "res/drawable/icon.png.droidforge-tmp").writeBytes(byteArrayOf(8, 8, 8))
        File(root, "resources.arsc").writeBytes(byteArrayOf(9, 8, 7))
        File(root, ".nomedia").writeBytes(byteArrayOf())
        val originalDex = File(root, "classes.dex").apply { writeBytes(byteArrayOf(1, 1, 1)) }
        val smaliDir = File(root, ".droidforge-smali/classes").apply { mkdirs() }
        File(smaliDir, ".droidforge-source-dex").writeText(originalDex.absolutePath)
        File(root, "dex-output/classes-rebuilt.dex").apply { parentFile!!.mkdirs(); writeBytes(byteArrayOf(7, 7, 7, 7)) }
        File(root, ".droidforge-smali/classes/com/example/Hidden.smali").apply { parentFile!!.mkdirs(); writeText(".class public Lcom/example/Hidden;") }
        File(root, "META-INF/OLD.RSA").apply { parentFile!!.mkdirs(); writeText("old-signature") }

        val result = ApkBuildEngine.buildUnsigned(root)
        assertTrue(result.unsignedApk.isFile)
        assertTrue(result.replacedDexEntries.contains("classes.dex"))
        ZipFile(result.unsignedApk).use { zip ->
            assertArrayEquals(originalXml, zip.getInputStream(zip.getEntry("AndroidManifest.xml")).readBytes())
            assertArrayEquals(compiledLayout, zip.getInputStream(zip.getEntry("res/layout/main.xml")).readBytes())
            assertArrayEquals(byteArrayOf(7, 7, 7, 7), zip.getInputStream(zip.getEntry("classes.dex")).readBytes())
            assertArrayEquals(byteArrayOf(1, 2, 3), zip.getInputStream(zip.getEntry("res/drawable/icon.png")).readBytes())
            assertArrayEquals(byteArrayOf(9, 8, 7), zip.getInputStream(zip.getEntry("resources.arsc")).readBytes())
            assertTrue(zip.getEntry(".droidforge-smali/classes/com/example/Hidden.smali") == null)
            assertTrue(zip.getEntry(".droidforge-original/source.apk") == null)
            assertTrue(zip.getEntry(".droidforge-original/project.properties") == null)
            assertTrue(zip.getEntry("META-INF/OLD.RSA") == null)
            assertTrue(zip.getEntry("res/drawable/icon.png.droidforge-backup") == null)
            assertTrue(zip.getEntry("res/drawable/icon.png.droidforge-tmp") == null)
            assertTrue(zip.getEntry(".nomedia") == null)
        }
        assertTrue(manifest.isFile)
        assertEquals(1, result.validation.dexEntryCount)
        assertTrue(result.validation.entryCount > 0)
        assertTrue(result.validation.manifestSize > 0L)
    }


    @Test
    fun buildRestoresAdditionalCompiledXmlOutsideResDirectory() {
        val root = temp.newFolder("additional-xml-project")
        File(root, "AndroidManifest.xml").writeText("<manifest />")
        val compiledManifest = byteArrayOf(0x03, 0x00, 0x08, 0x00, 0x08, 0x00, 0x00, 0x00)
        File(root, ".droidforge-original/AndroidManifest.axml").apply {
            parentFile!!.mkdirs()
            writeBytes(compiledManifest)
        }
        val compiledAssetXml = byteArrayOf(0x03, 0x00, 0x08, 0x00, 0x08, 0x00, 0x00, 0x00)
        File(root, "assets/layout.xml").apply {
            parentFile!!.mkdirs()
            writeText("<layout />")
        }
        File(root, ".droidforge-original/assets/layout.xml").apply {
            parentFile!!.mkdirs()
            writeBytes(compiledAssetXml)
        }

        val result = ApkBuildEngine.buildUnsigned(root)
        ZipFile(result.unsignedApk).use { zip ->
            assertArrayEquals(
                compiledAssetXml,
                zip.getInputStream(zip.getEntry("assets/layout.xml")).readBytes()
            )
        }
        assertTrue(result.preservedBinaryXmlEntries.contains("assets/layout.xml"))
    }

    @Test
    fun restoreResourceRestoresFirstOriginalBackup() {
        val root = temp.newFolder("restore-project")
        val target = File(root, "res/drawable/icon.png").apply { parentFile!!.mkdirs(); writeBytes(byteArrayOf(1, 2, 3)) }
        val replacement = File(temp.root, "restore-replacement.png").apply { writeBytes(byteArrayOf(7, 7, 7)) }
        ResourceEngineering.replaceResource(root, target, replacement)
        ResourceEngineering.restoreOriginal(root, target)
        assertArrayEquals(byteArrayOf(1, 2, 3), target.readBytes())
        assertTrue(ResourceEngineering.hasOriginalBackup(root, target))
    }

    @Test
    fun inspectResourceTableReadsPackageHeader() {
        val file = File(temp.newFolder("resource-table"), "resources.arsc")
        val tableSize = 12 + 288
        val bytes = ByteBuffer.allocate(tableSize).order(ByteOrder.LITTLE_ENDIAN)
        bytes.putShort(0x0002.toShort())
        bytes.putShort(12.toShort())
        bytes.putInt(tableSize)
        bytes.putInt(1)
        bytes.putShort(0x0200.toShort())
        bytes.putShort(288.toShort())
        bytes.putInt(288)
        bytes.putInt(0x7f)
        val name = "com.example.app".toCharArray()
        for (i in 0 until 128) bytes.putChar(if (i < name.size) name[i] else '\u0000')
        bytes.position(tableSize)
        file.writeBytes(bytes.array())

        val summary = ResourceEngineering.inspectResourceTable(file)
        assertEquals(1L, summary.packageCountDeclared)
        assertEquals(0x7fL, summary.packages.single().packageId)
        assertEquals("com.example.app", summary.packages.single().packageName)
    }

    @Test
    fun resourceReplacementKeepsFirstOriginalBackup() {
        val root = temp.newFolder("resource-project")
        val target = File(root, "res/drawable/icon.png").apply { parentFile!!.mkdirs(); writeBytes(byteArrayOf(1, 2, 3)) }
        val replacement = File(temp.root, "replacement.png").apply { writeBytes(byteArrayOf(4, 5, 6, 7)) }

        ResourceEngineering.replaceResource(root, target, replacement)
        assertArrayEquals(byteArrayOf(4, 5, 6, 7), target.readBytes())
        val backup = File(root, ".droidforge-backups/resources/res/drawable/icon.png")
        assertArrayEquals(byteArrayOf(1, 2, 3), backup.readBytes())

        val secondReplacement = File(temp.root, "replacement2.png").apply { writeBytes(byteArrayOf(8, 9)) }
        ResourceEngineering.replaceResource(root, target, secondReplacement)
        assertArrayEquals(byteArrayOf(1, 2, 3), backup.readBytes())
        assertArrayEquals(byteArrayOf(8, 9), target.readBytes())
    }
}
