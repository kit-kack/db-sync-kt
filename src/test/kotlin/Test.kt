import com.kit.dbsync.core.DbKits
import com.kit.dbsync.core.sync.syncStructureAndData
import kotlin.test.Test

class Test{
    @Test
    fun test(){
        DbKits.execute("苏州") {
            it.syncStructureAndData()
        }
    }
}