
val springFrameworkVersion = kit.versions.spring.boot.get()

dependencies {
    api("org.springframework.boot:spring-boot-starter-jdbc:${springFrameworkVersion}")
    api("com.fasterxml.jackson.module:jackson-module-kotlin:2.19.4")
    api("org.jetbrains.kotlin:kotlin-reflect")

    // kitool
    api(kit.kitool.common)
    api("org.apache.commons:commons-lang3:3.20.0")
    api(kit.kitool.console)
    api("cn.hutool:hutool-core:5.8.41")
    api(kit.kotlin.logging)
    api("com.alibaba:druid:1.2.28")

}