import { sceneApis } from '@/api/scene'
import type { SceneFormInfo } from '@/api/scene'
import type { SceneInstance } from '@/store/scene'
import type { ModalOptionsOrProps } from '@/utils/showModal'
import { showModal } from '@/utils/showModal'
import {
    Badge,
    Box,
    Button,
    Card,
    Combobox,
    Divider,
    useCombobox,
    Group,
    Input,
    Loader,
    Menu,
    SimpleGrid,
    Stack,
    Text,
    TextInput,
    ThemeIcon,
} from '@mantine/core'
import { notifications } from '@mantine/notifications'
import { RiAddLine, RiBook2Line, RiPuzzleLine, RiRefreshLine } from '@remixicon/react'
import { useRequest } from 'ahooks'
import { useState } from 'react'
import { useImmer } from 'use-immer'
import { ALL_GROUPS } from '../modules/all-groups'
import type { ModuleRootTemplate } from '../modules/type'

/** 场景名称最大长度 */
const SCENE_NAME_MAX_LENGTH = 30

export interface SceneConfigData {
    initData: SceneFormInfo
    scene: SceneInstance
}

/** 复制场景时的默认名称 */
function getCopySceneName(name?: string) {
    const base = name?.trim() || '场景'
    return `${base}（副本）`
}

/**
 * 读取复制来源场景，构造新建场景的初始数据
 *
 * 名称、分组与模块沿用来源场景；访问策略按新建场景默认草稿，保存时由后端复制配置与数据库密码。
 */
async function fetchCopySourceScene(copyFromSceneId: string): Promise<SceneInstance> {
    const source = await sceneApis.details(copyFromSceneId)
    return {
        ...source,
        id: '',
        name: getCopySceneName(source.name),
        policy: 'draft',
        moduleList: source.moduleList || [],
    }
}

/**
 * 读取场景配置弹窗所需数据：模块模板 + 场景详情
 *
 * sceneId 为 new 时为空场景；带 copyFromSceneId 时用来源场景填充新建场景。
 */
export async function fetchSceneConfigData(
    sceneId: string,
    copyFromSceneId?: string,
): Promise<SceneConfigData> {
    const [initData, scene] = await Promise.all([
        sceneApis.getInitData(),
        sceneId === 'new'
            ? copyFromSceneId
                ? fetchCopySourceScene(copyFromSceneId)
                : Promise.resolve({ policy: 'draft' } as SceneInstance)
            : sceneApis.details(sceneId),
    ])

    scene.moduleList = scene.moduleList || []

    for (const template of initData.templateList) {
        const currentModule = scene.moduleList.find((item) => item.domain === template.domain)
        if (currentModule) {
            template.enabled = true
            template.profile = currentModule.profile
        } else {
            template.enabled = false
        }

        if (template.domain === ALL_GROUPS.GENERAL_SYNC.group) {
            template.enabled = true
            template.disabled = sceneId !== 'new'
        }
    }

    return {
        initData,
        scene,
    }
}

export interface SceneConfigModalOptions {
    sceneId: string
    /** 复制来源场景 id：新建场景时携带，保存后由后端复制来源场景的配置、数据库密码与模块配置 */
    copyFromSceneId?: string
    /** 保存成功后回调，参数为后端返回的最新场景 */
    onSaved?: (scene: SceneInstance) => void
}

/** 打开场景新增/编辑/复制弹窗 */
export function showSceneConfigModal(options: Readonly<SceneConfigModalOptions>) {
    const { sceneId, copyFromSceneId, onSaved } = options
    const isCopy = Boolean(copyFromSceneId) && sceneId === 'new'
    return showModal(({ doClose }) => ({
        title: isCopy ? '复制场景' : sceneId === 'new' ? '新建场景' : '编辑场景',
        size: 800,
        padding: 'lg',
        children: (
            <SceneConfigModal
                sceneId={sceneId}
                copyFromSceneId={copyFromSceneId}
                onSaved={onSaved}
                doClose={doClose}
            />
        ),
    }))
}

