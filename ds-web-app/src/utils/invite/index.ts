/**
 * 解析邀请码并保存到sessionStorage中
 */
export function resolveInviteToSession() {
    // 获取当前网址中的?invite=xxx参数
    const urlParams = new URLSearchParams(window.location.search)
    const invite = urlParams.get('invite')
    if (invite) {
        // 将invite参数保存到sessionStorage中
        sessionStorage.setItem('invite', invite)

        // 移除授权码
        urlParams.delete('invite')
        window.history.replaceState(null, '', window.location.pathname + urlParams.toString())
    }
}

/**
 * 从sessionStorage中获取邀请码并移除
 */
export function getInviteFromSession() {
    // 从sessionStorage中获取invite参数
    const value = sessionStorage.getItem('invite')
    if (value) {
        // 移除授权码
        sessionStorage.removeItem('invite')
    }
    return value
}
