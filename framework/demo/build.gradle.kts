plugins {
    id("com.gradleup.shadow") version "9.6.1"
    id("xyz.jpenilla.run-paper") version "3.1.0"
}

dependencies {
    "implementation"(project(":paper"))
    "compileOnly"("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
    "testImplementation"(project(":render"))
    "testImplementation"("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
    "testImplementation"("org.mockbukkit.mockbukkit:mockbukkit-v1.21:4.116.3")
}

tasks {
    // Looks at the animations: ./gradlew :demo:animations --args="shoot crate", or without --args for the viewer.
    register<JavaExec>("animations") { classpath = configurations.testRuntimeClasspath.get(); mainClass = "onimaru.film.Film"; workingDir = projectDir }
    shadowJar { archiveBaseName = "OnimaruDemo"; archiveClassifier = "" }
    runServer {                                    // the server lives in demo/run
        minecraftVersion("1.21.11")
        systemProperty("textures.onimaru", layout.projectDirectory.dir("run/textures").asFile.path)
    }
}
