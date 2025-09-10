import com.kit.dbsync.core.DbKits
import com.kit.dbsync.core.config.Env
import org.junit.jupiter.api.Test;

public class FlowGen {

    @Test
    fun gen(){
        DbKits.execute {
            val xxxx = it.querySql(Env.DEV,"select * from [[flow_node]] where depmid = 'xxxx' and nodetp not in ('StartEvent','ParallelGateway')");

        }
    }
}
