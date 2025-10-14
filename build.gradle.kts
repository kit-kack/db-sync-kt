import com.kit.kitool.web.resource.embed.KitoolWebResourceEmbedGradlePluginPlugin

buildscript {
    dependencies {
        classpath(fileTree("plugins"))
    }
}
apply(plugin = "com.kit.kitool.web-resource-embed")
plugins {
    kotlin("jvm") version "2.1.20"
    kotlin("plugin.spring") version "2.1.20"
    id("org.springframework.boot") version "3.5.4"
    id("io.spring.dependency-management") version "1.1.7"
}

group = "com.kit"
version = "0.0.1-SNAPSHOT"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(17)
    }
}

repositories {
    mavenLocal()
    maven{
        url = uri("https://mirrors.cloud.tencent.com/nexus/repository/maven-public/")
    }
    mavenCentral()
}

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-jdbc")
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin")
    implementation("org.jetbrains.kotlin:kotlin-reflect")
    developmentOnly("org.springframework.boot:spring-boot-devtools")
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit5")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    // h2
    implementation("com.h2database:h2")

    // kitool
    implementation(fileTree("libs"))

    // driver
    runtimeOnly("com.mysql:mysql-connector-j")
    runtimeOnly("com.oracle.database.jdbc:ojdbc11")
    runtimeOnly("org.postgresql:postgresql")
    runtimeOnly("com.kingbase8:kingbase8:8.6.0")
}

kotlin {
    compilerOptions {
        freeCompilerArgs.addAll("-Xjsr305=strict","-Xmulti-dollar-interpolation")
    }
}

tasks.withType<Test> {
    useJUnitPlatform()
}

//
//// create an extension
//
//val sourceDir = project.layout.projectDirectory.dir("web").asFile
//val outputDir = project.layout.projectDirectory.dir("src/main/resources/static/xxx")
//
//val interpreter = "pnpm"
//
////  install
//val install = project.tasks.register("${interpreter}-install", Exec::class.java){
//    workingDir = sourceDir
//    commandLine = listOf("cmd", "/c",  "$interpreter install")
//    isIgnoreExitValue = false
//    val out = ByteArrayOutputStream()
//    standardOutput = out
//    errorOutput = out
//    doLast {
//        println("npm install output:\n${out.toString().trim()}")
//    }
//
//    inputs.files(sourceDir.path + "/package.json")
//}
//
////  build
//val build = project.tasks.register("${interpreter}-build", Exec::class.java){
//    dependsOn(install)
//    workingDir = sourceDir
//    commandLine = listOf("cmd", "/c",  "$interpreter run build")
//    isIgnoreExitValue = false
//    val out = ByteArrayOutputStream()
//    standardOutput = out
//    errorOutput = out
//    doLast {
//        println("npm build output:\n${out.toString().trim()}")
//    }
//
//    inputs.files(sourceDir.path + "/package.json")
//    inputs.dir(sourceDir.path + "/src")
//    outputs.dir(sourceDir.path + "/dist")
//}
//
//// copy dist
//val copyDist = project.tasks.register("copy-dist", Copy::class.java){
//    dependsOn(build)
//    from(File(sourceDir, "dist"))
//
//    into(layout.buildDirectory.dir("resources/main/static"))
//    inputs.dir(sourceDir.path + "/dist")
//    outputs.dir(layout.buildDirectory.dir("resources/main/static"))
//}
//
//// 在内置processResources Task之前运行
//project.tasks.named("processResources"){
//    dependsOn(copyDist)
//    mustRunAfter(copyDist)
////    inputs.dir(outputDir)
//}