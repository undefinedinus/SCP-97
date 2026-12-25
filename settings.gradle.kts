pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
        maven("https://maven.fabricmc.net/")
        maven("https://maven.neoforged.net/releases/")
        maven("https://maven.minecraftforge.net/")
        maven("https://maven.kikugie.dev/releases")
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
    id("dev.kikugie.stonecutter") version "0.10.1"
}

rootProject.name = "scp97"

stonecutter {
    create(rootProject) {
        for (mc in listOf("1.21.11", "26.1", "26.1.1", "26.1.2", "26.2", "26.3", "26.4", "26.4.1")) {
            // 1.21.11 is the only obfuscated target, so only it needs Loom's remapping plugin.
            version("$mc-fabric", mc).buildscript = if (mc == "1.21.11") "fabric-remap.gradle.kts" else "fabric.gradle.kts"
            version("$mc-neoforge", mc).buildscript = "neoforge.gradle.kts"
            version("$mc-forge", mc).buildscript = "forge.gradle.kts"
        }
        vcsVersion = "26.4.1-fabric"
    }
}
