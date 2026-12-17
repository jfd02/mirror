package mirror.cli

import kotlin.io.path.*

internal object Fetch {
    fun run(app: App) {
        val spec = app.fetch
        if (spec.isEmpty()) fail("${app.name} has no fetch block; point `root` at a checkout instead.")
        val into = REPO / spec.str("into", "demo/${app.name}")
        val fresh = !(into / ".git").exists()
        val sparse = spec.arr("sparse").strings
        if (fresh) {
            into.parent.createDirectories()
            val args = listOf("git", "clone", "--filter=blob:none") +
                (if (sparse.isEmpty()) emptyList() else listOf("--sparse")) + listOf(spec.str("git"), into.toString())
            runChecked(args)
        }
        val git = listOf("git", "-C", into.toString())
        if (sparse.isNotEmpty()) {
            // Apps can share a sparse clone, so retain its existing paths.
            runChecked(git + listOf("sparse-checkout", if (fresh) "set" else "add") + sparse)
        }
        if (spec.bool("commit")) runChecked(git + listOf("checkout", "-q", spec.str("commit")))
        println(app.root)
    }
}
