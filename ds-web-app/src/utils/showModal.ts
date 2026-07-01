import { modals } from '@mantine/modals'
import type { ModalSettings } from 'node_modules/@mantine/modals/lib/context'
import { useEffect } from 'react'

export interface ModalOptionsOrProps {
    doClose: () => void
}

export interface ModalConfirmOptionsOrProps<T> extends ModalOptionsOrProps {
    onConfirm: (callback: () => Promise<T>) => void
    useConfirm: (callback: () => Promise<T>, deps?: any[]) => void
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
    let modalTitle: ModalSettings['title'] | null = null
    let closed: boolean = false

    function useConfirm(callback: () => Promise<T>, deps?: any[]) {
        useEffect(() => {
            confirmCallback = callback
        }, deps || [])
    }

    return new Promise<T>((resolve, reject) => {
        function onConfirm(callback: () => Promise<T>) {
            confirmCallback = callback
        }

        async function doConfirm() {
            if (closed) {
                return
            }
            closed = true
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
            if (closed) {
                return
            }
            closed = true
            if (modalId) {
                modals.close(modalId)
                modalId = null
            }
            reject('cancel')
        }

        function doClose() {
            if (closed) {
                return
            }
            closed = true
            if (modalId) {
                modals.close(modalId)
                modalId = null
            }
            reject('close')
        }

        const config = initializer({ useConfirm, doConfirm, doCancel, doClose, onConfirm })
        modalTitle = config.title || ''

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
            ...config,
        })
    })
}
