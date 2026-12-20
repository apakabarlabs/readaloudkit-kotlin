pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
    plugins {
        kotlin("jvm") version "2.5.0"
        kotlin("plugin.serialization") version "2.5.0"
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        mavenCentral()
        exclusiveContent {
            forRepository {
                maven("https://maven.pkg.github.com/apakabarlabs/readalign-kotlin") {
                    name = "ReadAlign"
                    credentials {
                        username =
                            providers.gradleProperty("gpr.user").orNull
                                ?: providers.environmentVariable("GITHUB_ACTOR").orNull
                        password =
                            providers.gradleProperty("gpr.key").orNull
                                ?: providers.environmentVariable("GITHUB_TOKEN").orNull
                    }
                }
            }
            filter { includeGroup("fm.apakabar") }
        }
    }
}

rootProject.name = "readaloudkit-kotlin"
