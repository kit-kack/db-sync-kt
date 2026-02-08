import { Badge, Box, Group, Tabs } from '@mantine/core'
import { useState } from 'react'
import { docList } from './rules'
import { Editor } from '@monaco-editor/react'
import { $theme } from '@/store/ui'
import { useAtomValue } from 'jotai'

export function RuleGallery() {
    const [tab, setTab] = useState(docList[0].name)
    const theme = useAtomValue($theme)
    return (
        <Tabs orientation="vertical" value={tab} onChange={(v) => setTab(v!)}>
            <Tabs.List>
                {docList.map((doc) => (
                    <Tabs.Tab key={doc.name} value={doc.name}>
                        {doc.name}
                    </Tabs.Tab>
                ))}
            </Tabs.List>

            {docList.map((doc) => (
                <Tabs.Panel key={doc.name} value={doc.name}>
                    <Box className="p-4">
                        <Group>
                            {doc.alias.map((alias) => (
                                <Badge key={alias} size="xs" variant="light">
                                    {alias}
                                </Badge>
                            ))}
                        </Group>
                        {doc.description}

                        <div>
                            <Editor
                                options={{ readOnly: true }}
                                theme={theme === 'dark' ? 'vs-dark' : 'light'}
                                value={doc.code}
                                language="yaml"
                                height={doc.code.split('\n').length * 30 + 'px'}
                                width="100%"
                            />
                        </div>
                    </Box>
                </Tabs.Panel>
            ))}
        </Tabs>
    )
}
