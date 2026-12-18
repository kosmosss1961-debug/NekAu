pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
        // TDLib is published here as com.github.tdlibx:td.
        maven { url = uri("https://jitpack.io") }
    }
}

rootProject.name = "NekoAyu"

include(":app")
