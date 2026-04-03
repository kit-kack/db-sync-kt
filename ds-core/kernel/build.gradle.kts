dependencies {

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


//    // 引入所有ds-core-dialect依赖
    api(project(":ds-core:base"))
    rootProject.file("ds-core/dialect").list()!!.forEach { filename ->
        implementation(project(":ds-core:dialect:${filename}"))
    }
}