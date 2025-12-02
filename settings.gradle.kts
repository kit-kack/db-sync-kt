rootProject.name = "db-sync"
pluginManagement {
    repositories {
        mavenLocal()
        maven {
            url = uri("https://mirrors.cloud.tencent.com/nexus/repository/maven-public/")
        }
        mavenCentral()
        gradlePluginPortal()

    }
}
include("ds-core")
include("ds-web-back")