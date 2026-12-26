import { $axios } from '@/utils/init-axios'

export const resourceApis = {
    async upload(file: File, remark = '') {
        const formData = new FormData()
        formData.append('file', file)
        formData.append('remark', remark)
        return (await $axios.post<string>('/api/resource/upload', formData)).data
    },
}
