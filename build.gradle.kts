import org.jetbrains.kotlin.gradle.dsl.JvmTarget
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
    version = rootKit.versions.db.sync.get()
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


    val javaVersion = rootKit.versions.jdk.get()

    tasks.withType<JavaCompile> {
        options.encoding = "UTF-8"
        sourceCompatibility = javaVersion
        targetCompatibility = javaVersion
    }

    tasks.withType<KotlinCompile> {
        compilerOptions {
            freeCompilerArgs.addAll("-Xjsr305=strict", "-Xmulti-dollar-interpolation")
            jvmTarget = JvmTarget.fromTarget(javaVersion)
        }
    }


}
