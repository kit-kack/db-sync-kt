// Created by kitkack on 2025/7/27.
package com.kitest.成都智投行

import com.kit.dbsync.core.DbKits
import com.kit.dbsync.core.config.Env
import com.kit.dbsync.dsl.runUseTable
import kotlin.test.Test

enum class FlowType(val type: String,val chinese: String,val sceneId: String?) {
    SAVE("saveData", "保存", "0b034d1a083642b39ab9f8bbb35c2031"),
    DELETE("deleteData", "删除", "bfda066b8c7443739c1eab8b1c864acf"),
    LAST_SUBMIT("lastSubmitData", "最后一步提交", "68be8f5d0c8c4986ad650ac2da35441d"),
    REJECT("rejectData", "退回", "6554321ec04a4d12b7d2d57e332cd94f"),
    CONVERT_OA("convertOa", "数据转OA格式", null);
}

enum class BusinessModule(val service: String,val chinese: String) {
    NFB_DURA_REPAYMENT("bondDuraRepaymentServiceImpl","存续一览-付息兑付")
}

class 流程配置生成 {

    @OptIn(ExperimentalStdlibApi::class)
    @Test
    fun go(){
        DbKits.execute("苏州"){
            runUseTable {
                val flow_event = useTable("flow_event")
                val flow_node_event = useTable("flow_node_event")
                    .column("excvar","businesskey,busiPrimaryKey")
                    .column("field1","result.id,result.id")

                // 遍历map
                BusinessModule.entries.forEach { item ->
                    val busType = item.name
                    val servicePath = item.service
                    val name = item.chinese
                    // 生成对应的五个事件
                    for (flowType in FlowType.entries) {
                        flow_event(
                            "id" to uuid(),
                            "moduleid" to busType,
                            "srvname" to name + flowType.chinese,
                            "srvpath" to servicePath,
                            "methodnm" to flowType.type,
                        ) {
//                            val nodeList = when(flowType){
//                                FlowType.SAVE -> arrayOf( "agree", "submit","save")
//                                FlowType.LAST_SUBMIT -> arrayOf(flowType.type)
//                                else -> arrayOf(flowType.type.replace("Data",""))
//                            }
//
//                            for (node in nodeList) {
//                                flow_node_event(
//                                    "id" to uuid(),
//                                    "depmid" to busType,
//                                    "procdefid" to busType,
//                                    "nodeid" to node,
//                                    "dealopt" to node,
//                                    "sceneId" to flowType.sceneId,
//                                    "eventId" to parent!!["id"]
//                                )
//                            }
                        }
                    }
                }


            }.outputSql(it, Env.DEV)
        }


    }
}