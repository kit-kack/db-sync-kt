dependencies {


//    // 引入所有ds-core-dialect依赖
    implementation("org.pf4j:pf4j:${kit.versions.pf4j.get()}")
    api(project(":ds-core:base"))
    api(project(":ds-core:kernel-api"))
    rootProject.file("ds-core/dialect").list()!!.forEach { filename ->
        implementation(project(":ds-core:dialect:${filename}"))
    }
}