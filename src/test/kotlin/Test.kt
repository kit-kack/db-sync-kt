import com.kit.dbsync.DbKits
import com.kit.dbsync.sync.syncStructureAndData
import kotlin.test.Test

class Test{
    @Test
    fun test(){
        DbKits.execute("苏州") {
            it.syncStructureAndData()
        }
    }
}