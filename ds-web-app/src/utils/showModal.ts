import { modals } from '@mantine/modals'
import { useMount } from 'ahooks'
import type { ModalSettings } from 'node_modules/@mantine/modals/lib/context'

export interface ModalOptionsOrProps {
    doClose: () => void
}

export interface ModalConfirmOptionsOrProps<T> extends ModalOptionsOrProps {
    useConfirm: (callback: () => Promise<T>) => void
    doConfirm: () => void
    doCancel: () => void
}

type ModalInitializer = (options: ModalOptionsOrProps) => Omit<ModalSettings, 'onClose'>

type ModalConfirmInitializer<T> = (
    options: ModalConfirmOptionsOrProps<T>,
) => Omit<ModalSettings, 'onClose'>

export function showModal(initializer: ModalInitializer) {
    let modalId: string | null = null

    return new Promise<void>((resolve) => {
        function doClose() {
            if (modalId) {
                modals.close(modalId)
                modalId = null
            }
            resolve()
        }

        modalId = modals.open({
            centered: true,
            overlayProps: {
                backgroundOpacity: 0.55,
                blur: 3,
            },
            onClose: () => resolve(),
            ...initializer({ doClose }),
        })
    })
}

export function showConfirmModal<T>(initializer: ModalConfirmInitializer<T>) {
    let modalId: string | null = null
    let confirmCallback: (() => Promise<T>) | null = null

    function useConfirm(callback: () => Promise<T>) {
        useMount(() => {
            confirmCallback = callback
            console.log('confirmCallback', confirmCallback)
        })
    }

    return new Promise<T>((resolve, reject) => {
        async function doConfirm() {
            console.log('doConfirm')
            if (confirmCallback) {
                const result = await confirmCallback()
                resolve(result)
            } else {
                reject('confirm')
            }
            if (modalId) {
                modals.close(modalId)
                modalId = null
            }
        }

        function doCancel() {
            if (modalId) {
                modals.close(modalId)
                modalId = null
            }
            reject('cancel')
        }

        function doClose() {
            if (modalId) {
                modals.close(modalId)
                modalId = null
            }
            reject('close')
        }

        modalId = modals.openConfirmModal({
            centered: true,
            overlayProps: {
                backgroundOpacity: 0.55,
                blur: 3,
            },
            closeOnCancel: false,
            closeOnConfirm: false,
            onClose: doClose,
            onConfirm: doConfirm,
            onCancel: doCancel,
            labels: { confirm: '确定', cancel: '取消' },
            ...initializer({ useConfirm, doConfirm, doCancel, doClose }),
        })
    })
}
