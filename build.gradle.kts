import com.kit.kitool.web.resource.embed.WebResourceEmbedExtension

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
}

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-jdbc")
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin")
    implementation("org.jetbrains.kotlin:kotlin-reflect")
    implementation("org.jetbrains.kotlin:kotlin-scripting-jsr223:2.1.20")
    testImplementation("org.jetbrains.kotlin:kotlin-scripting-jsr223:2.1.20")
    developmentOnly("org.springframework.boot:spring-boot-devtools")
    testImplementation("org.springframework.boot:spring-boot-starter-test")
    testImplementation("org.jetbrains.kotlin:kotlin-test-junit5")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    // h2
    implementation("com.h2database:h2")
    implementation("com.google.guava:guava:33.2.0-jre")
    implementation("org.jgrapht:jgrapht-core:1.5.2")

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

configure<WebResourceEmbedExtension>{
}
