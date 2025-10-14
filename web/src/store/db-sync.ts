import {type MaybeRefOrGetter, ref, toValue} from "vue";
import {$scene, type RunningSessionKey} from "@/store/scene";
import {type DbEvent, useEventLogOperation,type UseEventLogOperationOptions} from "@/store/event";
import {createFetchEventSourceInstance} from "@/utils/fetch-event-source";
import {$axios} from "@/utils/init-axios";
import {MessagePlugin} from "tdesign-vue-next";

type UseDbSyncOperationOptions = UseEventLogOperationOptions & {
  currentSceneRunningKey: MaybeRefOrGetter<RunningSessionKey>,
  emit: (event: 'run-trigger') => void
}

interface DbSyncStatistics{
  data: {
    total: number,
    now: number,
    rate: number
  },
  structure: {
    total: number,
    now: number,
    rate: number
  },
  start: number,
  end: number,
}

export enum DbSyncStatus {
  RUNNING,
  FINISH,
  ERROR
}

export enum FileRefreshFlag{
  INIT,
  NEW,
  LOADED
}


export function useDbSyncOperation(options: UseDbSyncOperationOptions) {
  const {logList, appendEventToLog} = useEventLogOperation(options)
  const statistics = ref<DbSyncStatistics>({
    data: {
      total: 0,
      now: 0,
      rate: 0,
    },
    structure: {
      total: 0,
      now: 0,
      rate: 0,
    },
    start: 0,
    end: 0,
  })
  const status = ref<DbSyncStatus | null>(null);
  const fileRefreshFlag = ref<FileRefreshFlag>(FileRefreshFlag.INIT);
  const fetchEventSource = createFetchEventSourceInstance()


  function resetStatistics() {
    statistics.value = {
      data: {
        total: 0,
        now: 0,
        rate: 0,
      },
      structure: {
        total: 0,
        now: 0,
        rate: 0,
      },
      start: 0,
      end: 0,
    }

    logList.value = []
  }


  function invokeEvent(event: DbEvent){
    const isValidEvent = event && event.source && event.source.startsWith("dbsync-")
    if(!isValidEvent){
      return;
    }
    event.source = event.source.substring(7)
    switch (event.source) {
      case "running":
        if (status.value !== DbSyncStatus.RUNNING) {
          status.value = DbSyncStatus.RUNNING;
          statistics.value.start = event.timestamp;
        }
        break;
      case "sync":
        const target = (event as any).isDataOrElseStructure
          ? statistics.value.data
          : statistics.value.structure;
        target.total = (event as any).totalCount;
        target.now = (event as any).residueCount;
        target.rate = Math.trunc((target.now / target.total) * 100);
        break;
      case "file":
        fileRefreshFlag.value = FileRefreshFlag.NEW;
        break;
      case "finish":
        status.value = DbSyncStatus.FINISH;
        break;
    }
    statistics.value.end = event.timestamp
    appendEventToLog(event)
  }


  async function startDbSync(){
    options.emit('run-trigger')
    resetStatistics()
    const headers: Record<string, any> = {};
    const sessionId = sessionStorage.getItem("dbsessionid");
    if (sessionId) {
      headers["dbsessionid"] = sessionId;
    }
    const currentSceneInstance = toValue($scene);
    try {
      await fetchEventSource.fetch("http://localhost:8080/api/dbsync", {
        onmessage(event) {
          invokeEvent(event.data)
        },
        onerror(event) {
          console.error(event);
          MessagePlugin.error(JSON.stringify(event));
          status.value = DbSyncStatus.ERROR;
        },
        method: "POST",
        body: JSON.stringify({
          configuration: currentSceneInstance.configuration,
          name: currentSceneInstance.name,
        }),
        headers: headers,
      });
    } catch (e) {
      console.error(e);
      status.value = DbSyncStatus.ERROR;
      MessagePlugin.error(JSON.stringify(e));
    }
  }


  function stopDbSync(){
    try {
      fetchEventSource.abort()
    } catch (e) {
      console.error(e);
    }

    if (toValue(options.currentSceneRunningKey)?.type === "self") {
      $axios
        .delete("/api/dbsync", {
          params: {
            scene: toValue($scene).name,
          },
        })
        .then(() => {
          options.emit('run-trigger')
          MessagePlugin.success("终止成功")
        });

    }
  }

  return {
      status,
      statistics,
      fileRefreshFlag,
      startDbSync,
      stopDbSync,
      logList
  }

}
