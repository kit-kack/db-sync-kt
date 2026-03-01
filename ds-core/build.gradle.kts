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
}

dependencies {
    api("org.springframework.boot:spring-boot-starter-jdbc")
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin")
    implementation("org.jetbrains.kotlin:kotlin-reflect")

    implementation("org.jetbrains.kotlin:kotlin-scripting-jsr223:2.1.20")
    implementation("org.jetbrains.kotlin:kotlin-scripting-jvm:2.1.20")
    implementation("org.jetbrains.kotlin:kotlin-scripting-jvm-host:2.1.20")
    implementation("org.jetbrains.kotlin:kotlin-compiler-embeddable:2.1.20")
    implementation("org.jetbrains.kotlin:kotlin-scripting-compiler-embeddable:2.1.20")
    testImplementation("org.jetbrains.kotlin:kotlin-scripting-jsr223:2.1.20")

    developmentOnly("org.springframework.boot:spring-boot-devtools")
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit5")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    api("com.google.guava:guava:33.2.0-jre")
    implementation("org.jgrapht:jgrapht-core:1.5.2")

    // Kotlin Coroutines
    api("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.0")
    api("org.jetbrains.kotlinx:kotlinx-coroutines-jdk8:1.10.0")

    // kitool
    api(fileTree("libs"))
    implementation("cn.hutool:hutool-core:5.8.41")
//    implementation("com.github.jsqlparser:jsqlparser:4.4")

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