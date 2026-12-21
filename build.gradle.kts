import java.security.MessageDigest
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    kotlin("jvm") version "2.4.21"
    id("net.fabricmc.fabric-loom") version "1.16.2"
    id("maven-publish")
}

version = project.property("mod_version") as String
group = project.property("maven_group") as String

base {
    archivesName.set(project.property("archives_base_name") as String)
}

val targetJavaVersion = 25
java {
    toolchain.languageVersion = JavaLanguageVersion.of(targetJavaVersion)
    withSourcesJar()
}

repositories {
    withType<MavenArtifactRepository>().configureEach {
        if (name == "MavenCentralLWJGL") {
            artifactUrls("https://libraries.minecraft.net/")
            metadataSources {
                mavenPom()
                artifact()
            }
        }
    }
    mavenCentral()
    maven { url = uri("https://pkgs.dev.azure.com/djtheredstoner/DevAuth/_packaging/public/maven/v1") }
    exclusiveContent {
        forRepository {
            ivy("https://github.com/Noamm9/NoammAddons/releases/download/") {
                name = "NoammAddonsReleases"
                patternLayout {
                    artifact("[revision]/[artifact]-[revision]-[classifier].[ext]")
                }
                metadataSources { artifact() }
            }
        }
        filter { includeModule("com.github.Noamm9", "NoammAddons") }
    }
}

dependencies {
    minecraft("com.mojang:minecraft:${project.property("minecraft_version")}")
    implementation("net.fabricmc:fabric-loader:${project.property("loader_version")}")
    implementation("net.fabricmc:fabric-language-kotlin:${project.property("kotlin_loader_version")}")

    implementation("net.fabricmc.fabric-api:fabric-api:${project.property("fabric_version")}")

    runtimeOnly("me.djtheredstoner:DevAuth-fabric:1.2.2")

    // Dear ImGui uses Minecraft's existing GLFW/OpenGL libraries; do not bundle LWJGL again.
    listOf("binding", "lwjgl3", "natives-windows", "natives-linux", "natives-macos").forEach { module ->
        val coordinate = "io.github.spair:imgui-java-$module:1.89.0"
        implementation(coordinate) { isTransitive = false }
        include(coordinate) { isTransitive = false }
    }

    implementation("com.github.Noamm9:NoammAddons:${project.property("noammaddons_version")}:${project.property("minecraft_version")}-${project.property("noammaddons_type")}") {
        isTransitive = false
    }
}

// Content identity includes uncommitted source changes, unlike a Git commit alone.
val critBuildDigest = MessageDigest.getInstance("SHA-256").let { digest ->
    (fileTree("src").files + listOf(file("build.gradle.kts"), file("gradle.properties")))
        .sortedBy { it.relativeTo(projectDir).invariantSeparatorsPath }.forEach { source ->
            digest.update(source.relativeTo(projectDir).invariantSeparatorsPath.toByteArray(Charsets.UTF_8))
            digest.update(source.readBytes())
        }
    digest.digest().joinToString("") { "%02x".format(it.toInt() and 255) }
}

val addonVersion = version.toString()
val manifestValues = listOf("minecraft_version", "loader_version", "kotlin_loader_version", "noammaddons_version")
    .associateWith { providers.gradleProperty(it).get() } + ("version" to addonVersion)

tasks.processResources {
    inputs.properties(manifestValues)
    inputs.property("critBuildDigest", critBuildDigest)
    filteringCharset = "UTF-8"
    filesMatching("fabric.mod.json") { expand(manifestValues) }
    doLast {
        destinationDir.resolve("crits-build.properties").writeText(
            "version=$addonVersion\nbuild=$addonVersion+${critBuildDigest.take(12)}\nsourceSha256=$critBuildDigest\n"
        )
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(targetJavaVersion)
}

tasks.withType<KotlinCompile>().configureEach {
    compilerOptions.jvmTarget.set(JvmTarget.fromTarget(targetJavaVersion.toString()))
}

tasks.jar {
    val licenseSuffix = archiveBaseName.get()
    from("LICENSE.txt") {
        rename { "${it}_$licenseSuffix" }
    }
}

// Executable regression suites share a toolchain and run from both lifecycle entry points.
fun verificationProgram(taskName: String, entry: String) = tasks.register<JavaExec>(taskName) {
    group = "verification"
    description = "Runs $entry"
    dependsOn(tasks.testClasses)
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("com.github.noamm9.untitled.$entry")
    javaLauncher.set(javaToolchains.launcherFor { languageVersion.set(JavaLanguageVersion.of(targetJavaVersion)) })
}

val regressionSuites = listOf(
    verificationProgram("gardenTest", "garden.GardenTestKt"),
    verificationProgram("etherwarpCoreTest", "etherwarp.core.EtherwarpCoreTest"),
    verificationProgram("dungeonClearTest", "autoclear.DungeonClearPolicyTest"),
    verificationProgram("dungeonMapTest", "dungeonmap.DungeonMapLayoutTest"),
    verificationProgram("bloodCampTest", "bloodcamp.BloodCampControllerTest"),
    verificationProgram("bloodCampProfileTest", "bloodcamp.BloodCampProfileTestKt"),
    verificationProgram("masterModeTest", "mastermode.TerracottaWavesTest")
)

tasks.test {
    failOnNoDiscoveredTests.set(false)
    dependsOn(regressionSuites)
}

verificationProgram("replayEtherwarpFixture", "etherwarp.core.EtherwarpFixtureReplay").configure {
    args(providers.gradleProperty("fixture").getOrElse("src/test/resources/etherwarp/diagonal-blocked.json.gz"))
}

val runtimeJar = tasks.jar.flatMap { it.archiveFile }
val addonArchiveTest = verificationProgram("addonArchiveTest", "integration.AddonArchiveTest")
addonArchiveTest.configure {
    dependsOn(tasks.jar)
    inputs.file(runtimeJar)
    args(runtimeJar.get().asFile.absolutePath, manifestValues.getValue("noammaddons_version"), manifestValues.getValue("minecraft_version"))
}
tasks.check { dependsOn(addonArchiveTest) }

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            artifactId = project.property("archives_base_name") as String
            from(components["java"])
        }
    }
}

loom {
    runConfigs.named("client") {
        isIdeConfigGenerated = true
        if (providers.gradleProperty("critMenuPreview").orNull == "true") {
            vmArg("-Dcrits.menuPreview=true")
            programArgs("--width", "1600", "--height", "1000")
        }
        // This flag only exists in enhanced-redefinition JVMs, not a standard JDK 25.
        if (providers.gradleProperty("enhancedClassRedefinition").orNull == "true") {
            vmArg("-XX:+AllowEnhancedClassRedefinition")
        }
    }

    runConfigs.named("server") {
        isIdeConfigGenerated = false
    }
}

afterEvaluate {
    loom.runs.named("client") {
        vmArg("-javaagent:${configurations.compileClasspath.get().find { "sponge-mixin" in it.name }}")
    }
}
