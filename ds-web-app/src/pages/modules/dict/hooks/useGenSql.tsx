import { useScriptAction } from '@/hooks/useScriptAction'
import { ALL_GROUPS } from '../../all-groups'
import type { LocalDictGroup } from './useGetDictData'
import { notifications } from '@mantine/notifications'
import { showModal } from '@/utils/showModal'
import { CodeViewModal } from '@/components/CodeViewModal'
import { useCallback } from 'react'

export function useGenSql() {
    const { loading: generateLoading, execute } = useScriptAction(
        ALL_GROUPS.DICT_GEN.lookups.GEN_SQL,
    )

    function generateSql(nowDictGroup: LocalDictGroup) {
        execute({
            data: nowDictGroup,
        }).then((result) => {
            if (!result) {
                notifications.show({
                    color: 'orange',
                    message: '生成SQL为空',
                })
                return
            }
            showModal(() => {
                return {
                    size: 'max(50vw, 600px)',
                    title: '生成SQL',
                    children: <CodeViewModal code={result} language="sql" />,
                }
            })
        })
    }

    return {
        generateSql: useCallback(generateSql, []),
        generateLoading,
    }
}
