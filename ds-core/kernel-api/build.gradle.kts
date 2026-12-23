
dependencies {
    implementation(platform(org.springframework.boot.gradle.plugin.SpringBootPlugin.BOM_COORDINATES))


    // kitool
    api(kit.kitool.common)
    api(kit.kitool.console)
    api(kit.hutool.core)
    api(kit.kotlin.logging)
    api(project(":ds-core:ds-sync-base"))
}