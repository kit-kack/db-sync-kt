/**
 * 场景访问策略的文案，对象的键顺序即上拉菜单的顺序
 */
export const SCENE_POLICY_META = {
    draft: {
        label: '草稿',
        color: 'green',
        description: '仅创建者与管理员可访问，其他用户看不到该场景。',
    },
    auth: {
        label: '受邀访问',
        color: 'orange',
        description: '仅持有授权码的用户可访问，可在邀请访问里管理授权码与已授权用户。',
    },
    public: {
        label: '公开',
        color: 'red',
        description: '所有已登录用户都能访问并查看该场景。',
    },
} as const

export type ScenePolicy = keyof typeof SCENE_POLICY_META

export const POLICY_LIST = Object.entries(SCENE_POLICY_META).map(([value, meta]) => ({
    value: value as ScenePolicy,
    meta,
}))

export function resolvePolicyMeta(policy?: string) {
    return SCENE_POLICY_META[policy as ScenePolicy] ?? SCENE_POLICY_META.draft
}
