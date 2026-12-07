plugins {
    java
}

group = "beta.teneitri"
version = "1.14"

// Your existing plugin. Its classes are merged into the new jar so the result is ONE plugin.
val originalJar = file("libs/Powerbound-SMP-V1_13.jar")

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:26.2.build.+")
    compileOnly(files(originalJar))
}

tasks.withType<JavaCompile> {
    options.release.set(25)
    options.encoding = "UTF-8"
}

tasks.processResources {
    filteringCharset = "UTF-8"
}

tasks.jar {
    archiveFileName.set("Powerbound-SMP-V1_14.jar")
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    from(zipTree(originalJar)) {
        exclude("plugin.yml", "META-INF/**")
    }
}
