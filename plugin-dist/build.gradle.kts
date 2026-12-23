plugins {
    alias(libs.plugins.shadow)
}

dependencies {
    implementation(project(":core"))
    implementation(project(":platform-paper"))
    implementation(project(":platform-legacy"))
    compileOnly(libs.paper.api)
    testImplementation(libs.paper.api)
}

tasks.processResources {
    val pluginVersion = project.version.toString()
    inputs.property("version", pluginVersion)
    filesMatching(listOf("plugin.yml", "paper-plugin.yml")) {
        expand("version" to pluginVersion)
    }
}

tasks.jar {
    archiveBaseName.set("Velin")
    archiveClassifier.set("thin")
}

tasks.shadowJar {
    archiveBaseName.set("Velin")
    archiveClassifier.set("")
    archiveVersion.set(project.version.toString())
    mergeServiceFiles()
}

tasks.named("build") {
    dependsOn(tasks.shadowJar)
}

tasks.named("assemble") {
    dependsOn(tasks.shadowJar)
}
