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
    }
}

rootProject.name = "shittygameapp"
include(":app")
include(":game-core")
include(":level-generation")
include(":media")
include(":wfc")
include(":verification")
include(":rules-board")
include(":rules-flow")
include(":rules-action")
include(":session")
include(":mechanics-grid")
include(":mechanics-drop")
include(":mechanics-merge")
include(":mechanics-transfer")
include(":mechanics-dispatch")
include(":mechanics-transport")
