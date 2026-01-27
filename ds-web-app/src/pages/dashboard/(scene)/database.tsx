import { useCallback } from 'react'
import { ActionIcon, Button, Group, Menu, PasswordInput, Text, TextInput } from '@mantine/core'
import KingbaseIcon from '@assets/database/kingbase.svg?react'
import MysqlIcon from '@assets/database/mysql.svg?react'
import PostgresqlIcon from '@assets/database/postgresql.svg?react'
import OracleIcon from '@assets/database/oracle.svg?react'
import OceanbaseIcon from '@assets/database/oceanbase.svg?react'
import DbSyncIcon from 'public/db.svg?react'
import { $devDatabase, $testDatabase, type Database } from '@/store/scene'
import { type ModalOptionsOrProps, showModal } from '@/utils/showModal'
import { useAtom } from 'jotai'
import { parseJdbcUrl } from '@/utils/parseJdbcUrl'
import { useForm } from '@mantine/form'
import { isEmpty } from 'lodash-es'

const PRESET_DIALECTS: Record<string, { icon: () => React.ReactNode; driverClassName: string }> = {
    postgresql: {
        icon: () => <PostgresqlIcon />,
        driverClassName: 'org.postgresql.Driver',
    },
    oracle: {
        icon: () => <OracleIcon />,
        driverClassName: 'oracle.jdbc.OracleDriver',
    },
    mysql: {
        icon: () => <MysqlIcon />,
        driverClassName: 'com.mysql.cj.jdbc.Driver',
    },
    kingbase: {
        icon: () => <KingbaseIcon />,
        driverClassName: 'com.kingbase8.Driver',
    },
    oceanbase: {
        icon: () => <OceanbaseIcon />,
        driverClassName: 'com.alipay.oceanbase.jdbc.Driver',
    },
}

function DataBaseIcon({ type }: { type: string }) {
    if (!type) {
        return <DbSyncIcon />
    }
    const preset = PRESET_DIALECTS[type.toLowerCase()]
    if (preset) {
        return preset.icon()
    }
    return <DbSyncIcon />
}

interface DatabaseCardProps {
    host: string
    type: string
    schema: string
}

export function DatabaseCard({ source }: { source: 'test' | 'dev' }) {
    const [testDatabase, setTestDatabase] = useAtom($testDatabase)
    const [devDatabase, setDevDatabase] = useAtom($devDatabase)

    const database = source === 'test' ? testDatabase : devDatabase
    const { host, port, dialect, schema, catalog } = database

    const url = host && port ? `${host}:${port}` : '未知'
    const databaseName = schema && catalog ? `${catalog}.${schema}` : schema || catalog || '未知'

    const handleSave = useCallback(
        (updatedDatabase: Database) => {
            if (source === 'test') {
                setTestDatabase({ ...updatedDatabase })
            } else {
                setDevDatabase({ ...updatedDatabase })
            }
        },
        [source, testDatabase, devDatabase],
    )

    return (
        <Button
            variant="subtle"
            size="lg"
            className={`group px-4! py-2! shadow-xs! cursor-pointer!`}
            onClick={() =>
                showModal((options) => ({
                    withCloseButton: false,
                    title: source === 'dev' ? '开发库连接' : '测试库连接',
                    children: (
                        <DatabaseForm database={database} {...options} onSubmit={handleSave} />
                    ),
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
    database,
    onSubmit,
    doClose,
}: ModalOptionsOrProps & {
    doClose?: () => void
    onSubmit?: (data: Database) => void
    database: Database
}) {
    const form = useForm({
        mode: 'uncontrolled',
        initialValues: database,
        validate: {
            driverClassName: isEmpty,
            jdbcUrl: isEmpty,
            user: isEmpty,
            password: isEmpty,
        },
    })

    const handleSubmit = form.onSubmit((values) => {
        const { jdbcUrl } = values
        const parse = parseJdbcUrl(jdbcUrl || '')
        const result: Database = {
            ...values,
            host: parse.host || '',
            port: parse.port || '',
            catalog: parse.catalog || '',
        }
        if (result.dialect === 'oracle') {
            result.catalog = values.user
        }
        // 创建一个包含 jdbcUrl、user、password 的对象
        onSubmit?.({ ...values, ...result })
        doClose?.()
    })

    return (
        <form onSubmit={handleSubmit} className="space-y-4">
            <TextInput
                placeholder="请输入驱动类"
                label="驱动类"
                required
                key={form.key('driverClassName')}
                {...form.getInputProps('driverClassName')}
                leftSection={
                    <Menu shadow="md" width={200}>
                        <Menu.Target>
                            <ActionIcon variant="subtle">
                                <DataBaseIcon type={form.values.dialect} />
                            </ActionIcon>
                        </Menu.Target>

                        <Menu.Dropdown>
                            <Menu.Label>Dialect</Menu.Label>
                            {Object.entries(PRESET_DIALECTS).map(([type, { icon }]) => (
                                <Menu.Item
                                    key={type}
                                    leftSection={icon()}
                                    onClick={() => {
                                        form.setValues({
                                            ...form.values,
                                            dialect: type,
                                            driverClassName: PRESET_DIALECTS[type].driverClassName,
                                        })
                                    }}
                                >
                                    {type}
                                </Menu.Item>
                            ))}
                        </Menu.Dropdown>
                    </Menu>
                }
            />
            <TextInput
                label="JDBC URL"
                placeholder="请输入JDBC URL"
                name="jdbcUrl"
                required
                key={form.key('jdbcUrl')}
                {...form.getInputProps('jdbcUrl')}
            />
            <TextInput
                label="schema（可选）"
                placeholder="请输入schema"
                name="schema"
                key={form.key('schema')}
                {...form.getInputProps('schema')}
            />
            <TextInput
                label="用户名"
                placeholder="请输入用户名"
                name="user"
                required
                key={form.key('user')}
                {...form.getInputProps('user')}
            />
            <PasswordInput
                label="密码"
                name="password"
                placeholder="请输入密码"
                description="存储于服务器，非管理员无法查看"
                inputWrapperOrder={['label', 'error', 'input', 'description']}
                required
                key={form.key('password')}
                {...form.getInputProps('password')}
            />
            <Group justify="flex-end" mt="md">
                <Button variant="outline" onClick={doClose}>
                    取消
                </Button>
                <Button type="submit">保存</Button>
            </Group>
        </form>
    )
}
