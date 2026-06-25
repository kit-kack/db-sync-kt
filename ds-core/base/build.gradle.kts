dependencies {
    api("org.springframework.boot:spring-boot-starter-jdbc")
    api("com.fasterxml.jackson.module:jackson-module-kotlin")
    api("org.jetbrains.kotlin:kotlin-reflect")

    // kitool
    api(kit.kitool.common)
    api(kit.kitool.console)
    api("cn.hutool:hutool-core:5.8.41")
    api(kit.kotlin.logging)
}