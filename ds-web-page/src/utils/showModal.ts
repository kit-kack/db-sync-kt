import { type DialogInstance, type DialogOptions, DialogPlugin } from 'tdesign-vue-next'

export interface ModalConfirmOptionsOrProps<T> {
    onConfirm: (callback: () => Promise<T>) => void
    doConfirm: () => Promise<void>
    doCancel: () => Promise<void>
    doClose: () => Promise<void>
}
type Initializer<T> = (
    options: ModalConfirmOptionsOrProps<T>,
) => Omit<DialogOptions, 'lazy' | 'onClose' | 'onConfirm' | 'onCancel'>

export function showModal<T>(initializer: Initializer<T>): Promise<T> {
    let confirmCallback: (() => Promise<T>) | null = null
    let instance: DialogInstance | null = null

    function onConfirm(callback: () => Promise<T>) {
        confirmCallback = callback
    }

    return new Promise<T>((resolve, reject) => {
        async function doConfirm() {
            if (confirmCallback) {
                resolve(await confirmCallback())
            } else {
                reject('confirm')
            }
            if (instance) {
                instance.destroy()
            }
        }
        async function doCancel() {
            if (instance) {
                instance.destroy()
            }
            reject('cancel')
        }
        async function doClose() {
            if (instance) {
                instance.destroy()
            }
            reject('close')
        }
        instance = DialogPlugin.confirm({
            lazy: true,
            confirmBtn: '保存',
            onClose: doClose,
            onCancel: doCancel,
            onConfirm: doConfirm,
            ...initializer({ onConfirm, doConfirm, doCancel, doClose }),
        })
    })
}
