dependencies {
    "api"(project(":core"))
    "compileOnly"("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
    "testImplementation"("io.papermc.paper:paper-api:1.21.11-R0.1-SNAPSHOT")
    "testImplementation"("org.mockbukkit.mockbukkit:mockbukkit-v1.21:4.116.3")      // a pretend server for tests
}
