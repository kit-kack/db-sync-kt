
dependencies {
    implementation(platform(org.springframework.boot.gradle.plugin.SpringBootPlugin.BOM_COORDINATES))


    // kitool
    api(kit.kitool.common)
    api(kit.kitool.console)
    api("cn.hutool:hutool-core:5.8.41")
    api(kit.kotlin.logging)
    api(project(":ds-core:ds-sync-base"))
}