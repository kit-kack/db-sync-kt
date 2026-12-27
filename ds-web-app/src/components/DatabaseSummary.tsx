import type { ReactNode } from 'react'
import { Group, Text } from '@mantine/core'
import KingbaseIcon from '@assets/database/kingbase.svg?react'
import MysqlIcon from '@assets/database/mysql.svg?react'
import PostgresqlIcon from '@assets/database/postgresql.svg?react'
import OracleIcon from '@assets/database/oracle.svg?react'
import OceanbaseIcon from '@assets/database/oceanbase.svg?react'
import SqlserverIcon from '@assets/database/sqlserver.svg?react'
import DbSyncIcon from '@assets/database/db.svg?react'
import type { Database } from '@/store/scene'

const DIALECT_ICONS: Record<string, () => ReactNode> = {
    postgresql: () => <PostgresqlIcon />,
    oracle: () => <OracleIcon />,
    mysql: () => <MysqlIcon />,
    kingbase: () => <KingbaseIcon />,
    oceanbase: () => <OceanbaseIcon />,
    oceanbase_oracle: () => <OceanbaseIcon />,
    sqlserver: () => <SqlserverIcon />,
}

export function DataBaseIcon({ type }: { type: string | undefined }) {
    if (!type) {
        return <DbSyncIcon />
    }
    const icon = DIALECT_ICONS[type.toLowerCase()]
    return icon ? icon() : <DbSyncIcon />
}

export function hasDatabaseInfo(database: Database | undefined | null): boolean {
    if (!database) return false
    return Boolean(
        database.host ||
            database.port ||
            database.schema ||
            database.catalog ||
            database.dialect ||
            database.jdbcUrl ||
            database.username,
    )
}

/**
 * 与场景页顶部 DatabaseCard 相同的数据库展示：驱动图标 + 数据库名 / host:port 两行。
 */
export function getDatabaseDisplay(database: Database) {
    const { host, port, schema, catalog } = database
    const url = host && port ? `${host}:${port}` : '未知'
    const databaseName = schema && catalog ? `${catalog}.${schema}` : schema || catalog || '未知'
    return { databaseName, url }
}

export function DatabaseSummary({ database }: { database: Database }) {
    const { dialect } = database
    const { databaseName, url } = getDatabaseDisplay(database)
    return (
        <Group gap="sm" wrap="nowrap">
            <DataBaseIcon type={dialect} />
            <div className="text-start">
                <Text size="sm" fw={500} inline>
                    {databaseName}
                </Text>
                <Text c="dimmed" size="xs" mt={4}>
                    {url}
                </Text>
            </div>
        </Group>
    )
}