function SceneConfigModal(props: Readonly<SceneConfigModalOptions & ModalOptionsOrProps>) {
    const { sceneId, copyFromSceneId, onSaved, doClose } = props
    const { data, loading } = useRequest(() => fetchSceneConfigData(sceneId, copyFromSceneId))

    if (loading || !data) {
        return (
            <Group justify="center" py="xl">
                <Loader size="sm" />
            </Group>
        )
    }

    return (
        <SceneConfigForm
            sceneId={sceneId}
            copyFromSceneId={copyFromSceneId}
            data={data}
            onSaved={onSaved}
            doClose={doClose}
        />
    )
}

/** 带左侧竖线的小节标题 */
function SectionTitle({ children }: Readonly<{ children: React.ReactNode }>) {
    return (
        <Group gap={8} align="center">
            <Box w={3} h={14} bg="var(--mantine-color-text)" style={{ borderRadius: 2 }} />
            <Text component="span" fw={500}>{children}</Text>
        </Group>
    )
}

function SceneConfigForm(
    props: Readonly<SceneConfigModalOptions & ModalOptionsOrProps & { data: SceneConfigData }>,
) {
    const { sceneId, copyFromSceneId, data, onSaved, doClose } = props
    const isNew = sceneId === 'new'
    const isCopy = Boolean(copyFromSceneId) && isNew
    const [editingScene, setEditingScene] = useState<SceneInstance>(data.scene)
    const [templates, updateTemplates] = useImmer<ModuleRootTemplate[]>(data.initData.templateList)
    const [nameError, setNameError] = useState<string | null>(null)

    // 从 initData 中提取分组选项
    const groupOptions = data.initData?.groupList || []

    // 处理模块选择
    const handleTemplateSelect = (
        templateDomain: string,
        event: React.MouseEvent<HTMLDivElement>,
    ) => {
        if (
            (event.target as HTMLElement).closest(
                '.template-profile-action,.template-profile-dropdown',
            )
        )
            return
        if (templateDomain === ALL_GROUPS.GENERAL_SYNC.group) return
        updateTemplates((draft) => {
            const template = draft.find(
                (item: ModuleRootTemplate) => item.domain === templateDomain,
            )
            if (template) {
                template.enabled = !template.enabled
            }
        })
    }

    // 处理模块切换profile
    const handleTemplateProfileSwitch = (templateDomain: string, profile: string) => {
        updateTemplates((draft) => {
            const template = draft.find(
                (item: ModuleRootTemplate) => item.domain === templateDomain,
            )
            if (template) {
                template.profile = profile
            }
        })
    }

    const { loading: saving, run: handleSubmit } = useRequest(
        async () => {
            if (!editingScene.name?.trim()) {
                setNameError('请输入场景名称')
                return
            }
            const moduleList = templates.filter((mt) => mt.enabled)
            // @ts-ignore
            const sceneInstance = {
                ...editingScene,
                // 复制场景按新建处理，不能带来源场景的 id
                ...(isCopy ? { id: null, copyFromSceneId } : {}),
                configuration: null,
                moduleList,
            } as SceneInstance

            const savedScene = await sceneApis.saveScene(sceneInstance)
            if (isCopy) {
                notifications.show({
                    title: '复制成功',
                    message: `场景「${savedScene.name}」已创建，配置、数据库密码与模块已复制`,
                })
            } else {
                notifications.show({ title: '保存成功', message: '场景已保存' })
            }
            onSaved?.(savedScene)
            doClose()
        },
        { manual: true },
    )

    const nameLength = editingScene.name?.length ?? 0

    return (
        <form
            onSubmit={(event) => {
                event.preventDefault()
                handleSubmit()
            }}
        >
            <Stack gap="lg">
                {/* 场景基本信息 */}
                <Stack gap="sm">
                    <SectionTitle>场景配置</SectionTitle>
                    {isCopy && (
                        <Text size="xs" c="dimmed">
                            保存后将复制来源场景的同步配置、数据库密码与模块配置，仅场景名称与分组按此处填写生成；新场景访问权限默认为草稿
                        </Text>
                    )}
                    <SimpleGrid cols={{ base: 1, sm: 2 }} spacing="md" verticalSpacing="md">
                        <GroupSelect
                            label="所属分组"
                            placeholder="选择分组"
                            data={groupOptions}
                            value={editingScene.groupName ?? ''}
                            onChange={(value) =>
                                setEditingScene({ ...editingScene, groupName: value || undefined })
                            }
                        />
                        <Input.Wrapper
                            label="场景名称"
                            withAsterisk
                        >
                            <TextInput
                                placeholder="例如:生产 → 测试同步"
                                maxLength={SCENE_NAME_MAX_LENGTH}
                                value={editingScene.name ?? ''}
                                error={Boolean(nameError)}
                                onChange={(event) => {
                                    setNameError(null)
                                    setEditingScene({
                                        ...editingScene,
                                        name: event.currentTarget.value,
                                    })
                                }}
                            />
                            {/* 校验提示 + 字数统计（固定高度，避免出现错误时布局跳动） */}
                            <Group justify="space-between" gap={0} h={20} mt={4}>
                                <Text size="xs" c="red">
                                    {nameError || ''}
                                </Text>
                                <Text size="xs" c="dimmed" className="select-none">
                                    {nameLength} / {SCENE_NAME_MAX_LENGTH}
                                </Text>
                            </Group>
                        </Input.Wrapper>
                    </SimpleGrid>
                </Stack>

                {/* 模块选择 */}
                <Stack gap="sm">
                    <SectionTitle>选择模块</SectionTitle>
                    <SimpleGrid cols={{ base: 1, sm: 2 }} spacing="md" verticalSpacing="md">
                        {templates.map((template) => (
                            <ModuleCard
                                key={template.domain}
                                template={template}
                                isSelected={template.enabled || false}
                                readOnly={isCopy}
                                onClick={(event: React.MouseEvent<HTMLDivElement>) =>
                                    handleTemplateSelect(template.domain, event)
                                }
                                onSwitchProfile={(profile) =>
                                    handleTemplateProfileSwitch(template.domain, profile)
                                }
                            />
                        ))}
                    </SimpleGrid>
                </Stack>

                <Divider />

                <Group justify="flex-end" gap="sm">
                    <Button variant="default" onClick={doClose}>
                        取消
                    </Button>
                    <Button type="submit" loading={saving}>
                        {isNew && !isCopy ? '创建' : '保存'}
                    </Button>
                </Group>
            </Stack>
        </form>
    )
}

