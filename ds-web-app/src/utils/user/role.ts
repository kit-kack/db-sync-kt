export function getRoleName(role: string | undefined) {
    switch (role) {
        case 'superadmin':
            return '超级管理员'
        case 'admin':
            return '管理员'
        case 'disabled':
            return '已禁用'
        default:
            return '访客'
    }
}
