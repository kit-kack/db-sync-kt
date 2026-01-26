import { useState } from 'react'
import { RiDatabaseLine } from '@remixicon/react'
import { Group, Text, UnstyledButton } from '@mantine/core'

interface DatabaseCardProps {
    host: string
    type: string
    schema: string
}

export function DatabaseCard({ host, type, schema }: DatabaseCardProps) {
    const [isHovered, setIsHovered] = useState(false)

    return (
        <UnstyledButton className="group p-2! rounded-xs  hover:bg-(--mantine-color-gray-0)!  dark:hover:bg-(--mantine-color-dark-8)! cursor-pointer">
            <Group>
                <RiDatabaseLine size={32} />
                <div style={{ flex: 1 }}>
                    <Group gap={2}>
                        <Text size="sm" fw={500} inline>
                            {host}
                        </Text>
                    </Group>
                    <Text c="dimmed" size="xs">
                        {schema}
                    </Text>
                </div>
            </Group>
        </UnstyledButton>
    )
}