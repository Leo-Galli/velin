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
    // Keep API and implementation roots distinct after shading. Official PacketEvents
    // bundling requires both packages; do not minimize or classloading can break.
    relocate("com.github.retrooper", "io.github.leogalli.velin.libs.packetevents.retrooper")
    relocate("io.github.retrooper", "io.github.leogalli.velin.libs.packetevents.retrooperimpl")
    // Paper plugins cannot see server Adventure NBT classes. Bundle and relocate
    // Kyori so PacketEvents loads, and keep Velin sources free of Adventure types
    // that Shadow would rewrite into Paper API calls.
    relocate("net.kyori", "io.github.leogalli.velin.libs.kyori")
}

tasks.named("build") {
    dependsOn(tasks.shadowJar)
}

tasks.named("assemble") {
    dependsOn(tasks.shadowJar)
}
