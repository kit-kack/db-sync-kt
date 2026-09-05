dependencies {
    compileOnly(project(":ds-core:ds-sync-kernel-starter"))
    compileOnly("org.springframework.boot:spring-boot-starter-web")

    val saTokenVersion = kit.versions.sa.token.get()
    implementation("cn.dev33:sa-token-spring-boot3-starter:${saTokenVersion}")
    implementation("cn.dev33:sa-token-jwt:${saTokenVersion}")
}