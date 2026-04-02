dependencies {
    api(project(":ds-core:base"))
    api(project(":ds-core:dialect:postgresql"))
    runtimeOnly("cn.com.kingbase:kingbase8:8.6.0")
}
