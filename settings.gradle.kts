rootProject.name = "db-sync"
rootDir.listFiles().forEach { file ->
    if (file.isDirectory && file.name.startsWith("ds-")) {
        // 判断是否存在build.gradle.kts文件
        if (File(file, "build.gradle.kts").exists()) {
            include(file.name)
        }
    }
}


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