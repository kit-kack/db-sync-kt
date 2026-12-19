import { $axios } from '@/utils/init-axios'

export type FileKind = 'sql' | 'diff'

export const fileApis = {
    async listFiles(sceneId: string, domain: string): Promise<FileItem[]> {
        const res = await $axios.get(`/api/file/all`, { params: { sceneId, domain } })
        return res.data
    },

    async content(sceneId: string, domain: string, filename: string, kind: FileKind = 'sql') {
        const res = await $axios.get(`/api/file/content`, { params: { sceneId, domain, filename, kind } })
        return res.data
    },

    async download(sceneId: string, domain: string, filename: string, kind: FileKind = 'sql', alias?: string) {
        // 必须指定 responseType=blob：否则 JSON 差异文件会被 axios 自动解析成对象，
        // 再交给 Blob 时变成 "[object Object]"。
        const res = await $axios.get(`/api/file/download`, {
            params: { sceneId, domain, filename, kind },
            responseType: 'blob',
        })
        triggerBrowserDownload(res.data, alias || filename)
    },
}

export interface FileItem {
    filename: string
    kind: FileKind
    time: number
    size: number
    isLatest: boolean
}

function triggerBrowserDownload(data: BlobPart, filename: string) {
    const blob = data instanceof Blob ? data : new Blob([data])
    const url = URL.createObjectURL(blob)
    const a = document.createElement('a')
    a.href = url
    a.download = filename
    a.click()
    URL.revokeObjectURL(url)
    a.remove()
}
