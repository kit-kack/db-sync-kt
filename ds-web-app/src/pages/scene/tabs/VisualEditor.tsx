import type { DynamicTableItem, Generate } from "@/utils/scene/configuration-def";
import {
    ActionIcon,
    Button,
    Card,
    Center,
    Checkbox,
    Group,
    ScrollArea,
    SegmentedControl,
    Select,
    Stack,
    Text,
    TextInput,
    ThemeIcon,
} from "@mantine/core";
import {
    RiEyeLine,
    RiEyeOffLine,
    RiSendToBack,
    RiSwap2Fill,
} from "@remixicon/react";
import { useAtom, useAtomValue } from "jotai";
import { useEffect, useMemo, useState } from "react";
import { $nowRuntimeConf } from "@/store/scene";
import { $theme } from "@/store/ui";
import { showModal } from "@/utils/showModal";
import { useFetchTableList } from "../hooks/useFetchTableList";
import { TableConfModal } from "./TableConfModal";
import { useGroupSelection } from "../hooks/useGroupSelection";
import { GroupedTableList } from "../components/GroupedTableList";

const PRESET_SYNC_WAY_LIST = [
    {
        value: "diff",
        label: (
            <Center className="gap-1">
                <ThemeIcon size="xs" variant="transparent" color="green">
                    <RiSwap2Fill size={16} color="var(--ti-color)" />
                </ThemeIcon>
                <Text size="sm">增量同步</Text>
            </Center>
        ),
    },

    {
        value: "full",
        label: (
            <Center className="gap-1">
                <ThemeIcon size="xs" variant="transparent" color="orange">
                    <RiSendToBack size={16} color="var(--ti-color)" />
                </ThemeIcon>
                <Text size="sm">全量同步</Text>
            </Center>
        ),
    },
];

interface GroupNameModalProps {
    doClose: () => void;
    onConfirm: (groupName: string) => void;
}

function GroupNameModal({ doClose, onConfirm }: GroupNameModalProps) {
    const [groupName, setGroupName] = useState("");
    const trimmed = groupName.trim();
    const canConfirm = trimmed.length > 0;

    return (
        <Stack>
            <TextInput
                label="分组名称"
                placeholder="请输入分组名称，可输入已有分组名进行合并"
                value={groupName}
                onChange={(e) => setGroupName(e.currentTarget.value)}
                autoFocus
                onKeyDown={(e) => {
                    if (e.key === "Enter" && canConfirm) {
                        e.preventDefault();
                        onConfirm(trimmed);
                    }
                }}
            />
            <Group justify="flex-end">
                <Button variant="default" onClick={doClose}>
                    取消
                </Button>
                <Button disabled={!canConfirm} onClick={() => onConfirm(trimmed)}>
                    确认
                </Button>
            </Group>
        </Stack>
    );
}

/**
 * @deprecated 未实现
 */
