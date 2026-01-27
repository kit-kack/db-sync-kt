import { useState } from 'react'
import { Button, Group, PasswordInput, Text, TextInput } from '@mantine/core'
import KingbaseIcon from '@assets/database/kingbase.svg?react'
import MysqlIcon from '@assets/database/mysql.svg?react'
import PostgresqlIcon from '@assets/database/postgresql.svg?react'
import OracleIcon from '@assets/database/oracle.svg?react'
import OceanbaseIcon from '@assets/database/oceanbase.svg?react'
import DbSyncIcon from 'public/db.svg?react'
import { $devDatabase, $testDatabase, type Database } from '@/store/scene'
import { type ModalOptionsOrProps, showModal } from '@/utils/showModal'
import { useAtom } from 'jotai'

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

export async function DatabaseCard({ source }: { source: 'test' | 'dev' }) {
    const [testDatabase, setTestDatabase] = useAtom($testDatabase)
    const [devDatabase, setDevDatabase] = useAtom($devDatabase)

    const database = source === 'test' ? testDatabase : devDatabase
    const { host, port, dialect, schema, catalog } = database

    const url = host && port ? `${host}:${port}` : '未知'
    const databaseName = schema && catalog ? `${catalog}.${schema}` : schema || catalog || '未知'

    const handleSave = (updatedDatabase: Database) => {
        if (source === 'test') {
            setTestDatabase({
                ...testDatabase,
                jdbcUrl: updatedDatabase.jdbcUrl,
                user: updatedDatabase.user,
                password: updatedDatabase.password,
            })
        } else {
            setDevDatabase({
                ...devDatabase,
                jdbcUrl: updatedDatabase.jdbcUrl,
                user: updatedDatabase.user,
                password: updatedDatabase.password,
            })
        }
    }

    return (
        <Button
            variant="subtle"
            size="lg"
            className={`group px-4! py-2! shadow-xs! cursor-pointer!`}
            onClick={() =>
                showModal((options) => ({
                    withCloseButton: false,
                    title: false,
                    children: <DatabaseForm {...database} {...options} onSubmit={handleSave} />,
                }))
            }
        >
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
        </Button>
    )
}

export function DatabaseForm({
    jdbcUrl,
    user,
    password,
    doClose,
    onSubmit,
}: Pick<Database, 'jdbcUrl' | 'user' | 'password'> &
    ModalOptionsOrProps & { doClose?: () => void; onSubmit?: (data: Database) => void }) {
    const [jdbcUrlValue, setJdbcUrlValue] = useState<string>(jdbcUrl || '')
    const [username, setUsername] = useState<string>(user || '')
    const [pwd, setPwd] = useState<string>(password || '')

    const handleSubmit = () => {
        // 创建一个包含 jdbcUrl、user、password 的对象
        const updatedDatabase: Database = {
            jdbcUrl: jdbcUrlValue,
            user: username,
            password: pwd,
            host: '',
            port: '',
            dialect: '',
            schema: '',
            catalog: '',
            driverClassName: '',
        }

        onSubmit?.(updatedDatabase)
        doClose?.()
    }

    return (
        <div className="space-y-4">
            <TextInput
                label="JDBC URL"
                placeholder="请输入 JDBC URL"
                value={jdbcUrlValue}
                onChange={(e) => setJdbcUrlValue(e.target.value)}
                styles={{
                    input: {
                        fontFamily: 'monospace',
                        fontSize: '0.9em',
                    },
                }}
            />
            <Text size="sm" c="dimmed">
                例如: jdbc:mysql://localhost:3306/mydb?user=username&amp;password=password
            </Text>
            <TextInput
                label="用户名"
                placeholder="请输入数据库用户名"
                value={username}
                onChange={(e) => setUsername(e.target.value)}
            />
            <PasswordInput
                label="密码"
                placeholder="请输入数据库密码"
                value={pwd}
                onChange={(e) => setPwd(e.target.value)}
            />
            <Group justify="flex-end" mt="md">
                <Button variant="outline" onClick={doClose}>
                    取消
                </Button>
                <Button onClick={handleSubmit}>保存</Button>
            </Group>
        </div>
    )
}