/** 按模块域取图标 */
function moduleIcon(domain: string) {
    if (domain === ALL_GROUPS.GENERAL_SYNC.group) return <RiRefreshLine size={18} />
    if (domain === ALL_GROUPS.DICT_GEN.group) return <RiBook2Line size={18} />
    return <RiPuzzleLine size={18} />
}

/** 分组选择：可搜索，输入不存在的分组时可直接创建 */
function GroupSelect({
    label,
    placeholder,
    data,
    value,
    onChange,
}: Readonly<{
    label: string
    placeholder: string
    data: string[]
    value: string
    onChange: (value: string) => void
}>) {
    const combobox = useCombobox({
        onDropdownClose: () => combobox.resetSelectedOption(),
    })
    const [search, setSearch] = useState(value)

    const exactOptionMatch = data.some((item) => item.toLowerCase() === search.toLowerCase())
    const keyword = search.trim().toLowerCase()
    const filteredOptions = exactOptionMatch
        ? data
        : data.filter((item) => item.toLowerCase().includes(keyword))
    const canCreate = keyword.length > 0 && !exactOptionMatch

    const select = (next: string) => {
        setSearch(next)
        onChange(next)
    }

    return (
        <Combobox
            store={combobox}
            withinPortal={false}
            onOptionSubmit={(option) => {
                select(option === '$create' ? search.trim() : option)
                combobox.closeDropdown()
            }}
        >
            <Combobox.Target>
                <TextInput
                    label={label}
                    placeholder={placeholder}
                    value={search}
                    onChange={(event) => {
                        setSearch(event.currentTarget.value)
                        onChange(event.currentTarget.value.trim())
                        combobox.openDropdown()
                        combobox.updateSelectedOptionIndex()
                    }}
                    onFocus={() => combobox.openDropdown()}
                    onBlur={() => combobox.closeDropdown()}
                    rightSection={<Combobox.Chevron />}
                    rightSectionPointerEvents="none"
                />
            </Combobox.Target>
            <Combobox.Dropdown style={{ zIndex: 300 }}>
                <Combobox.Options>
                    {filteredOptions.map((item) => (
                        <Combobox.Option value={item} key={item}>
                            {item}
                        </Combobox.Option>
                    ))}
                    {canCreate && (
                        <Combobox.Option value="$create">
                            <Group gap={6}>
                                <RiAddLine size={14} />
                                <Text>
                                    创建分组「
                                    <Text component="span" fw={500} inline>
                                        {search.trim()}
                                    </Text>
                                    」
                                </Text>
                            </Group>
                        </Combobox.Option>
                    )}
                    {!canCreate && filteredOptions.length === 0 && (
                        <Combobox.Empty>无匹配分组</Combobox.Empty>
                    )}
                </Combobox.Options>
            </Combobox.Dropdown>
        </Combobox>
    )
}