export function VisualEditor() {
    const [runtimeConf, setRuntimeConf] = useAtom($nowRuntimeConf);
    const { tableList } = useFetchTableList();
    const theme = useAtomValue($theme);

    // function toggleTableItemDisabled(tableName: string) {
    //     const existing = data.find((item) => item.tableName === tableName)
    //     if (existing) {
    //         existing.disabled = !existing.disabled
    //     }
    // }

    function getGenerateConf<K extends keyof Generate>(key: K): Generate[K] {
        return runtimeConf.generate?.[key];
    }

    function saveGenerateConf<K extends keyof Generate>(key: K, value: any) {
        setRuntimeConf({
            ...runtimeConf,
            generate: {
                ...runtimeConf.generate,
                [key]: value,
            },
        });
    }

    const [collapsed, setCollapsed] = useState(true);
    const [hovered, setHovered] = useState(false);

    const {
        mode,
        selectedTableNames,
        enterSelection,
        toggleSelection,
        exitSelection,
        confirmGroup,
    } = useGroupSelection({
        onApplyGroup: (groupName, tableNames) => {
            tableNames.forEach((tableName) => {
                updateDynamicTableItem(tableName, { group: groupName });
            });
            exitSelection();
        },
    });

    useEffect(() => {
        function handleKeyDown(e: KeyboardEvent) {
            if (mode !== "selecting")
                return;
            if (e.key === "Escape") {
                e.preventDefault();
                exitSelection();
            }
            else if (e.key === "Enter") {
                e.preventDefault();
                if (selectedTableNames.size === 0)
                    return;
                showModal((options) => ({
                    title: "输入分组名称",
                    children: (
                        <GroupNameModal
                            doClose={options.doClose}
                            onConfirm={(groupName) => {
                                confirmGroup(groupName);
                                options.doClose();
                            }}
                        />
                    ),
                }));
            }
        }

        window.addEventListener("keydown", handleKeyDown);
        return () => window.removeEventListener("keydown", handleKeyDown);
    }, [mode, selectedTableNames, exitSelection, confirmGroup]);

    function updateDynamicTableItem(tableName: string, property: Partial<DynamicTableItem>) {
        const dynamicMap = runtimeConf.dynamic || {};
        const item = dynamicMap[tableName];
        setRuntimeConf({
            ...runtimeConf,
            dynamic: { ...dynamicMap, [tableName]: { ...item, ...property } },
        });
    }

    function handleEditConf(tableName: string) {
        const initialConf = runtimeConf.dynamic?.[tableName]?.conf || {};

        showModal(options => ({
            title: `配置: ${tableName}`,
            size: "max(50vw, 600px)",
            children: (
                <TableConfModal
                    tableName={tableName}
                    initialConf={initialConf}
                    onSave={(conf) => {
                        updateDynamicTableItem(tableName, { conf });
                    }}
                    doClose={options.doClose}
                />
            ),
        }));
    }

    function handleRemoveTable(tableName: string) {
        const dynamicMap = runtimeConf.dynamic || {};
        const { [tableName]: _, ...rest } = dynamicMap;
        setRuntimeConf({
            ...runtimeConf,
            dynamic: rest,
        });
    }

    function handleTableSelect(tableName: string, e: React.MouseEvent) {
        if (e.ctrlKey && e.altKey) {
            e.preventDefault();
            e.stopPropagation();
            if (mode === "idle") {
                enterSelection(tableName);
            }
            else {
                toggleSelection(tableName);
            }
            return;
        }
        if (mode === "selecting") {
            toggleSelection(tableName);
        }
    }

    const columns = useMemo(() => {
        const runtimeMap = new Map(Object.entries(runtimeConf.dynamic || {}));

        const dbTableMap = new Map(tableList.map(t => [t.tableName, t.tableComment]));
        const allTableNames = new Set<string>(dbTableMap.keys());

        runtimeMap.forEach((_, tableName) => allTableNames.add(tableName));

        const list = Array.from(allTableNames).map((tableName) => {
            const runtimeInfo = runtimeMap.get(tableName);
            const hasRuntimeInfo = !!runtimeInfo;

            return {
                ...runtimeInfo,
                tableName,
                notInDb: hasRuntimeInfo && !dbTableMap.has(tableName),
            };
        });

        list.sort((a, b) => {
            const hasGroupA = a.group ? 1 : 0;
            const hasGroupB = b.group ? 1 : 0;
            if (hasGroupA !== hasGroupB)
                return hasGroupB - hasGroupA;
            if (a.group && b.group && a.group !== b.group)
                return a.group.localeCompare(b.group);
            return a.tableName.localeCompare(b.tableName);
        });

        return list;
    }, [tableList, runtimeConf.dynamic]);

    return (
        <div style={{ display: "flex", flexDirection: "column", height: "100%" }}>
            <Card
                withBorder
                p="xs"
                mb="md"
                shadow="xs"
                onMouseEnter={() => setHovered(true)}
                onMouseLeave={() => {
                    setHovered(false);
                }}
                style={{
                    position: "relative",
                    transition: "all 0.35s cubic-bezier(0.4, 0, 0.2, 1)",
                    backgroundColor:
                        theme === "dark" ? "rgba(0, 0, 0, 0.15)" : "rgba(255, 255, 255, 0.45)",
                    backdropFilter: "blur(12px) saturate(180%)",
                    WebkitBackdropFilter: "blur(12px) saturate(180%)",
                    overflow: "hidden",
                }}
            >
                <Stack
                    gap={collapsed ? 0 : "md"}
                    align="stretch"
                    style={{ transition: "gap 0.35s cubic-bezier(0.4, 0, 0.2, 1)" }}
                >
                    {mode === "selecting" && (
                        <Text
                            size="sm"
                            c="blue"
                            style={{
                                position: "absolute",
                                left: 16,
                                top: "50%",
                                transform: "translateY(-50%)",
                            }}
                        >
                            分组选择模式 ({selectedTableNames.size} 张表已选择)
                        </Text>
                    )}
                    <ActionIcon
                        variant="subtle"
                        size="md"
                        onClick={() => setCollapsed(!collapsed)}
                        style={{
                            position: "absolute",
                            right: 16,
                            top: collapsed ? "50%" : "28px",
                            transform: `translateY(-50%) ${hovered ? "scale(1)" : "scale(0.8)"}`,
                            opacity: hovered ? 1 : 0,
                            transition: "opacity 0.3s ease, transform 0.3s ease",
                            pointerEvents: hovered ? "auto" : "none",
                        }}
                    >
                        {collapsed
                            ? (
                                    <RiEyeLine size={18} color="var(--ai-color)" />
                                )
                            : (
                                    <RiEyeOffLine size={18} color="var(--ai-color)" />
                                )}
                    </ActionIcon>
                    <Group
                        grow={!collapsed}
                        style={{ transition: "all 0.35s cubic-bezier(0.4, 0, 0.2, 1)" }}
                    >
                        <SegmentedControl
                            data={PRESET_SYNC_WAY_LIST}
                            withItemsBorders={false}
                            classNames={{
                                indicator:
                                    getGenerateConf("table-data-sync") === "full"
                                        ? "bg-[var(--mantine-color-orange-light)]!"
                                        : "bg-[var(--mantine-color-green-light)]!",
                            }}
                            value={getGenerateConf("table-data-sync") || "diff"}
                            onChange={(value) => {
                                saveGenerateConf("table-data-sync", value);
                            }}
                        />

                        {collapsed
                            && (() => {
                                const dataCount = columns.filter(c => c.data).length;
                                const structCount = columns.filter(c => c.structure).length;
                                if (dataCount === 0 && structCount === 0)
                                    return null;
                                const parts: string[] = [];
                                if (dataCount > 0)
                                    parts.push(`${dataCount}条表数据`);
                                if (structCount > 0)
                                    parts.push(`${structCount}条表结构`);
                                return (
                                    <div>
                                        <Text>{parts.join("、")}</Text>
                                    </div>
                                );
                            })()}

                        <div
                            style={{
                                opacity: collapsed ? 0 : 1,
                                maxWidth: collapsed ? 0 : undefined,
                                overflow: "hidden",
                                transition: "opacity 0.3s ease, max-width 0.35s ease",
                                whiteSpace: "nowrap",
                                flexShrink: collapsed ? 0 : undefined,
                            }}
                        >
                            <Checkbox
                                label="包含schema"
                                checked={getGenerateConf("include-schema") || false}
                                onChange={(e) => {
                                    saveGenerateConf("include-schema", e.target.checked);
                                }}
                            />
                        </div>
                        <div
                            style={{
                                opacity: collapsed ? 0 : 1,
                                maxWidth: collapsed ? 0 : undefined,
                                overflow: "hidden",
                                transition: "opacity 0.3s ease, max-width 0.35s ease",
                                whiteSpace: "nowrap",
                                flexShrink: collapsed ? 0 : undefined,
                            }}
                        >
                            <Checkbox label="SQL文件拆分" defaultChecked />
                        </div>
                        <div
                            style={{
                                opacity: collapsed ? 0 : 1,
                                maxWidth: collapsed ? 0 : undefined,
                                overflow: "hidden",
                                transition: "opacity 0.3s ease, max-width 0.35s ease",
                                whiteSpace: "nowrap",
                                flexShrink: collapsed ? 0 : undefined,
                            }}
                        >
                            <Checkbox label="显式转换" defaultChecked />
                        </div>
                    </Group>

                    <Group
                        grow
                        style={{
                            opacity: collapsed ? 0 : 1,
                            maxHeight: collapsed ? 0 : undefined,
                            overflow: "hidden",
                            transition: "opacity 0.3s ease, max-height 0.35s ease",
                        }}
                    >
                        <Select
                            label="SQL输出样式"
                            data={[
                                { value: "uppercase", label: "大写" },
                                { value: "lowercase", label: "小写" },
                            ]}
                            value={getGenerateConf("sql-output-style") || "uppercase"}
                            onChange={(value) => {
                                saveGenerateConf("sql-output-style", value);
                            }}
                        />
                        <Select
                            label="更新语句模式"
                            data={[
                                { value: "update", label: "update语句" },
                                { value: "insert", label: "转换为delete+insert语句" },
                            ]}
                            value={getGenerateConf("update-statement") || "update"}
                            onChange={(value) => {
                                saveGenerateConf("update-statement", value);
                            }}
                        />
                    </Group>
                </Stack>
            </Card>
            <div style={{ flex: 1, minHeight: 0 }}>
                <ScrollArea h="100%" offsetScrollbars type="always">
                    <GroupedTableList
                        columns={columns}
                        selectedTableNames={selectedTableNames}
                        onSelect={handleTableSelect}
                        onUpdateDynamicTableItem={updateDynamicTableItem}
                        onEditConf={handleEditConf}
                        onRemoveTable={handleRemoveTable}
                    />
                </ScrollArea>
            </div>
        </div>
    );
}
