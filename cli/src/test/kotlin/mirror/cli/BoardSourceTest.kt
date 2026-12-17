package mirror.cli

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BoardSourceTest {
    private fun sample(git: String) = App(
        "demo", "Demo", (REPO / "demo/repository/Mobile").real(), emptyList(), emptyList(),
        buildJsonObject {}, buildJsonObject {
            put("into", "demo/repository")
            put("commit", "abc123")
            put("git", git)
        }, emptyMap(), null, buildJsonObject {}, emptyList(), buildJsonObject {}, emptyList(), emptyMap(),
    )

    @Test fun resolveNestedApp() {
        for (git in listOf("https://github.com/org/repo.git", "git@github.com:org/repo")) {
            assertEquals(mapOf("repo" to "org/repo", "revision" to "abc123", "path" to "Mobile"), boardSource(sample(git)))
        }
    }

    @Test fun versionUsesResolvedCommitAndWorktreeRelativePath() {
        val version = BoardVersion("feature/buttons", "def456", OUT / "versions/test")
        val app = sample("https://github.com/org/repo.git").copy(version = version)
        assertNull(boardSource(app))
        for (path in listOf("", "apps/Mobile")) {
            assertEquals(mapOf("repo" to "org/repo", "revision" to version.commit, "path" to path),
                boardSource(app.copy(root = version.checkout / path)))
        }
    }

    @Test fun omitCredentialsAndUnrelatedPaths() {
        assertNull(boardSource(sample("https://user@github.com/org/repo.git")))
        assertNull(boardSource(sample("https://github.com/org/repo.git").copy(root = REPO)))
    }
}
