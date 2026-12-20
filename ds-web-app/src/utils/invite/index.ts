const INVITE_SESSION_KEY = 'invite'

/**
 * 解析邀请码并保存到sessionStorage中
 */
export function resolveInviteToSession() {
    // 获取当前网址中的?invite=xxx参数
    const url = new URL(window.location.href)
    const invite = url.searchParams.get('invite')
    if (!invite) {
        return null
    }
    // 将invite参数保存到sessionStorage中，等待用户登录并确认加入
    sessionStorage.setItem(INVITE_SESSION_KEY, invite)
    // 移除地址栏中的授权码，保留路由 hash
    url.searchParams.delete('invite')
    window.history.replaceState(null, '', url.pathname + url.search + url.hash)
    return invite
}

/**
 * 读取待处理的邀请码（不移除，确认加入或放弃后再清理）
 */
export function peekInviteFromSession() {
    return sessionStorage.getItem(INVITE_SESSION_KEY)
}

/**
 * 清除待处理的邀请码
 */
export function clearInviteFromSession() {
    sessionStorage.removeItem(INVITE_SESSION_KEY)
}

/**
 * 登录成功后的继续路径：有待处理邀请时进入邀请确认页，否则进入首页
 */
export function getPostLoginPath() {
    return peekInviteFromSession() ? '/invite' : '/dashboard'
}
