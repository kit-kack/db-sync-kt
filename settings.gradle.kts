rootProject.name = "db-sync"
include("ds-core")
include("ds-web-back")
if (File(rootDir, "ds-joyin-conf").exists()) {
    include("ds-joyin-conf")
}
include("ds-web-back-auth")
include("ds-web-back-ext")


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

dependencyResolutionManagement {
    versionCatalogs {
        create("kit") {
            from(files("versions.toml"))
        }
    }
}