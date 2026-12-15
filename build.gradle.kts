import com.matthewprenger.cursegradle.CurseArtifact
import com.matthewprenger.cursegradle.CurseProject
import com.matthewprenger.cursegradle.CurseRelation
import com.matthewprenger.cursegradle.Options
import org.ajoberstar.grgit.Grgit
import org.kohsuke.github.GHReleaseBuilder
import org.kohsuke.github.GitHub

buildscript {
    dependencies {
        classpath("org.kohsuke:github-api:${project.property("github_api_version") as String}")
    }
}

plugins {
    id("maven-publish")
    id("idea")
    id("net.fabricmc.fabric-loom")
    id("org.ajoberstar.grgit")
    id("io.github.CDAGaming.cursegradle")
    id("com.modrinth.minotaur")
}

operator fun Project.get(property: String): String {
    return property(property) as String
}

java {
    sourceCompatibility = JavaVersion.VERSION_25
    targetCompatibility = JavaVersion.VERSION_25
}

version = project["mod_version"]
group = project["maven_group"]

val environment: Map<String, String> = System.getenv()
val releaseName = "${name.split("-").joinToString(" ") { it.replaceFirstChar(Char::uppercase) }} ${(version as String).split("+")[0]}"
val releaseType = (version as String).split("+")[0].split("-").let { if(it.size > 1) if(it[1] == "BETA" || it[1] == "ALPHA") it[1] else "ALPHA" else "RELEASE" }
val releaseFile = layout.buildDirectory.file("libs/${base.archivesName.get()}-${version}.jar").get().asFile
val cfGameVersion = (version as String).split("+")[1].let{ if(!project["minecraft_version"].contains("-") && project["minecraft_version"].startsWith(it)) project["minecraft_version"] else "$it-Snapshot"}

fun getChangeLog(): String {
    return "A changelog can be found at https://github.com/lucaargolo/$name/commits/"
}

fun getBranch(): String {
    environment["GITHUB_REF"]?.let { branch ->
        return branch.substring(branch.lastIndexOf("/") + 1)
    }
    val grgit = try {
        extensions.getByName("grgit") as Grgit
    }catch (ignored: Exception) {
        return "unknown"
    }
    val branch = grgit.branch.current().name
    return branch.substring(branch.lastIndexOf("/") + 1)
}

loom {
    accessWidenerPath.set(file("src/main/resources/seasons.accesswidener"))

    mods {
        register("seasons") {
            sourceSet(sourceSets["main"])
        }
    }
}

fabricApi {
    configureTests {
        createSourceSet = true
        modId = "seasons-test"
        enableGameTests = false
        enableClientGameTests = true
        eula = true
    }
}

repositories {
    maven {
        name = "Fabric"
        url = uri("https://maven.fabricmc.net/")
    }
    maven {
        name = "TerraformersMC"
        url = uri("https://maven.terraformersmc.com/releases")
    }
    mavenLocal()
}

dependencies {
    minecraft("com.mojang:minecraft:${project["minecraft_version"]}")

    implementation("net.fabricmc:fabric-loader:${project["loader_version"]}")
    implementation("net.fabricmc.fabric-api:fabric-api:${project["fabric_version"]}")

    localRuntime("com.terraformersmc:modmenu:${project["modmenu_version"]}")
}

configurations.all {
    resolutionStrategy {
        force("net.fabricmc:fabric-loader:${project["loader_version"]}")
    }
}

tasks.processResources {
    duplicatesStrategy = DuplicatesStrategy.INCLUDE

    inputs.property("version", project.version)

    from(sourceSets["main"].resources.srcDirs) {
        include("fabric.mod.json")
        expand(mutableMapOf("version" to project.version))
    }

    from(sourceSets["main"].resources.srcDirs) {
        exclude("fabric.mod.json")
    }
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
    options.release.set(25)
}

java {
    withSourcesJar()
}

tasks.jar {
    from("LICENSE")
}

//Github publishing
tasks.register("github") {
    dependsOn(tasks.jar)
    group = "upload"

    onlyIf { environment.containsKey("GITHUB_TOKEN") }

    doLast {
        val github = GitHub.connectUsingOAuth(environment["GITHUB_TOKEN"])
        val repository = github.getRepository(environment["GITHUB_REPOSITORY"])

        val releaseBuilder = GHReleaseBuilder(repository, version as String)
        releaseBuilder.name(releaseName)
        releaseBuilder.body(getChangeLog())
        releaseBuilder.commitish(getBranch())

        val ghRelease = releaseBuilder.create()
        ghRelease.uploadAsset(releaseFile, "application/java-archive")
    }
}

//Curseforge publishing
val curseReleaseType = releaseType.lowercase()

curseforge {
    environment["CURSEFORGE_API_KEY"]?.let { apiKey = it }

    project(Action<CurseProject> {
        id = project["curseforge_id"]
        changelog = getChangeLog()
        releaseType = curseReleaseType
        addGameVersion(cfGameVersion)
        addGameVersion("Fabric")

        mainArtifact(releaseFile, Action<CurseArtifact> {
            displayName = releaseName
            relations(Action<CurseRelation> {
                requiredDependency("fabric-api")
            })
        })

        afterEvaluate {
            uploadTask.dependsOn("jar")
        }

    })

    options(Action<Options> {
        forgeGradleIntegration = false
    })
}

//Modrinth publishing
modrinth {
    environment["MODRINTH_TOKEN"]?.let { token.set(it) }

    projectId.set(project["modrinth_id"])
    changelog.set(getChangeLog())

    versionNumber.set(version as String)
    versionName.set(releaseName)
    versionType.set(releaseType.lowercase())

    uploadFile.set(tasks.jar.get())

    gameVersions.add(project["minecraft_version"])
    loaders.add("fabric")

    dependencies {
        required.project("fabric-api")
    }
}
tasks.modrinth.configure {
    group = "upload"
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            from(components["java"])
        }
    }

    repositories {
        maven {
            url = uri("https://maven.cafeteria.dev/releases")
            credentials {
                username = environment["MAVEN_USERNAME"]
                password = environment["MAVEN_PASSWORD"]
            }
        }


    }
}

idea {
    module {
        isDownloadSources = true
        isDownloadJavadoc = true
    }
}
