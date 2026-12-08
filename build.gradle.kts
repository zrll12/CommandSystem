plugins {
    kotlin("jvm") version "2.3.10"
    `java-library`
    `maven-publish`
    signing
}

group = "cc.vastsea.zrll"
val centralRelease = providers.gradleProperty("centralRelease").isPresent
version = if (centralRelease) providers.gradleProperty("centralVersion").getOrElse("1.0") else "1.0"

repositories {
    mavenCentral()
    maven("https://hub.spigotmc.org/nexus/content/groups/public/")
    maven("https://libraries.minecraft.net")
}

dependencies {
    testImplementation(kotlin("test"))
    testImplementation("com.mojang:brigadier:1.0.18")
    testImplementation("org.spigotmc:spigot-api:1.20.2-R0.1-SNAPSHOT")
    compileOnly(kotlin("stdlib"))
    compileOnly(kotlin("reflect"))
    testImplementation(kotlin("reflect"))
    compileOnly("org.spigotmc:spigot-api:1.20.2-R0.1-SNAPSHOT")
    compileOnly("com.mojang:brigadier:1.0.18")
}

kotlin {
    jvmToolchain(17)
}

tasks.test {
    useJUnitPlatform()
}

val centralNamespace = project.group.toString()
val centralArtifact = "commandsystem"
val centralStaging = layout.buildDirectory.dir("central/staging")
val releaseVersion = version.toString()
val projectUrl = "https://github.com/zrll12/CommandSystem"

java {
    withSourcesJar()
}

tasks.withType<Jar>().configureEach {
    from("LICENSE") { into("META-INF") }
}

val documentationJar = tasks.register<Jar>("documentationJar") {
    archiveClassifier.set("javadoc")
    from("README.md")
}

publishing {
    publications {
        create<MavenPublication>("mavenJava") {
            from(components["java"])
            groupId = project.group.toString()
            artifactId = project.name
            version = releaseVersion

            if (centralRelease) {
                groupId = centralNamespace
                artifactId = centralArtifact
                artifact(documentationJar)
                pom {
                    name.set("CommandSystem")
                    description.set("Kotlin command framework for Bukkit-compatible Minecraft plugins")
                    url.set(projectUrl)
                    licenses {
                        license {
                            name.set("MIT License")
                            url.set("https://opensource.org/license/mit")
                            distribution.set("repo")
                        }
                    }
                    developers {
                        developer {
                            id.set("zrll12")
                            name.set("zrll")
                        }
                    }
                    scm {
                        connection.set("scm:git:$projectUrl.git")
                        developerConnection.set("scm:git:ssh://git@github.com/zrll12/CommandSystem.git")
                        url.set(projectUrl)
                    }
                }
            }
        }
    }
}

if (centralRelease) {
    tasks.withType<GenerateModuleMetadata>().configureEach { enabled = false }

    publishing.repositories.maven {
        name = "centralStaging"
        url = uri(centralStaging)
    }

    signing {
        val key = providers.environmentVariable("CENTRAL_SIGNING_KEY").orNull
        if (key.isNullOrBlank()) {
            useGpgCmd()
        } else {
            useInMemoryPgpKeys(key, providers.environmentVariable("CENTRAL_SIGNING_PASSPHRASE").orNull.orEmpty())
        }
        sign(publishing.publications["mavenJava"])
    }

    val releasePath = "${centralNamespace.replace('.', '/')}/$centralArtifact/$releaseVersion"
    tasks.register<Zip>("centralBundle") {
        group = "publishing"
        description = "Build a signed upload bundle for Sonatype Central Portal"
        dependsOn("publishMavenJavaPublicationToCentralStagingRepository")
        from(centralStaging) {
            include("$releasePath/*.jar", "$releasePath/*.pom", "$releasePath/*.asc")
            include("$releasePath/*.md5", "$releasePath/*.sha1", "$releasePath/*.sha256", "$releasePath/*.sha512")
            exclude("$releasePath/*.module*")
        }
        destinationDirectory.set(layout.buildDirectory.dir("central"))
        archiveFileName.set("$centralArtifact-$releaseVersion.zip")
    }
}
