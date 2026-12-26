import type { User } from '@/store/user'
import { isLocalOAuthPlatform } from '@/utils/oauth'

export const REMEMBERED_ACCOUNT_TTL_MS = 7 * 24 * 60 * 60 * 1000
const STORAGE_KEY = 'db-sync-remembered-accounts'

export interface RememberedAccount {
    username: string
    loginType: 'local' | 'oauth'
    token: string
    user: User
    savedAt: number
    expiresAt: number
}

function isRememberedAccount(value: unknown): value is RememberedAccount {
    if (!value || typeof value !== 'object') {
        return false
    }
    const account = value as Partial<RememberedAccount>
    return (
        typeof account.username === 'string' &&
        typeof account.token === 'string' &&
        account.token.length > 0 &&
        typeof account.savedAt === 'number' &&
        typeof account.expiresAt === 'number' &&
        (account.loginType === 'local' || account.loginType === 'oauth') &&
        !!account.user &&
        typeof account.user === 'object' &&
        typeof account.user.username === 'string'
    )
}

function readStoredAccounts(): RememberedAccount[] {
    try {
        const raw = localStorage.getItem(STORAGE_KEY)
        if (!raw) {
            return []
        }
        const parsed: unknown = JSON.parse(raw)
        return Array.isArray(parsed) ? parsed.filter(isRememberedAccount) : []
    } catch {
        return []
    }
}

function writeStoredAccounts(accounts: RememberedAccount[]) {
    try {
        localStorage.setItem(STORAGE_KEY, JSON.stringify(accounts))
    } catch {
        // 本地存储不可用或空间已满时，不影响正常登录流程
    }
}

export function getRememberedAccounts() {
    const now = Date.now()
    const stored = readStoredAccounts()
    const valid = stored.filter((account) => account.expiresAt > now)
    if (valid.length !== stored.length) {
        writeStoredAccounts(valid)
    }
    return valid.sort((a, b) => b.savedAt - a.savedAt)
}

export function rememberAccount(token: string, user: User) {
    if (!token || !user?.username) {
        return getRememberedAccounts()
    }
    const now = Date.now()
    const account: RememberedAccount = {
        username: user.username,
        loginType: isLocalOAuthPlatform(user.oauthPlatform) ? 'local' : 'oauth',
        token,
        user,
        savedAt: now,
        expiresAt: now + REMEMBERED_ACCOUNT_TTL_MS,
    }
    const next = [
        account,
        ...getRememberedAccounts().filter((item) => item.username !== user.username),
    ]
    writeStoredAccounts(next)
    return next
}

export function removeRememberedAccount(username: string) {
    const next = getRememberedAccounts().filter((item) => item.username !== username)
    writeStoredAccounts(next)
    return next
}
