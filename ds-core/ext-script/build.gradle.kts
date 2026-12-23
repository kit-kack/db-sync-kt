dependencies {

    compileOnly(project(":ds-core:ds-sync-kernel-starter"))

    implementation(kit.kotlin.scripting.jvm)
    implementation(kit.kotlin.scripting.jvm.host)
    implementation(kit.kotlin.compiler.embeddable)
    implementation(kit.kotlin.scripting.compiler.embeddable)
    implementation("com.h2database:h2")


    // Kotlin Coroutines
    api(kit.kotlinx.coroutines.core)
    api(kit.kotlinx.coroutines.jdk8)


}