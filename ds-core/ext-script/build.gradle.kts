dependencies {

    compileOnly(project(":ds-core:ds-sync-kernel-starter"))

    val kotlinVersion = kit.versions.kotlin.core.get()

    implementation("org.jetbrains.kotlin:kotlin-scripting-jvm:${kotlinVersion}")
    implementation("org.jetbrains.kotlin:kotlin-scripting-jvm-host:${kotlinVersion}")
    implementation("org.jetbrains.kotlin:kotlin-compiler-embeddable:${kotlinVersion}")
    implementation("org.jetbrains.kotlin:kotlin-scripting-compiler-embeddable:${kotlinVersion}")
    implementation("com.h2database:h2")


    // Kotlin Coroutines
    val coroutinesVersion = kit.versions.kotlin.coroutines.get()
    api("org.jetbrains.kotlinx:kotlinx-coroutines-core:${coroutinesVersion}")
    api("org.jetbrains.kotlinx:kotlinx-coroutines-jdk8:${coroutinesVersion}")


}
