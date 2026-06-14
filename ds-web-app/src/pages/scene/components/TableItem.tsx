import type { DynamicTableItem } from "@/utils/scene/configuration-def";
import {
    ActionIcon,
    Card,
    Chip,
    Group,
    Text,
    Tooltip,
} from "@mantine/core";
import {
    RiArrowRightSLine,
    RiCloseLine,
    RiEyeLine,
    RiEyeOffLine,
} from "@remixicon/react";

export interface TableItemProps {
    tableName: string;
    tableComment?: string;
    disabled?: boolean;
    structure?: boolean;
    data?: boolean;
    notInDb?: boolean;
    selected?: boolean;
    onUpdateDynamicTableItem: (tableName: string, property: Partial<DynamicTableItem>) => void;
    onEditConf: (tableName: string) => void;
    onRemoveTable: (tableName: string) => void;
    onSelect?: (tableName: string, e: React.MouseEvent) => void;
}

function getBorderColor(item: Pick<TableItemProps, "disabled" | "data" | "structure">): string | undefined {
    if (item.disabled) {
        return;
    }
    if (item.data) {
        if (item.structure) {
            return "green";
        }
        return "cyan";
    }
    else if (item.structure) {
        return "cyan";
    }
}

function getCardBackground(item: Pick<TableItemProps, "disabled" | "structure" | "data">): string | undefined {
    if (item.disabled) {
        return "var(--mantine-primary-color-light-hover)";
    }
    if (item.structure || item.data) {
        return "var(--mantine-primary-color-light)";
    }
    return undefined;
}

function stopPropagation(e: React.MouseEvent) {
    e.stopPropagation();
}

export function TableItem(props: TableItemProps) {
    const {
        tableName,
        tableComment,
        disabled,
        structure,
        data,
        notInDb,
        selected,
        onUpdateDynamicTableItem,
        onEditConf,
        onRemoveTable,
        onSelect,
    } = props;

    const borderColor = getBorderColor({ disabled, data, structure });

    function handleCardClick(e: React.MouseEvent) {
        onSelect?.(tableName, e);
    }

    return (
        <Card
            withBorder
            p="xs"
            mb={4}
            shadow="xs"
            onClick={handleCardClick}
            style={{
                backgroundColor: getCardBackground({ disabled, structure, data }),
                cursor: onSelect ? "pointer" : "default",
                outline: selected ? "2px solid var(--mantine-color-blue-6)" : undefined,
                outlineOffset: selected ? "2px" : undefined,
                borderColor,
            }}
        >
            <Group justify="space-between">
                <Group gap="xs">
                    <ActionIcon
                        variant="subtle"
                        onClick={(e) => {
                            stopPropagation(e);
                            onUpdateDynamicTableItem(tableName, { disabled: !disabled });
                        }}
                    >
                        {disabled
                            ? (
                                    <RiEyeOffLine color="var(--ai-color)" size={16} />
                                )
                            : (
                                    <RiEyeLine color="var(--ai-color)" size={16} />
                                )}
                    </ActionIcon>
                    <Tooltip label={tableComment || "无注释"} disabled={!tableComment}>
                        <Text c={notInDb ? "red" : disabled ? "dimmed" : undefined}>
                            {tableName}
                        </Text>
                    </Tooltip>
                    {notInDb && (
                        <ActionIcon
                            variant="transparent"
                            onClick={(e) => {
                                stopPropagation(e);
                                onRemoveTable(tableName);
                            }}
                        >
                            <RiCloseLine color="var(--ai-color)" size={16} />
                        </ActionIcon>
                    )}
                </Group>
                <Group gap="xs">
                    <Chip
                        size="xs"
                        checked={structure}
                        onClick={(e) => {
                            stopPropagation(e);
                            onUpdateDynamicTableItem(tableName, { structure: !structure });
                        }}
                    >
                        结构
                    </Chip>
                    <Chip
                        size="xs"
                        checked={data}
                        onClick={(e) => {
                            stopPropagation(e);
                            onUpdateDynamicTableItem(tableName, { data: !data });
                        }}
                    >
                        数据
                    </Chip>

                    <ActionIcon
                        variant="subtle"
                        size="xs"
                        onClick={(e) => {
                            stopPropagation(e);
                            onEditConf(tableName);
                        }}
                    >
                        <RiArrowRightSLine size={16} color="var(--ai-color)" />
                    </ActionIcon>
                </Group>
            </Group>
        </Card>
    );
}
