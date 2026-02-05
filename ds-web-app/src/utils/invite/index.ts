export function resolveInviteToSession() {
    // 获取当前网址中的?invite=xxx参数
    const urlParams = new URLSearchParams(window.location.search)
    const invite = urlParams.get('invite')
    if (invite) {
        // 将invite参数保存到sessionStorage中
        sessionStorage.setItem('invite', invite)

        // 移除邀请码
        urlParams.delete('invite')
        window.history.replaceState(null, '', window.location.pathname + urlParams.toString())
    }
}

export function getInviteFromSession() {
    // 从sessionStorage中获取invite参数
    const value = sessionStorage.getItem('invite')
    if (value) {
        // 移除邀请码
        sessionStorage.removeItem('invite')
    }
    return value
}
