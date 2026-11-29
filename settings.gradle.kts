pluginManagement {
    repositories {
        google()
        // Maven Central via repo1-adressen (samma arkiv, fungerar bakom fler proxyer)
        maven("https://repo1.maven.org/maven2")
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        // Maven Central via repo1-adressen (samma arkiv, fungerar bakom fler proxyer)
        maven("https://repo1.maven.org/maven2")
    }
}
rootProject.name = "samsyn"
include(":app")
