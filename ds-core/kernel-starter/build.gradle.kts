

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
    api(project(":ds-core:ds-sync-kernel-api"))
    getAllDialectProjectList().forEach{ path ->
        implementation(project(path))
    }
    implementation("org.mapdb:mapdb:3.1.0")
}