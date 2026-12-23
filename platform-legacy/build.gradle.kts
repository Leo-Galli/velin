dependencies {
    api(project(":core"))
    implementation(libs.packetevents.spigot)
    compileOnly(libs.paper.api)
    testImplementation(libs.paper.api)
    testImplementation(libs.packetevents.spigot)
}
