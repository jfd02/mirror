// Standalone on purpose: the app's own build is never touched. `mirror live <app>` drives it.
pluginManagement {
    repositories {
        gradlePluginPortal()
        google()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        exclusiveContent {
            forRepository { maven("https://jitpack.io") }
            filter { includeGroup("com.github.nanihadesuka.LazyColumnScrollbar") }
        }
    }
}

rootProject.name = "mirror-live"
