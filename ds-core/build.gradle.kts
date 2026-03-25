dependencies {
    api("org.springframework.boot:spring-boot-starter-jdbc")
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin")
    api("org.jetbrains.kotlin:kotlin-reflect")

    val kotlinVersion = kit.versions.kotlin.core.get()

    implementation("org.jetbrains.kotlin:kotlin-scripting-jsr223:${kotlinVersion}")
    implementation("org.jetbrains.kotlin:kotlin-scripting-jvm:${kotlinVersion}")
    implementation("org.jetbrains.kotlin:kotlin-scripting-jvm-host:${kotlinVersion}")
    implementation("org.jetbrains.kotlin:kotlin-compiler-embeddable:${kotlinVersion}")
    implementation("org.jetbrains.kotlin:kotlin-scripting-compiler-embeddable:${kotlinVersion}")
    testImplementation("org.jetbrains.kotlin:kotlin-scripting-jsr223:${kotlinVersion}")

    implementation("org.jgrapht:jgrapht-core:1.5.2")

    // Kotlin Coroutines
    val coroutinesVersion = kit.versions.kotlin.coroutines.get()
    api("org.jetbrains.kotlinx:kotlinx-coroutines-core:${coroutinesVersion}")
    api("org.jetbrains.kotlinx:kotlinx-coroutines-jdk8:${coroutinesVersion}")

    // kitool
    api(kit.kitool.common)
    api("cn.hutool:hutool-core:5.8.41")

    // driver
    runtimeOnly("com.mysql:mysql-connector-j")
    runtimeOnly("com.oracle.database.jdbc:ojdbc11")
    runtimeOnly("org.postgresql:postgresql")
    runtimeOnly("cn.com.kingbase:kingbase8:8.6.0")
}