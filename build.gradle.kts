import org.jetbrains.kotlin.gradle.tasks.KotlinCompile


plugins {
    val kotlinVersion = kit.versions.kotlin.core.get()
    kotlin("jvm") version kotlinVersion apply false
    kotlin("plugin.spring") version kotlinVersion apply false
    alias(kit.plugins.spring.boot) apply false
    alias(kit.plugins.spring.dependency.management) apply false
    alias(kit.plugins.shadow.jar) apply false
    alias(kit.plugins.kitool.web.resource.embed) apply false
    id("java-library")
}

allprojects {
    repositories {
        mavenLocal()
        maven {
            url = uri("https://mirrors.cloud.tencent.com/nexus/repository/maven-public/")
        }

        mavenCentral()
        gradlePluginPortal()
    }
}

val rootKit = kit

subprojects {
    apply(plugin = "kotlin")
    apply(plugin = "org.springframework.boot")
    apply(plugin = "io.spring.dependency-management")
    apply(plugin = "org.jetbrains.kotlin.plugin.spring")
    apply(plugin = "org.jetbrains.kotlin.jvm")


    dependencies {
        testImplementation(kotlin("test"))
    }

    tasks.withType<Test> {
        useJUnitPlatform()
    }



    java {
        toolchain {
            languageVersion = JavaLanguageVersion.of(rootKit.versions.jdk.get())
        }
    }

    tasks.withType<KotlinCompile> {
        compilerOptions {
            freeCompilerArgs.addAll("-Xjsr305=strict", "-Xmulti-dollar-interpolation")
        }
    }


}