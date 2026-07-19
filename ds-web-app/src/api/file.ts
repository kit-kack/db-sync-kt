import { $axios } from '@/utils/init-axios'

export const fileApis = {
    async listFiles(sceneId: string, domain: string): Promise<FileItem[]> {
        const res = await $axios.get(`/api/file/all`, { params: { sceneId, domain } })
        return res.data
    },

    async content(sceneId: string, domain: string, filename: string) {
        const res = await $axios.get(`/api/file/content`, { params: { sceneId, domain, filename } })
        return res.data
    },

    async download(sceneId: string, domain: string, filename: string, alias?: string) {
        $axios
            .get(`/api/file/download`, {
                params: { sceneId, domain, filename, alias },
            })
            .then((res) => triggerBrowserDownload(res, alias || filename))
    },
}

export interface FileItem {
    filename: string
    time: number
    size: number
    isLatest: boolean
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
}
