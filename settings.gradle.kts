pluginManagement {
    includeBuild("build-logic")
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

rootProject.name = "niupitang"

include(
    ":app",
    ":core:design",
    ":core:common",
    ":core:datastore",
    ":data:database",
    ":data:repository",
    ":data:applink",
    ":domain:model",
    ":domain:engine",
    ":domain:usecase",
    ":feature:today",
    ":feature:tasks",
    ":feature:log",
    ":feature:settings",
    ":feature:alarm",
    ":feature:fullscreenstyle",
    ":service:alarmcore",
    ":service:launcher",
    ":service:location",
    ":widget",
)
