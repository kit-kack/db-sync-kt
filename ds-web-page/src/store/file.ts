import { onMounted, ref } from 'vue'
import { $axios } from '@/utils/init-axios'

export interface DbGenFile {
    filename: string
    size: number
    time: number
}

function triggerBrowserDownload(res: any, filename: string) {
    const blob = new Blob([res.data])
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = filename
    a.click()
    URL.revokeObjectURL(url)
    a.remove()
    //   this.$message.success("下载成功");
}

export function useFileOperation({ sceneId }: { sceneId: string }) {
    const fileList = ref<DbGenFile[]>([])

    function refreshFileList() {
        $axios
            .get('/api/file/all', {
                params: {
                    sceneId,
                },
            })
            .then((res) => {
                fileList.value = res.data
            })
    }

    function downloadFile(filename: string, alias?: string) {
        $axios
            .get('/api/file/download', {
                params: {
                    sceneId,
                    alias,
                    filename,
                },
            })
            .then((res) => {
                triggerBrowserDownload(res, alias || filename)
            })
    }

    onMounted(() => {
        refreshFileList()
    })

    return {
        fileList,
        refreshFileList,
        downloadFile,
    }
}
