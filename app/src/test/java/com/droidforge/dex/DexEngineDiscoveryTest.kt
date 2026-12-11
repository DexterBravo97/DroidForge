package com.droidforge.dex

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DexEngineDiscoveryTest {
    @Test
    fun discoversRootAndNestedDexFilesFromProjectRoot() {
        val root = createTempDir(prefix = "droidforge-dex-root-")
        try {
            File(root, "classes.dex").writeBytes(byteArrayOf(1, 2, 3))
            File(root, "classes2.dex").writeBytes(byteArrayOf(4, 5, 6))
            val assets = File(root, "assets").apply { mkdirs() }
            File(assets, "audience_network.dex").writeBytes(byteArrayOf(7, 8, 9))
            val hidden = File(root, ".droidforge-smali").apply { mkdirs() }
            File(hidden, "generated.dex").writeBytes(byteArrayOf(10, 11, 12))

            val names = DexEngine.findDexFiles(root)
                .map { it.relativeTo(root).invariantSeparatorsPath }
                .toSet()

            assertEquals(setOf("classes.dex", "classes2.dex", "assets/audience_network.dex"), names)
            assertTrue(names.contains("classes.dex"))
        } finally {
            root.deleteRecursively()
        }
    }
}
