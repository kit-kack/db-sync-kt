import { type ModalConfirmOptionsOrProps, showConfirmModal } from '@/utils/showModal'
import { NumberInput, Stack } from '@mantine/core'
import { useState } from 'react'

interface SortStepResult {
    step: number
    start: number
}

function SortStepModalContent({
    useConfirm,
    onConfirm,
}: ModalConfirmOptionsOrProps<SortStepResult>) {
    const [step, setStep] = useState(1)
    const [start, setStart] = useState(1)

    useConfirm(async () => {
        return { step, start }
    }, [step, start])

    return (
        <Stack gap="md">
            <NumberInput
                label="起始值"
                description="排序从该值开始"
                value={start}
                onChange={(val) => setStart(Number(val))}
                min={0}
                step={1}
            />
            <NumberInput
                label="步长"
                description="相邻两项的差值"
                value={step}
                onChange={(val) => setStep(Number(val))}
                min={1}
                step={1}
            />
        </Stack>
    )
}

export function showSortStepModal(genSortAsc: (step: number, start: number) => void) {
    showConfirmModal<SortStepResult>((options) => {
        return {
            title: '设置排序步长',
            size: 'sm',
            children: <SortStepModalContent {...options} />,
        }
    }).then((result) => {
        if (result) {
            genSortAsc(result.step, result.start)
        }
    })
}
