plugins {
    java
    id("com.gradleup.shadow") version "9.6.1"
    id("xyz.jpenilla.run-paper") version "3.1.0"
}

group = "PACKAGE"
version = "1.0.0"

repositories {
    maven("libs") { content { includeGroup("onimaru") } }
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
    implementation("onimaru:onimaru-paper:0.1.0")
    testImplementation("onimaru:onimaru-render:0.1.0")
    testImplementation("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
    testImplementation("org.junit.jupiter:junit-jupiter:5.14.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.14.4")
}

java.toolchain.languageVersion = JavaLanguageVersion.of(21)

tasks {
    withType<JavaCompile> { options.encoding = "UTF-8" }
    test { useJUnitPlatform(); testLogging { events("failed"); showStandardStreams = true; exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL } }
    processResources { val v = project.version; inputs.property("version", v); filesMatching("plugin.yml") { expand("version" to v) } }
    // Onimaru goes inside the plugin under its own name, so plugins with different versions of it don't clash.
    shadowJar { archiveClassifier = ""; relocate("onimaru", "PACKAGE.onimaru") }
    jar { enabled = false }
    assemble { dependsOn(shadowJar) }
    // Looks at the animations: ./gradlew animations --args="shoot <name>", or without --args for the viewer.
    register<JavaExec>("animations") { classpath = configurations.testRuntimeClasspath.get(); mainClass = "onimaru.film.Film"; workingDir = projectDir }
    runServer {
        minecraftVersion("1.21.11")
        // Saves how items from Nexo, ItemsAdder and Oraxen look, for the pictures in tests.
        systemProperty("textures.onimaru", layout.projectDirectory.dir("run/textures").asFile.path)
    }
}
