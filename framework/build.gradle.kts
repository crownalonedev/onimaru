subprojects {
    apply(plugin = "java-library")
    apply(plugin = "maven-publish")
    group = "onimaru"; version = "0.1.0"
    repositories { mavenCentral(); maven("https://repo.papermc.io/repository/maven-public/") }
    extensions.configure<JavaPluginExtension> { toolchain.languageVersion = JavaLanguageVersion.of(21); withSourcesJar() }
    // The license travels with the framework, also into the plugins it is built into.
    tasks.withType<Jar> { from(rootDir.resolve("LICENSE")) { into("META-INF"); rename { "LICENSE-onimaru.txt" } } }
    tasks.withType<JavaCompile> { options.encoding = "UTF-8"; options.compilerArgs.addAll(listOf("-Xlint:all,-processing,-classfile")) }
    dependencies {
        "testImplementation"("org.junit.jupiter:junit-jupiter:5.14.4")
        "testRuntimeOnly"("org.junit.platform:junit-platform-launcher:1.14.4")
    }
    tasks.withType<Test> { useJUnitPlatform(); testLogging { events("failed"); showStandardStreams = true; exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL } }
    /* gradle publishAllPublicationsToAddonRepository puts the framework in the Claude add-on, which copies it into new plugins. */
    if (name != "demo" && name != "realserver") extensions.configure<PublishingExtension> { 
        publications.create<MavenPublication>("maven") { artifactId = "onimaru-" + project.name; from(components["java"]) }
        repositories { maven { name = "addon"; url = uri(rootDir.resolve("../addon/template/libs")) } }
    }
}
