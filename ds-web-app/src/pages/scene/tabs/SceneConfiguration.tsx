import { $nowDebouncedConfiguration } from '@/store/scene'
import { $theme } from '@/store/ui'
import { useMounted } from '@mantine/hooks'
import { Editor } from '@monaco-editor/react'
import { useAtom, useAtomValue } from 'jotai'
import { useEffect, useRef } from 'react'

export function SceneConfigurationEditor() {
    const [configuration, setConfiguration] = useAtom($nowDebouncedConfiguration)
    const editorRef = useRef<any>(null)
    const theme = useAtomValue($theme)
    const mounted = useMounted()

    function handleEditorDidMount(editor: any) {
        editorRef.current = editor
    }

    useEffect(() => {
        if (editorRef.current) {
            if (editorRef.current.getValue() !== configuration) {
                editorRef.current.setValue(configuration)
            }
        }
    }, [configuration])

    // theme

    useEffect(() => {
        if (editorRef.current) {
            editorRef.current.updateOptions({
                theme: theme === 'dark' ? 'vs-dark' : 'light',
            })
        }
    }, [theme])

    if (!mounted) return <div role="status" className="size-full" />

    return (
        <Editor
            height="100%"
            width="100%"
            className="rounded-lg!"
            defaultLanguage="yaml"
            value={configuration}
            onChange={(value) => {
                setConfiguration(value || '')
            }}
            onMount={(editor) => {
                handleEditorDidMount(editor)
                editor.updateOptions({
                    fontSize: window.innerWidth < 768 ? 14 : 16,
                    minimap: { enabled: false },
                    theme: theme === 'dark' ? 'vs-dark' : 'light',
                    automaticLayout: true, // 防止容器尺寸变化导致渲染问题
                    roundedSelection: true, // 让选中的文本区块也带有圆角
                })
            }}
        />
    )
}