// 模块卡片组件
function ModuleCard({
    template,
    isSelected,
    readOnly,
    onClick,
    onSwitchProfile,
}: Readonly<{
    template: ModuleRootTemplate
    isSelected: boolean
    /** 只读：复制场景时模块配置随源场景复制，不允许在此调整 */
    readOnly?: boolean
    onClick: (e: React.MouseEvent<HTMLDivElement>) => void
    onSwitchProfile: (profile: string) => void
}>) {
    const hasProfileMenu = Boolean(template.enabled && template.logicProfileList?.length)
    const interactive = !template.disabled && !readOnly

    const stateClass = isSelected
        ? 'border-(--mantine-color-text)! bg-(--mantine-color-gray-1) dark:bg-(--mantine-color-dark-6)'
        : 'bg-transparent'
    const hoverClass = interactive ? 'hover:border-(--mantine-color-gray-6)! hover:bg-(--mantine-color-gray-0)' : ''

    return (
        <Card
            padding="md"
            radius="lg"
            withBorder
            className={
                'cursor-pointer transition-all duration-200 border-(--mantine-color-gray-7) ' +
                stateClass +
                ' ' +
                hoverClass
            }
            onClick={interactive ? onClick : void 0}
            data-selected={isSelected || undefined}
        >
            <Group justify="space-between" align="center" wrap="nowrap">
                <Group gap="sm" align="center" wrap="nowrap" className="flex-1 min-w-0">
                    <ThemeIcon variant="light" size="lg" radius="md" color="gray" className="shrink-0">
                        {moduleIcon(template.domain)}
                    </ThemeIcon>
                    <Group gap={6} align="center" wrap="nowrap" className="min-w-0">
                        <Text fw={600} size="sm" lineClamp={1}>
                            {template.name}
                        </Text>
                        {template.enabled && (
                            <Menu disabled={!hasProfileMenu || Boolean(readOnly)} position="bottom-start">
                                <Menu.Target>
                                    <Badge
                                        size="xs"
                                        variant="light"
                                        color="green"
                                        className="template-profile-action shrink-0"
                                        style={{
                                            cursor:
                                                hasProfileMenu && !readOnly
                                                    ? 'pointer'
                                                    : 'default',
                                        }}
                                    >
                                        {template.profile || '默认'}
                                    </Badge>
                                </Menu.Target>
                                {hasProfileMenu && (
                                    <Menu.Dropdown className="template-profile-dropdown">
                                        <Menu.Label>切换预设</Menu.Label>
                                        {template.logicProfileList!.map((profile) => (
                                            <Menu.Item key={profile} onClick={() => onSwitchProfile(profile)}>
                                                {profile}
                                            </Menu.Item>
                                        ))}
                                    </Menu.Dropdown>
                                )}
                            </Menu>
                        )}
                    </Group>
                </Group>
                {/* 选中态指示：空心 / 实心圆点 */}
                <Box
                    className={
                        'size-5 rounded-full border-2 flex items-center justify-center transition-colors shrink-0 ' +
                        (isSelected
                            ? 'border-(--mantine-color-text)'
                            : 'border-(--mantine-color-gray-6)')
                    }
                >
                    {isSelected && (
                        <Box className="size-2.5 rounded-full bg-(--mantine-color-text)" />
                    )}
                </Box>
            </Group>

            <Text size="xs" c="dimmed" lineClamp={2} mt="sm">
                {template.desc || '暂无描述'}
            </Text>
        </Card>
    )
}
