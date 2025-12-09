package com.kit.dbsync.web.api

import com.fasterxml.jackson.annotation.JsonView
import com.kit.dbsync.web.configuration.AdminVisit
import com.kit.dbsync.web.configuration.GeneralView
import com.kit.dbsync.web.model.*
import com.kit.dbsync.web.support.AdminSessionHolder
import com.kit.dbsync.web.support.SceneCheckMisc
import com.kit.dbsync.web.support.WebMisc
import com.mybatisflex.kotlin.extensions.kproperty.eq
import com.mybatisflex.kotlin.extensions.mapper.deleteByCondition
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter


@RestController
@RequestMapping("/api/scene")
@CrossOrigin(origins = ["*"])
class RemoteSceneApiController(
    private val adminSessionHolder: AdminSessionHolder,
    private val sceneMapper: SceneMapper,
    private val visitMapper: VisitMapper,
    private val moduleService: ModuleService
) {


    @GetMapping("/all")
    fun listAll(): List<Scene>{
        val list = if(adminSessionHolder.isAdminVisit()){
            sceneMapper.listAll()
        }else {
            sceneMapper.listAllWithPolicy(WebMisc.getCurrentSessionId())
        }
        return list
    }

    @GetMapping("/detail/{sceneId}")
    @JsonView(GeneralView::class)
    fun detail(@PathVariable sceneId: String): Scene{
        val scene = sceneMapper.selectOneById(sceneId)
        if(scene != null){
            scene.moduleList = moduleService.listAllOfScene(sceneId)
        }
        return scene
    }

    @GetMapping("/init")
    @AdminVisit
    fun initScene(): Scene {
        val newMaxSort = sceneMapper.selectMaxSort() + 1
        val initConfiguration = RemoteSceneApiController::class.java.getResourceAsStream("/db-sync-template/sync.yml")?.bufferedReader()?.readText() ?: ""
        val scene = Scene()
        scene.id = WebMisc.globalId()
        scene.name = "场景-${LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))}-${newMaxSort}"
        scene.configuration = initConfiguration
        scene.sort = newMaxSort
        sceneMapper.insert(scene)
        return scene
    }


    @PostMapping
    @Transactional
    @AdminVisit
    fun saveScene(@RequestBody scene: Scene){
        checkNotNull(scene.id)
        SceneCheckMisc.INSTANCE.checkSceneOperate(scene.id!!)
        sceneMapper.update(scene,true)
        moduleService.saveModuleListOfScene(scene.id!!, scene.moduleList)
    }


    @DeleteMapping("/{sceneId}")
    @Transactional
    @AdminVisit
    fun deleteScene(@PathVariable sceneId: String){
        SceneCheckMisc.INSTANCE.checkSceneOperate(sceneId)
        sceneMapper.deleteById(sceneId)
        visitMapper.deleteByCondition {
            Visit::sceneId eq sceneId
        }
        moduleService.mapper.deleteByCondition {
            Module::sceneId eq sceneId
        }
    }
}
