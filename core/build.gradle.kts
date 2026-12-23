dependencies {
    api(project(":api"))
    api(project(":physics"))
    compileOnly(libs.paper.api)
    testImplementation(libs.paper.api)
}
