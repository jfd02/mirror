package mirror.cli

import java.nio.file.Path
import kotlin.io.path.*
import kotlin.test.*

class BoardVersionTest {
    private fun git(dir: Path, vararg args: String): String {
        val result = captureProcess(listOf("git", "-C", dir.toString(), "-c", "user.name=Test",
            "-c", "user.email=test@example.com") + args)
        assertEquals(0, result.code, result.stderr)
        return result.stdout.trim()
    }

    @Test fun branchAndPullRequestLeaveSparsePinAndOtherVersionsIntact() {
        val root = createTempDirectory("version-test").toRealPath()
        try {
            val origin = (root / "origin").createDirectory()
            val pin = root / "pin"
            git(origin, "init", "-b", "main")
            for (name in listOf("one", "two")) {
                ((origin / name).createDirectory() / "marker").writeText(name)
            }
            git(origin, "add", ".")
            git(origin, "commit", "-m", "pin")
            git(root, "clone", "--sparse", origin.toString(), pin.toString())
            git(pin, "sparse-checkout", "set", "two")
            val initial = git(pin, "rev-parse", "HEAD")

            git(origin, "switch", "-c", "feature/buttons")
            (origin / "one/marker").writeText("branch")
            git(origin, "commit", "-am", "branch")
            git(origin, "update-ref", "refs/pull/42/head", "HEAD")
            val branch = BoardVersion.resolve(pin, "feature/buttons", "branch")
            assertEquals(git(origin, "rev-parse", "HEAD"), branch)
            assertEquals(branch, BoardVersion.resolve(pin, "pr/42", "pr"))
            assertEquals(initial, BoardVersion.resolve(pin, initial.take(9), "old"))
            val tree = BoardVersion.checkout(pin, root / "branch", branch, listOf("one"))
            assertEquals("branch", (tree / "one/marker").readText())
            assertFalse((tree / "two/marker").exists())
            git(origin, "commit", "--allow-empty", "-m", "new")
            val next = BoardVersion.resolve(pin, "feature/buttons", "branch")
            assertNotEquals(branch, next)
            assertEquals(branch, git(tree, "rev-parse", "HEAD"))
            assertEquals(initial, git(pin, "rev-parse", "HEAD"))
            assertEquals("two", git(pin, "sparse-checkout", "list"))
            assertEquals("", git(pin, "status", "--porcelain"))
            assertFailsWith<CliFailure> { BoardVersion.resolve(pin, "../escape", "bad") }
            assertFailsWith<CliFailure> { BoardVersion.resolve(pin, "unknown", "bad") }
        } finally {
            root.removeTree()
        }
    }
}
