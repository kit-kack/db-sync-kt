dependencies {
    compileOnly(project(":ds-core:ds-sync-base"))
    implementation(project(":ds-core:dialect:ds-sync-mysql"))
    implementation(project(":ds-core:dialect:ds-sync-oracle"))
}
