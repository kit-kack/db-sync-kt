import DbSyncIcon from '@assets/database/db.svg?react'
import { Text } from '@mantine/core'

const stubStyle: React.CSSProperties = {
    background:
        'radial-gradient(120% 85% at 0% 0%, rgba(47, 212, 165, 0.18) 0%, rgba(47, 212, 165, 0) 55%), linear-gradient(rgba(255, 255, 255, 0.055) 1px, transparent 1px), linear-gradient(90deg, rgba(255, 255, 255, 0.055) 1px, transparent 1px), #09090b',
    backgroundSize: 'auto, 22px 22px, 22px 22px, auto',
}

/**
 * 登录、邀请确认等认证页面共用的双栏卡片外壳
 */
export function AuthShell({
    children,
    compact = false,
}: Readonly<{ children: React.ReactNode; compact?: boolean }>) {
    const widthClass = compact ? 'max-w-[720px]' : 'max-w-[820px]'
    return (
        <div className="relative flex min-h-screen w-full items-center justify-center p-4 sm:p-8">
            <div
                className={`auth-card grid w-full ${widthClass} grid-cols-1 overflow-hidden rounded-[20px] border border-(--mantine-color-default-border) bg-(--mantine-color-body) shadow-[0_28px_70px_-32px_rgba(9,9,11,0.35),0_2px_6px_rgba(9,9,11,0.05)] sm:grid-cols-[200px_1fr]`}
            >
                <aside
                    className="relative flex flex-row items-center justify-between gap-4 border-b border-white/10 px-7 py-5 sm:flex-col sm:items-start sm:justify-between sm:border-r sm:border-b-0 sm:px-7 sm:py-8"
                    style={stubStyle}
                >
                    <DbSyncIcon
                        width={48}
                        height={48}
                        style={{ color: 'rgba(255, 255, 255, 0.92)' }}
                    />
                    <Text size="xs" fw={600} style={{ color: 'rgba(255, 255, 255, 0.88)' }}>
                        数据库同步工具
                    </Text>
                </aside>
                <section className="flex min-w-0 flex-col px-7 py-8 sm:px-10 sm:py-10">
                    {children}
                </section>
            </div>
            <style>{`
                @keyframes auth-rise {
                    from { opacity: 0; transform: translateY(10px); }
                    to { opacity: 1; transform: none; }
                }
                .auth-card { animation: auth-rise 0.36s cubic-bezier(0.2, 0.7, 0.2, 1) both; }
                @media (prefers-reduced-motion: reduce) {
                    .auth-card { animation: none; }
                }
            `}</style>
        </div>
    )
}
