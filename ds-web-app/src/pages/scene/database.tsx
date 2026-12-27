import { useCallback, useEffect, useState } from 'react'
import {
    ActionIcon,
    Button,
    Collapse,
    Group,
    Loader,
    Menu,
    PasswordInput,
    Text,
    Textarea,
    TextInput,
    Tooltip,
} from '@mantine/core'
import { RiLink, RiScanLine } from '@remixicon/react'
import { notifications } from '@mantine/notifications'
import KingbaseIcon from '@assets/database/kingbase.svg?react'
import MysqlIcon from '@assets/database/mysql.svg?react'
import PostgresqlIcon from '@assets/database/postgresql.svg?react'
import OracleIcon from '@assets/database/oracle.svg?react'
import OceanbaseIcon from '@assets/database/oceanbase.svg?react'
import SqlserverIcon from '@assets/database/sqlserver.svg?react'
import { DataBaseIcon, DatabaseSummary } from '@/components/DatabaseSummary'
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
import { parseDataSourceConfig } from '@/utils/scene/parseDataSourceConfig'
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
    oceanbase: {
        icon: () => <OceanbaseIcon />,
        driverClassName: 'com.oceanbase.jdbc.Driver',
        supportSchema: false,
    },
    oceanbase_oracle: {
        icon: () => <OceanbaseIcon />,
        driverClassName: 'com.oceanbase.jdbc.Driver',
        supportSchema: false,
    },
    sqlserver: {
        icon: () => <SqlserverIcon />,
        driverClassName: 'com.microsoft.sqlserver.jdbc.SQLServerDriver',
        supportSchema: true,
    },
}

const OCEANBASE_MODES = [
    { type: 'oceanbase', label: 'MySQL 模式', icon: () => <MysqlIcon /> },
    { type: 'oceanbase_oracle', label: 'Oracle 模式', icon: () => <OracleIcon /> },
]

