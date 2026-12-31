/* Tests on a real Paper server with scripted players: ./gradlew serverTest
   It uses the server files that start-server.cmd downloaded to demo/run. None of them are in this project. */
val files = rootDir.resolve("demo/run")
val server = files.resolve("versions/1.21.11/paper-1.21.11.jar")

dependencies {
    "compileOnly"(files(server))
    "compileOnly"(fileTree(files.resolve("libraries")) { include("**/*.jar") })
    "implementation"(project(":paper"))
}

tasks {
    named<JavaCompile>("compileJava") { enabled = server.exists() }
    named<Jar>("jar") {
        dependsOn(configurations["runtimeClasspath"])
        manifest { attributes("paperweight-mappings-namespace" to "mojang") }
        from(configurations["runtimeClasspath"].elements.map { all -> all.filter { it.asFile.name.matches(Regex("(core|paper)-.*\\.jar")) }.map { zipTree(it) } })
        from(rootDir.resolve("demo/src/main/resources")) { include("animations/**") }
        duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    }
    register<JavaExec>("serverTest") {
        dependsOn("jar")
        classpath = files(named<Jar>("jar"))
        mainClass = "onimaru.realserver.Launcher"
        args(files.path, named<Jar>("jar").get().archiveFile.get().asFile.path, projectDir.resolve("run").path, gradle.gradleUserHomeDir.resolve("caches/run-task-jars/paper/jars/1.21.11").path)
    }
}
