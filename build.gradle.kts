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
    id("base")
    id("java-library")
}

val rootKit = kit
allprojects {
    group = "io.github.kit-kack"
    version = rootKit.versions.db.sync.get()
    repositories {
        mavenLocal()
        maven {
            url = uri("https://mirrors.cloud.tencent.com/nexus/repository/maven-public/")
        }

        mavenCentral()
        gradlePluginPortal()
    }


    apply(plugin = "base")
    apply(plugin = "kotlin")
    apply(plugin = "org.springframework.boot")
//    apply(plugin = "io.spring.dependency-management")
    apply(plugin = "org.jetbrains.kotlin.plugin.spring")
    apply(plugin = "org.jetbrains.kotlin.jvm")


    base {
        archivesName.set("db-sync-${name}")
    }

    dependencies {
        testImplementation(kotlin("test"))
        implementation(platform(org.springframework.boot.gradle.plugin.SpringBootPlugin.BOM_COORDINATES))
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
            freeCompilerArgs.addAll("-Xjsr305=strict")
            jvmTarget = JvmTarget.fromTarget(javaVersion)
            // Spring AI @Tool 依赖方法参数名生成工具入参 Schema
            javaParameters = true
        }
    }

}
