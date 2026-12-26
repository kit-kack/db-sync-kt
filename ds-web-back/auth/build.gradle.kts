dependencies {
    compileOnly(project(":ds-core:ds-sync-kernel-starter"))
    compileOnly("org.springframework.boot:spring-boot-starter-web")

    implementation(kit.mybatis.flex.spring.boot3.starter)
    implementation(kit.sa.token.spring.boot3.starter)
}
