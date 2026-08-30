rootProject.name = "db-sync"

fun isIgnoreFile(filename: String): Boolean {
    if (filename.startsWith(".")) {
        return true
    }
    return when (filename) {
        "dist", "target", "node_modules", "build" -> true
        else -> false
    }
}

fun loadProject(file: File, prefix: String = "") {
    if (isIgnoreFile(file.name)) {
        return
    }
    val projectPath = "$prefix:${file.name}"
    // 判断是否存在build.gradle.kts文件
    if (File(file, "build.gradle.kts").exists()) {

        include(projectPath)
        val p = project(projectPath)
        p.name = "ds-sync-" + file.name
        println("Loading project ${p.name} ${p.path}")
//        project(projectPath).name = "db-sync-${file.name}"
    }
    // 不存在查询子目录
    file.listFiles()?.forEach { loadProject(it, projectPath) }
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
