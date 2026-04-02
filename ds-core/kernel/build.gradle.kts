dependencies {
    api("org.springframework.boot:spring-boot-starter-jdbc")
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin")
    api("org.jetbrains.kotlin:kotlin-reflect")

    val kotlinVersion = kit.versions.kotlin.core.get()

    implementation("org.jetbrains.kotlin:kotlin-scripting-jvm:${kotlinVersion}")
    implementation("org.jetbrains.kotlin:kotlin-scripting-jvm-host:${kotlinVersion}")
    implementation("org.jetbrains.kotlin:kotlin-compiler-embeddable:${kotlinVersion}")
    implementation("org.jetbrains.kotlin:kotlin-scripting-compiler-embeddable:${kotlinVersion}")

    implementation("org.jgrapht:jgrapht-core:1.5.2")

    // Kotlin Coroutines
    val coroutinesVersion = kit.versions.kotlin.coroutines.get()
    api("org.jetbrains.kotlinx:kotlinx-coroutines-core:${coroutinesVersion}")
    api("org.jetbrains.kotlinx:kotlinx-coroutines-jdk8:${coroutinesVersion}")

    // kitool
    api(kit.kitool.common)
    api("cn.hutool:hutool-core:5.8.41")


//    // 引入所有ds-core-dialect依赖
    api(project(":ds-core:base"))
//    val baseDialectName = "ds-core-dialect"
//    rootProject.file(baseDialectName).list().forEach { filename ->
//        if (filename != "base") {
//            implementation(project(":$baseDialectName:${filename}"))
//        } else {
//            api(project(":$baseDialectName:${filename}"))
//        }
//    }
}