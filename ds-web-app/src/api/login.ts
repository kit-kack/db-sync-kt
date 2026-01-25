import type { User } from '@/store/user'

export interface LoginPlatform {
    name: 'github' | 'gitee' | 'gitlab'
    url: string
}

export function getLoginPlatform(): Promise<LoginPlatform | null> {
    return Promise.resolve({
        name: 'gitee',
        url: 'https://',
    })
}

export function login({
    username,
    password,
}: Record<string, string>): Promise<{ accessToken: string; user: User }> {
    if (username === 'admin' && password === '123456') {
        return Promise.resolve({
            accessToken: 'xxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxxx',
            user: { username: 'admin' },
        })
    }
    return Promise.reject(new Error('用户名或密码错误'))
}
