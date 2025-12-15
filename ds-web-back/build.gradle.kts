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
    api(project(":ds-core"))
    implementation("com.h2database:h2")
    implementation("org.springframework.boot:spring-boot-starter-aop")
    implementation("org.springframework.boot:spring-boot-starter-web")
    developmentOnly("org.springframework.boot:spring-boot-devtools")
    implementation("com.mybatis-flex:mybatis-flex-spring-boot3-starter:1.11.4")
    implementation("com.mybatis-flex:mybatis-flex-kotlin-extensions:1.1.3")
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
    sourceDir = rootProject.file("ds-web-page")
//    disabled = true
}
