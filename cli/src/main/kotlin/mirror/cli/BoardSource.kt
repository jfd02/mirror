package mirror.cli

import kotlin.io.path.relativeTo

// The render paths are app-relative, including in a sparse monorepo checkout.
// Only publish a GitHub slug, revision and relative path, never clone credentials.
internal fun boardSource(app: App): Map<String, String>? {
    val git = app.fetch.str("git").removeSuffix("/").removeSuffix(".git")
    val slug = Regex("""(?:https://github\.com/|git@github\.com:)([\w.-]+/[\w.-]+)""")
        .matchEntire(git)?.groupValues?.get(1) ?: return null
    // A moving ref has its own worktree. Link to the exact snapshot used for this board.
    val checkout = app.version?.checkout ?: (REPO / app.fetch.str("into", "demo/${app.name}")).real()
    if (!app.root.startsWith(checkout)) return null
    return mapOf("repo" to slug, "revision" to (app.version?.commit ?: app.fetch.str("commit").ifBlank { "HEAD" }),
        "path" to app.root.relativeTo(checkout).joinToString("/"))
}
