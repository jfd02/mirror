package mirror.cli

import kotlin.io.path.*

internal object LocalMaven {
    fun gradleArgs(app: App): List<String> {
        if (app.localMavenRepositories.isEmpty()) return emptyList()
        val data = mirrorData?.takeIf { it.isNotBlank() }
            ?.let { Path(it).toAbsolutePath().normalize() }
            ?: fail("${app.name} uses local Maven repositories. Set MIRROR_DATA to the directory holding them.")
        val repositories = app.localMavenRepositories.map { repo ->
            val relative = Path(repo.str("path"))
            val path = data.resolve(relative).normalize()
            require(!relative.isAbsolute && path != data && path.startsWith(data)) {
                "Local Maven repository path must be relative to MIRROR_DATA: $relative"
            }
            val coordinates = repo.arr("coordinates").strings
            require(coordinates.isNotEmpty() && coordinates.all { coordinate ->
                val parts = coordinate.split(':')
                parts.size == 3 && parts.all { it.isNotBlank() }
            }) { "Local Maven repository $relative needs exact group:artifact:version coordinates" }
            if (!path.isDirectory()) fail("Missing local Maven repository $path. See the setup for ${app.name} in README.md.")
            mapOf("path" to path.toString(), "coordinates" to coordinates)
        }
        return listOf("--init-script", (REPO / "render/local-maven.gradle").toString(),
            "-Pcanvas.localMavenRepositories=${json(repositories)}")
    }
}
