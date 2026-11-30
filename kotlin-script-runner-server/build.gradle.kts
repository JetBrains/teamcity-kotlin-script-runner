plugins {
    kotlin("jvm")
    id ("com.github.rodm.teamcity-server") version "1.5.2"
}


group = "org.jetbrains.teamcity"

val BUNDLED_TOOL_VERSION = "2.1.10"
val pluginVersion = rootProject.extra["pluginVersion"]
val teamcityVersion = rootProject.extra["teamcityVersion"]
version = pluginVersion!!

dependencies {
    provided("com.zaxxer:HikariCP:4.0.3")
    provided("com.google.code.findbugs:jsr305")
    implementation(platform("org.jetbrains.teamcity:bom:$teamcityVersion"))
    agent(project(path = ":kotlin-script-runner-agent", configuration = "plugin"))
    api(project(":kotlin-script-runner-common"))
    api(kotlin("stdlib"))
    provided("org.jetbrains.teamcity.internal:server")
    provided("org.jetbrains.teamcity.internal:server-tools")
}

tasks {
    register<DownloadKotlinTask>("downloadBundled") {
        toolVersion = BUNDLED_TOOL_VERSION
        outputDir.set(File("$buildDir/bundled-download"))
    }

    register<Zip>("includeToolDef") {
        archiveFileName.set("kotlin.compiler.bundled.zip")
        destinationDirectory.set(file("$buildDir/bundled"))

        from(zipTree("$buildDir/bundled-download/kotlin-compiler-$BUNDLED_TOOL_VERSION.zip")) {
            include("kotlinc/**")
            eachFile {
                relativePath = RelativePath(true, *relativePath.segments.drop(1).toTypedArray())
            }
            includeEmptyDirs = false
        }
        from("tools/teamcity-plugin.xml")
        dependsOn(named("downloadBundled"))
    }

    compileKotlin {
        kotlinOptions.jvmTarget = "1.8"
        dependsOn(named("includeToolDef"))
    }
    compileTestKotlin {
        kotlinOptions.jvmTarget = "1.8"
    }
    java {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
}

tasks.getByName<Test>("test") {
    useTestNG {
        suites("/src/test/testng-kotlin-script-runner-server.xml")
    }
}

abstract class DownloadKotlinTask : DefaultTask() {
    @get:Input
    abstract var toolVersion: String

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun download() {
        val destFile = outputDir.file("kotlin-compiler-$toolVersion.zip").get().asFile
        if (!destFile.exists()) {
            val url = "https://github.com/JetBrains/kotlin/releases/download/v$toolVersion/kotlin-compiler-$toolVersion.zip"
            ant.invokeMethod("get", mapOf("src" to url, "dest" to destFile))
        }
    }
}

teamcity {

    version = rootProject.extra["teamcityVersion"] as String
    allowSnapshotVersions = true

    server {
        descriptor = file("../teamcity-plugin.xml")
        tokens = mapOf("Version" to pluginVersion)
        archiveName = "kotlin-script-runner"

        files {
            into("bundled") {
                from("$buildDir/bundled")
            }
        }
        files {
            into("kotlin-dsl") {
                from("kotlin-dsl")
            }
        }
        files {
            into("ui-schemas") {
                from("ui-schemas")
            }
        }
    }

}
