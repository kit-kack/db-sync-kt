dependencies {
    api(project(":ds-core:base"))
    api(project(":ds-core:dialect:postgresql")) {
        exclude("org.postgresql", "postgresql")
    }
    compileOnly("cn.com.kingbase:kingbase8:8.6.0")
}
