export function initPaths(obj: any, path: string[]) {
    let current = obj
    for (const key of path) {
        if (!current[key]) {
            current[key] = {}
        }
        current = current[key]
    }
}
