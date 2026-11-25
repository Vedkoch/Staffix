plugins {
    java
}

group = "dev.staffix"
version = "1.5.0"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    // If this fails to resolve, replace "+" with an exact build, e.g. 26.2.build.56-alpha
    compileOnly("io.papermc.paper:paper-api:26.2.build.+")
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
}

tasks {
    processResources {
        filesMatching("plugin.yml") {
            // plugin.yml contains ${project.version}
            expand("project" to mapOf("version" to project.version.toString()))
        }
    }
    jar {
        archiveFileName.set("Staffix-${project.version}.jar")
    }
}
