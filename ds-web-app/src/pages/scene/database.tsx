import { useCallback, useEffect } from 'react'
import {
    ActionIcon,
    Button,
    Group,
    Loader,
    Menu,
    PasswordInput,
    Text,
    TextInput,
} from '@mantine/core'
import KingbaseIcon from '@assets/database/kingbase.svg?react'
import MysqlIcon from '@assets/database/mysql.svg?react'
import PostgresqlIcon from '@assets/database/postgresql.svg?react'
import OracleIcon from '@assets/database/oracle.svg?react'
import DbSyncIcon from '@assets/database/db.svg?react'
import {
    $devDatabase,
    $sceneId,
    $sceneMode,
    $testDatabase,
    type Database,
    SceneMode,
} from '@/store/scene'
import { type ModalOptionsOrProps, showModal } from '@/utils/showModal'
import { useAtom, useAtomValue } from 'jotai'
import { useForm } from '@mantine/form'
import { isEmpty } from 'lodash-es'
import { useRequest } from 'ahooks'
import { sceneApis } from '@/api/scene'
import { $isAdminMode } from '@/store/user'
import { parseJdbcUrl } from '@/utils/scene/parseJdbcUrl'
import { store } from '@/store'
import { loadSceneForMode } from '@/utils/scene/scene-operate'

const PRESET_DIALECTS: Record<
    string,
    { icon: () => React.ReactNode; driverClassName: string; supportSchema: boolean }
> = {
    postgresql: {
        icon: () => <PostgresqlIcon />,
        driverClassName: 'org.postgresql.Driver',
        supportSchema: true,
    },
    oracle: {
        icon: () => <OracleIcon />,
        driverClassName: 'oracle.jdbc.OracleDriver',
        supportSchema: false,
    },
    mysql: {
        icon: () => <MysqlIcon />,
        driverClassName: 'com.mysql.cj.jdbc.Driver',
        supportSchema: false,
    },
    kingbase: {
        icon: () => <KingbaseIcon />,
        driverClassName: 'com.kingbase8.Driver',
        supportSchema: true,
    },
    // oceanbase: {
    //     icon: () => <OceanbaseIcon />,
    //     driverClassName: 'com.alipay.oceanbase.jdbc.Driver',
    //     supportSchema: true,
    // },
}

function DataBaseIcon({ type }: { type: string | undefined }) {
    if (!type) {
        return <DbSyncIcon />
    }
    const preset = PRESET_DIALECTS[type.toLowerCase()]
    if (preset) {
        return preset.icon()
    }
    return <DbSyncIcon />
}

export function DatabaseCard({ source }: { source: 'test' | 'dev' }) {
    const [testDatabase, setTestDatabase] = useAtom($testDatabase)
    const [devDatabase, setDevDatabase] = useAtom($devDatabase)
    const isAdminMode = useAtomValue($isAdminMode)
    const sceneId = useAtomValue($sceneId)

    const database = source === 'test' ? testDatabase : devDatabase
    const { host, port, dialect, schema, catalog } = database

    const url = host && port ? `${host}:${port}` : '未知'
    const databaseName = schema && catalog ? `${catalog}.${schema}` : schema || catalog || '未知'

    const handleSave = useCallback(
        (updatedDatabase: Database) => {
            sceneApis.saveConf(sceneId, source, updatedDatabase).then(() => {
                if (source === 'test') {
                    setTestDatabase({ ...updatedDatabase })
                } else {
                    setDevDatabase({ ...updatedDatabase })
                }
                if (store.get($sceneMode) === SceneMode.CODE) {
                    loadSceneForMode(sceneId, SceneMode.CODE)
                }
            })
        },
        [source, testDatabase, devDatabase],
    )

    return (
        <Button
            variant="transparent"
            size="lg"
            className={`group px-4! py-2!  cursor-pointer!`}
            onClick={() => {
                if (!isAdminMode) {
                    return
                }
                showModal((options) => ({
                    withCloseButton: false,
                    title: source === 'dev' ? '开发库连接' : '测试库连接',
                    children: (
                        <DatabaseForm
                            database={database}
                            source={source}
                            {...options}
                            onSubmit={handleSave}
                        />
                    ),
                }))
            }}
        >
            <Group>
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
        </Button>
    )
}

export function DatabaseForm({
    database,
    onSubmit,
    doClose,
    source,
}: ModalOptionsOrProps & {
    doClose?: () => void
    onSubmit?: (data: Database) => void
    database: Database
    source: 'test' | 'dev'
}) {
    const sceneId = useAtomValue($sceneId)
    const { data, error, loading } = useRequest(
        // @ts-ignore
        async () => await sceneApis.getScenePwd(sceneId, source.toUpperCase()),
    )

    const form = useForm({
        mode: 'uncontrolled',
        initialValues: database,
        validate: {
            driverClassName: isEmpty,
            jdbcUrl: isEmpty,
            username: isEmpty,
            password: isEmpty,
            schema: (v) => {
                if (form.values.dialect && PRESET_DIALECTS[form.values.dialect].supportSchema) {
                    return isEmpty(v)
                }
                return false
            },
        },
    })
    const supportSchema = form.values.dialect && PRESET_DIALECTS[form.values.dialect].supportSchema

    useEffect(() => {
        form.setFieldValue('password', `${data || ''}`)
    }, [data])

    if (error) {
        return <div>无权修改</div>
    }

    const handleSubmit = form.onSubmit((values) => {
        const { password } = values
        const newValues = {
            ...values,
            ...parseJdbcUrl(values),
            password: void 0,
            schema: supportSchema ? values.schema : void 0,
        }

        onSubmit?.(newValues)
        // @ts-ignore
        sceneApis.changeScenePwd({ sceneId, env: source.toUpperCase(), pwd: password }).then(() => {
            doClose?.()
        })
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
            {supportSchema && (
                <TextInput
                    label="schema"
                    placeholder="请输入schema"
                    name="schema"
                    required
                    key={form.key('schema')}
                    {...form.getInputProps('schema')}
                />
            )}
            <TextInput
                label="用户名"
                placeholder="请输入用户名"
                name="username"
                required
                key={form.key('username')}
                {...form.getInputProps('username')}
            />
            <PasswordInput
                label="密码"
                name="password"
                placeholder="请输入密码"
                description="存储于服务器，非管理员无法查看"
                disabled={loading}
                leftSection={loading && <Loader color="blue" size={16} />}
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
