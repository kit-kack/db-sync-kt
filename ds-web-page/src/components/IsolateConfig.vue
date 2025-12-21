<template>
    <t-form class="w-full h-[50vh]" size="small" label-align="top">
        <t-form-item label="后端服务地址">
            <t-input placeholder="请输入后端服务地址" v-model="appUrl"></t-input>
        </t-form-item>
        <t-form-item label="管理员访问地址">
            <t-input type="password" v-model="adminVisitUrl"></t-input>
        </t-form-item>
        <t-form-item label="管理员账号">
            <t-input type="password" v-model="adminAccount"></t-input>
        </t-form-item>
        <t-form-item label="管理员密码">
            <t-input type="password" v-model="adminPassword"></t-input>
        </t-form-item>
    </t-form>
</template>

<script lang="ts" setup>
import type { ModalConfirmOptionsOrProps } from '@/utils/showModal'
import { onMounted, ref } from 'vue'

const props = defineProps<ModalConfirmOptionsOrProps<void>>()

const appUrl = ref('')
const adminVisitUrl = ref('')
const adminAccount = ref('')
const adminPassword = ref('')

onMounted(() => {
    // 上面四个变量从相应的地方取值
    if (import.meta.env.MODE === 'isolate') {
        appUrl.value = localStorage.getItem('appUrl') || ''
        adminVisitUrl.value = localStorage.getItem('adminVisitUrl') || ''
        adminAccount.value = localStorage.getItem('adminAccount') || ''
        adminPassword.value = localStorage.getItem('adminPassword') || ''
    }
    if (import.meta.env.MODE === 'utools') {
        appUrl.value = utools.dbStorage.getItem('appUrl') || ''
        adminVisitUrl.value = utools.dbCryptoStorage.getItem('adminVisitUrl') || ''
        adminAccount.value = utools.dbCryptoStorage.getItem('adminAccount') || ''
        adminPassword.value = utools.dbCryptoStorage.getItem('adminPassword') || ''
    }

    props.onConfirm(async () => {
        if (import.meta.env.MODE === 'isolate') {
            localStorage.setItem('appUrl', appUrl.value)
            localStorage.setItem('adminVisitUrl', adminVisitUrl.value)
            localStorage.setItem('adminAccount', adminAccount.value)
            localStorage.setItem('adminPassword', adminPassword.value)
        }
        if (import.meta.env.MODE === 'utools') {
            utools.dbStorage.setItem('appUrl', appUrl.value)
            utools.dbCryptoStorage.setItem('adminVisitUrl', adminVisitUrl.value)
            utools.dbCryptoStorage.setItem('adminAccount', adminAccount.value)
            utools.dbCryptoStorage.setItem('adminPassword', adminPassword.value)
        }
    })
})
</script>

<style></style>
