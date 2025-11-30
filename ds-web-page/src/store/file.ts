import { type MaybeRefOrGetter, onMounted, ref, toValue } from 'vue'
import { $axios } from '@/utils/init-axios'
import { MessagePlugin } from 'tdesign-vue-next'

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

export function useFileOperation(props: { sceneName: MaybeRefOrGetter<string> }) {
    const fileList = ref<DbGenFile[]>([])

    function refreshFileList() {
        $axios
            .get('/api/file/all', {
                params: {
                    scene: toValue(props.sceneName),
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
                    scene: toValue(props.sceneName),
                    alias,
                    filename,
                },
            })
            .then((res) => {
                triggerBrowserDownload(res, alias || filename)
            })
    }

    function downloadLatestFile() {
        $axios
            .get('/api/file/download/latest', {
                params: {
                    scene: toValue(props.sceneName),
                },
            })
            .then((res) => {
                triggerBrowserDownload(res, res.headers['filename'])
            })
            .catch((e) => {
                const errorText = e.response?.data?.message || e.message
                console.error(errorText)
                MessagePlugin.error(errorText)
                // this.$message.error("下载失败: " + errorText);
            })
    }

    onMounted(() => {
        refreshFileList()
    })

    return {
        fileList,
        refreshFileList,
        downloadFile,
        downloadLatestFile,
    }
}
