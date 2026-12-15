pluginManagement {
    operator fun Settings.get(property: String): String {
        return org.gradle.api.internal.plugins.DslObject(this).asDynamicObject.getProperty(property) as String
    }

    repositories {
        gradlePluginPortal()
        maven {
            name = "Fabric"
            url = uri("https://maven.fabricmc.net/")
        }
        mavenCentral()
        mavenLocal()
    }

    plugins {
        id ("net.fabricmc.fabric-loom") version settings["loom_version"]
        id ("org.ajoberstar.grgit") version settings["grgit_version"]
        id ("io.github.CDAGaming.cursegradle") version settings["cursegradle_version"]
        id ("com.modrinth.minotaur") version settings["modrinth_version"]
    }
}