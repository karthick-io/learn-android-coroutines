pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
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

rootProject.name = "learn-android-coroutines"

include(":app")
include(":examples:01-basics")
include(":examples:02-cancellation")
include(":examples:03-error-handling")
include(":examples:04-flows")
include(":examples:05-callbacks")
include(":examples:06-testing")
