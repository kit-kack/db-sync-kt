dependencies {
    compileOnly(project(":ds-core:base"))
    api(project(":ds-core:dialect:postgresql")) {
        exclude("org.postgresql", "postgresql")
    }
    implementation("cn.com.kingbase:kingbase8:8.6.0")
}
