rootProject.name = "db-sync"

fun loadProject(file: File, prefix: String = "") {
    val projectName = "$prefix:${file.name}"
    // 判断是否存在build.gradle.kts文件
    if (File(file, "build.gradle.kts").exists()) {
        include(projectName)
    }
    // 不存在查询子目录
    file.listFiles()?.forEach { loadProject(it, projectName) }
}

rootDir.listFiles().forEach { file ->
    if (file.isDirectory && file.name.startsWith("ds-")) {
        loadProject(file)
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
