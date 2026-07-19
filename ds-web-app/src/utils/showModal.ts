import { modals } from '@mantine/modals'
import type { ModalSettings } from 'node_modules/@mantine/modals/lib/context'
import { useEffect } from 'react'

export interface ModalOptionsOrProps {
    doClose: () => void
}

type PrimiseOrT<T> = T | Promise<T>

export interface ModalConfirmOptionsOrProps<T> extends ModalOptionsOrProps {
    onConfirm: (callback: () => PrimiseOrT<T>) => void
    onClose: (callback: () => PrimiseOrT<void>) => void
    onCancel: (callback: () => PrimiseOrT<void>) => void
    useConfirm: (callback: () => PrimiseOrT<T>, deps?: any[]) => void
    doConfirm: () => void
    doCancel: () => void
}

type ModalInitializer = (options: ModalOptionsOrProps) => Omit<ModalSettings, 'onClose'>

type onCallbackFunc<T> = Pick<ModalConfirmOptionsOrProps<T>, 'onConfirm' | 'onCancel' | 'onClose'>

type onCallbackType<T> = {
    [K in keyof onCallbackFunc<T>]?: Parameters<onCallbackFunc<T>[K]>[0]
}

type ModalConfirmInitializer<T> = (
    options: ModalConfirmOptionsOrProps<T>,
) => Omit<ModalSettings, 'onClose' | 'onConfirm' | 'onCancel'> & onCallbackType<T>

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
    let confirmCallback: onCallbackType<T>['onConfirm'] | null = null
    let closeCallback: onCallbackType<T>['onClose'] | null = null
    let cancelCallback: onCallbackType<T>['onCancel'] | null = null
    let closed: boolean = false

    function useConfirm(callback: () => PrimiseOrT<T>, deps?: any[]) {
        useEffect(() => {
            confirmCallback = callback
        }, deps || [])
    }

    return new Promise<T>((resolve, reject) => {
        function onConfirm(callback: onCallbackType<T>['onConfirm']) {
            confirmCallback = callback
        }
        function onClose(callback: onCallbackType<T>['onClose']) {
            closeCallback = callback
        }
        function onCancel(callback: onCallbackType<T>['onCancel']) {
            cancelCallback = callback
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

        async function doCancel() {
            if (closed) {
                return
            }
            if (cancelCallback) {
                await cancelCallback()
            }
            closed = true
            if (modalId) {
                modals.close(modalId)
                modalId = null
            }
            reject('cancel')
        }

        async function doClose() {
            if (closed) {
                return
            }
            if (closeCallback) {
                await closeCallback()
            }
            closed = true
            if (modalId) {
                modals.close(modalId)
                modalId = null
            }
            reject('close')
        }

        const config = initializer({
            useConfirm,
            doConfirm,
            doCancel,
            doClose,
            onConfirm,
            onClose,
            onCancel,
        })
        if (config.onConfirm) {
            onConfirm(config.onConfirm)
        }
        if (config.onCancel) {
            onCancel(config.onCancel)
        }
        if (config.onClose) {
            onClose(config.onClose)
        }
        modalId = modals.openConfirmModal({
            centered: true,
            overlayProps: {
                backgroundOpacity: 0.55,
                blur: 3,
            },
            closeOnCancel: false,
            closeOnConfirm: false,

            labels: { confirm: '确定', cancel: '取消' },
            ...config,
            onClose: doClose,
            onConfirm: doConfirm,
            onCancel: doCancel,
        })
    })
}
