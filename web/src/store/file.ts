import {type MaybeRefOrGetter, ref, toValue} from "vue";
import {$axios} from "@/utils/init-axios";

export interface DbGenFile{
  filename: string;
  size: number;
  time: number;
}

function triggerBrowserDownload(res: any, filename: string){
  const blob = new Blob([res.data]);
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a");
  a.href = url;
  a.download = filename;
  a.click();
  URL.revokeObjectURL(url);
  a.remove();
  //   this.$message.success("下载成功");
}


export function useFileOperation(props: {
  sceneName: MaybeRefOrGetter<string>
}){
  const fileList = ref<DbGenFile[]>([])

  function refreshFileList(){
    $axios.get("/api/file/all",{
      params: {
        scene: toValue(props.sceneName)
      }
    }).then((res) =>{
      fileList.value = res.data
    })
  }


  function downloadFile(filename: string){
    $axios.get("/api/file/download",{
      params: {
        scene: toValue(props.sceneName),
        filename,
      },
    }).then(res => {
      triggerBrowserDownload(res,filename)
    })
  }

  function downloadLatestFile() {
    $axios
      .get("/api/file/download/latest", {
        params: {
          scene: toValue(props.sceneName),
        },
      })
      .then((res) => {
        triggerBrowserDownload(res,res.headers["filename"])
      })
      .catch((e) => {
        const errorText = e.response?.data?.message || e.message;
        console.error(errorText);
        // this.$message.error("下载失败: " + errorText);
      });
  }


  return {
    fileList,
    refreshFileList,
    downloadFile,
    downloadLatestFile,
  }
}
