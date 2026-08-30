

fun getAllDialectProjectList(): List<String>{
    return  rootProject.allprojects.mapNotNull {
        if(it.path.startsWith(":ds-core:dialect:")){
            it.path
        }else{
            null
        }
    }
}

dependencies {


//    // 引入所有ds-core-dialect依赖
    implementation("org.pf4j:pf4j:${kit.versions.pf4j.get()}")
    api(project(":ds-core:ds-sync-base"))
    api(project(":ds-core:ds-sync-kernel-api"))
    getAllDialectProjectList().forEach{ path ->
        implementation(project(path))
    }
}