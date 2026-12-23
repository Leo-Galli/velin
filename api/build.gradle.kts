plugins {
    `maven-publish`
}

dependencies {
    compileOnly(libs.paper.api)
    testImplementation(libs.paper.api)
}

java {
    withSourcesJar()
    withJavadocJar()
}

base {
    archivesName.set("velin-api")
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            artifactId = "velin-api"
            from(components["java"])
            pom {
                name.set("Velin API")
                description.set("Public developer API for the Velin association football plugin.")
                url.set("https://github.com/Leo-Galli/velin")
                licenses {
                    license {
                        name.set("MIT License")
                        url.set("https://opensource.org/licenses/MIT")
                    }
                }
                developers {
                    developer {
                        id.set("Leo-Galli")
                        name.set("Leo Galli")
                    }
                }
                scm {
                    url.set("https://github.com/Leo-Galli/velin")
                    connection.set("scm:git:https://github.com/Leo-Galli/velin.git")
                    developerConnection.set("scm:git:https://github.com/Leo-Galli/velin.git")
                }
            }
        }
    }
    repositories {
        maven {
            name = "GitHubPackages"
            url = uri("https://maven.pkg.github.com/leo-galli/velin")
            credentials {
                username = providers.environmentVariable("GITHUB_ACTOR").orElse("Leo-Galli").get()
                password = providers.environmentVariable("GITHUB_TOKEN").orElse("").get()
            }
        }
    }
}

tasks.named("build") {
    dependsOn("publishToMavenLocal")
}
