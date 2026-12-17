package mirror.cli

import kotlin.io.path.*
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ThirdPartyTest {
    private val root = Path("..").toRealPath()
    private val runtime = root / "live/third_party/runtime"
    private val optional = root / "live/third_party/optional"

    @Test fun sourceHeadersMatchLibraryNotices() {
        val android = root / "live/android"
        val ports = listOf(android / "framework", android / "minikin", android / "compose", root / "native/androidtext")
        val libraries = (runtime.children() + optional.children()).filter { it.isDirectory() }
        for (dir in ports + libraries) {
            val notice = if (dir in ports) android / "NOTICE" else dir / "NOTICE"
            val id = notice.readLines().single { it.startsWith("SPDX-License-Identifier: ") }
            val sources = dir.walk().filter { it.extension in setOf("kt", "cpp", "h") }
            assertTrue(sources.isNotEmpty(), dir.toString())
            for (source in sources) {
                val header = source.useLines { it.takeWhile { line -> line.startsWith("//") }.toList() }
                assertTrue("// $id" in header, "Missing or mismatched license in $source")
            }
        }
    }

    @Test fun distributionIncludesOnlySelectedOptionalNotices() {
        val work = createTempDirectory(Path("build"), "notices-")
        try {
            val selected = work / "staged"
            Live.installSourceNotices(root, selected, work / "plain")
            val plain = work / "plain/licenses"
            for (name in listOf("LICENSE", "NOTICE")) {
                assertEquals((root / name).readText(), (plain / name).readText())
            }
            assertTrue((plain / "Apache-2.0.txt").isRegularFile())
            assertTrue((plain / "android-NOTICE.txt").isRegularFile())
            assertTrue((plain / "appauth/NOTICE").isRegularFile())
            assertFalse((plain / "bitwarden-vault").exists())
            for (name in listOf("bitwarden-vault", "blurhash")) {
                (optional / name).copyTree(selected / name)
            }
            Live.installSourceNotices(root, selected, work / "with-ports")
            val licenses = work / "with-ports/licenses"
            for (file in listOf("bitwarden-vault/LICENSE_GPL.txt", "blurhash/LICENSE", "blurhash/NOTICE")) {
                assertEquals((optional / file).readText(), (licenses / file).readText())
            }
            assertFalse((licenses / "improv-wifi").exists())
            assertFalse(licenses.walk().any { it.extension == "kt" })
        } finally {
            work.removeTree()
        }
    }
}
