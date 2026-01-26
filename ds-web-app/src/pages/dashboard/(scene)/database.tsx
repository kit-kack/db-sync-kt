import { useState } from 'react'
import { Group, Text, UnstyledButton } from '@mantine/core'
import KingbaseIcon from '@assets/database/kingbase.svg?react'
import MysqlIcon from '@assets/database/mysql.svg?react'
import PostgresqlIcon from '@assets/database/postgresql.svg?react'
import OracleIcon from '@assets/database/oracle.svg?react'
import OceanbaseIcon from '@assets/database/oceanbase.svg?react'
import DbSyncIcon from 'public/db.svg?react'
import type { Database } from '@/store/scene'

function DataBaseIcon({ type }: { type: string }) {
    if (!type) {
        return <DbSyncIcon />
    }
    switch (type.toLowerCase()) {
        case 'kingbase':
            return <KingbaseIcon />
        case 'mysql':
            return <MysqlIcon />
        case 'postgresql':
        case 'postgres':
        case 'postgre':
            return <PostgresqlIcon />
        case 'oracle':
            return <OracleIcon />
        case 'oceanbase':
            return <OceanbaseIcon />
        default:
            return <DbSyncIcon />
    }
}

interface DatabaseCardProps {
    host: string
    type: string
    schema: string
}

export async function DatabaseCard({ host, port, dialect, schema, catalog }: Database) {
    const [isHovered, setIsHovered] = useState(false)

    const url = host && port ? `${host}:${port}` : '未知'
    const databaseName = schema && catalog ? `${catalog}.${schema}` : schema || catalog || '未知'

    return (
        <UnstyledButton className="group px-4! py-2! rounded-xs shadow-sm  hover:bg-(--mantine-color-gray-0)!  dark:hover:bg-(--mantine-color-dark-8)! cursor-pointer">
            <Group>
                <DataBaseIcon type={dialect} />
                <div style={{ flex: 1 }}>
                    <Group gap={2}>
                        <Text size="sm" fw={500} inline>
                            {databaseName}
                        </Text>
                    </Group>
                    <Text c="dimmed" size="xs">
                        {url}
                    </Text>
                </div>
            </Group>
        </UnstyledButton>
    )
}
