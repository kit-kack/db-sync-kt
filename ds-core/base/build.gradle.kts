dependencies {
    api("org.springframework.boot:spring-boot-starter-jdbc")
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin")
    api("org.jetbrains.kotlin:kotlin-reflect")

    // kitool
    api(kit.kitool.common)
    api("cn.hutool:hutool-core:5.8.41")
}