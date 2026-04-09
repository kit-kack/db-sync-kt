dependencies {

    implementation("org.jgrapht:jgrapht-core:1.5.2")


//    // 引入所有ds-core-dialect依赖
    api(project(":ds-core:base"))
    rootProject.file("ds-core/dialect").list()!!.forEach { filename ->
        implementation(project(":ds-core:dialect:${filename}"))
    }
}