export function DatabaseCard({ source }: { source: 'test' | 'dev' }) {
    const [testDatabase, setTestDatabase] = useAtom($testDatabase)
    const [devDatabase, setDevDatabase] = useAtom($devDatabase)
    const isAdminMode = useAtomValue($isAdminMode)
    const sceneId = useAtomValue($sceneId)

    const database = source === 'test' ? testDatabase : devDatabase

    const handleSave = useCallback(
        (updatedDatabase: Database, doClose?: () => void) => {
            sceneApis
                .saveConf(sceneId, source, updatedDatabase)
                .then(() => {
                    const newUpdatedDatabase = { ...updatedDatabase, password: void 0 }
                    if (source === 'test') {
                        setTestDatabase(newUpdatedDatabase)
                    } else {
                        setDevDatabase(newUpdatedDatabase)
                    }
                    if (store.get($sceneMode) === SceneMode.CODE) {
                        loadSceneForMode(sceneId, SceneMode.CODE)
                    }
                })
                .finally(() => doClose?.())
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
                            onSubmit={(values) => handleSave(values, options.doClose)}
                        />
                    ),
                }))
            }}
        >
            <DatabaseSummary database={database} />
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
    const [parseOpen, setParseOpen] = useState(false)
    const [parseText, setParseText] = useState('')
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

    const selectDialect = useCallback(
        (type: string) => {
            const preset = PRESET_DIALECTS[type]
            if (!preset) {
                return
            }
            form.setValues({
                ...form.values,
                dialect: type,
                driverClassName: preset.driverClassName,
            })
        },
        [form],
    )

    const { run: runTestConnection, loading: testingConnection } = useRequest(
        async () => {
            const values = form.getValues()
            return await sceneApis.testConnection({
                jdbcUrl: values.jdbcUrl || '',
                driverClassName: values.driverClassName || '',
                username: values.username || '',
                password: values.password,
                schema: values.schema,
                dialect: values.dialect || '',
            })
        },
        {
            manual: true,
            onSuccess: (result) => {
                notifications.show({
                    title: result.success ? '连接成功' : '连接失败',
                    message: result.message,
                    color: result.success ? 'green' : 'red',
                })
            },
            onError: (err) => {
                notifications.show({
                    title: '连接失败',
                    message: err instanceof Error ? err.message : '请求异常',
                    color: 'red',
                })
            },
        },
    )

    const handleApplyParsedConfig = useCallback(() => {
        const parsed = parseDataSourceConfig(parseText, source)
        if (!parsed.jdbcUrl && !parsed.driverClassName && !parsed.username) {
            notifications.show({
                title: '解析失败',
                message: '未能从粘贴内容中识别到数据源配置，请检查格式',
                color: 'red',
            })
            return
        }
        form.setValues((prev) => ({
            ...prev,
            ...parsed,
        }))
        setParseOpen(false)
        notifications.show({
            title: '解析成功',
            message: '已自动填充到表单',
            color: 'green',
        })
    }, [parseText, source, form])

    if (error) {
        return <div>无权修改</div>
    }

    const handleSubmit = form.onSubmit((values) => {
        const newValues = {
            ...values,
            ...parseJdbcUrl(values),
            schema: supportSchema ? values.schema : void 0,
        }

        onSubmit?.(newValues)
    })

    return (
        <form onSubmit={handleSubmit} className="space-y-4">
            {!parseOpen && (
                <>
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
                                    {Object.entries(PRESET_DIALECTS).map(([type, { icon }]) => {
                                        if (type === 'oceanbase') {
                                            return (
                                                <Menu.Sub key={type}>
                                                    <Menu.Sub.Target>
                                                        <Menu.Sub.Item leftSection={icon()}>
                                                            OceanBase
                                                        </Menu.Sub.Item>
                                                    </Menu.Sub.Target>
                                                    <Menu.Sub.Dropdown>
                                                        {OCEANBASE_MODES.map((mode) => (
                                                            <Menu.Item
                                                                key={mode.type}
                                                                leftSection={mode.icon()}
                                                                closeMenuOnClick
                                                                onClick={() =>
                                                                    selectDialect(mode.type)
                                                                }
                                                            >
                                                                {mode.label}
                                                            </Menu.Item>
                                                        ))}
                                                    </Menu.Sub.Dropdown>
                                                </Menu.Sub>
                                            )
                                        }
                                        if (type === 'oceanbase_oracle') {
                                            return null
                                        }
                                        return (
                                            <Menu.Item
                                                key={type}
                                                leftSection={icon()}
                                                onClick={() => selectDialect(type)}
                                            >
                                                {type}
                                            </Menu.Item>
                                        )
                                    })}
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
                </>
            )}
            <Collapse in={parseOpen}>
                <Textarea
                    description="粘贴 Spring Datasource 配置"
                    placeholder={`url: jdbc:mysql://localhost:3306/db\ndriver-class-name: com.mysql.cj.jdbc.Driver\nusername: root\npassword: 123456`}
                    value={parseText}
                    onChange={(e) => setParseText(e.currentTarget.value)}
                    autosize
                    minRows={10}
                />
            </Collapse>
            {parseOpen ? (
                <Group justify="flex-end" mt="md">
                    <Button variant="light" onClick={() => setParseOpen(false)}>
                        返回
                    </Button>
                    <Button onClick={handleApplyParsedConfig}>解析</Button>
                </Group>
            ) : (
                <Group justify="space-between" mt="md">
                    <Group gap="xs">
                        <Tooltip label="解析配置">
                            <ActionIcon
                                variant="transparent"
                                size="sm"
                                onClick={() => setParseOpen(true)}
                            >
                                <RiScanLine color="var(--ai-color)" />
                            </ActionIcon>
                        </Tooltip>
                        <Tooltip label="测试连接">
                            <ActionIcon
                                variant="transparent"
                                size="sm"
                                onClick={runTestConnection}
                                loading={testingConnection}
                            >
                                <RiLink color="var(--ai-color)" />
                            </ActionIcon>
                        </Tooltip>
                    </Group>
                    <Group gap="xs">
                        <Button variant="outline" size="sm" onClick={doClose}>
                            取消
                        </Button>
                        <Button type="submit" size="sm">
                            保存
                        </Button>
                    </Group>
                </Group>
            )}
        </form>
    )
}
