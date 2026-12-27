import type { Database } from '@/store/scene'
import YAML from 'yaml'

type DataSourceKey = 'jdbcUrl' | 'driverClassName' | 'username' | 'password' | 'schema'

const KEY_ALIASES: Record<string, DataSourceKey> = {
    url: 'jdbcUrl',
    'jdbc-url': 'jdbcUrl',
    jdbcurl: 'jdbcUrl',
    jdbcUrl: 'jdbcUrl',
    'driver-class-name': 'driverClassName',
    driverclassname: 'driverClassName',
    driverClassName: 'driverClassName',
    username: 'username',
    password: 'password',
    schema: 'schema',
}

const LINE_KEY_REGEX = /^(?:spring\.datasource\.|datasource\.)?([a-zA-Z0-9_.-]+)\s*[:=]\s*(.+)$/i

const DRIVER_TO_DIALECT: Record<string, string> = {
    'org.postgresql.Driver': 'postgresql',
    'oracle.jdbc.OracleDriver': 'oracle',
    'com.mysql.cj.jdbc.Driver': 'mysql',
    'com.kingbase8.Driver': 'kingbase',
    'com.oceanbase.jdbc.Driver': 'oceanbase',
    'com.alipay.oceanbase.jdbc.Driver': 'oceanbase',
    'com.microsoft.sqlserver.jdbc.SQLServerDriver': 'sqlserver',
}

const URL_PREFIX_TO_DIALECT: Record<string, string> = {
    'jdbc:postgresql:': 'postgresql',
    'jdbc:mysql:': 'mysql',
    'jdbc:oracle:': 'oracle',
    'jdbc:kingbase8:': 'kingbase',
    'jdbc:oceanbase:oracle:': 'oceanbase_oracle',
    'jdbc:oceanbase:': 'oceanbase',
    'jdbc:sqlserver:': 'sqlserver',
}

function normalizeKey(key: string): DataSourceKey | undefined {
    const lower = key.toLowerCase().replace(/[_\s]/g, '-')
    return KEY_ALIASES[lower] ?? KEY_ALIASES[key]
}

function flattenObject(obj: unknown, prefix = ''): Record<string, unknown> {
    const result: Record<string, unknown> = {}
    if (obj == null) {
        return result
    }
    if (typeof obj !== 'object') {
        result[prefix] = obj
        return result
    }
    if (Array.isArray(obj)) {
        result[prefix] = obj
        return result
    }
    for (const [key, value] of Object.entries(obj)) {
        const newKey = prefix ? `${prefix}.${key}` : key
        Object.assign(result, flattenObject(value, newKey))
    }
    return result
}

function parseProperties(text: string): Record<string, unknown> {
    const result: Record<string, unknown> = {}
    for (const rawLine of text.split(/\r?\n/)) {
        const line = rawLine.trim()
        if (!line || line.startsWith('#')) {
            continue
        }
        const match = line.match(LINE_KEY_REGEX)
        if (!match) {
            continue
        }
        const key = match[1].trim()
        const value = match[2].trim().replace(/^["']|["']$/g, '')
        result[key] = value
    }
    return result
}

function parseYaml(text: string): Record<string, unknown> {
    const parsed = YAML.parse(text)
    const flat = flattenObject(parsed)
    const result: Record<string, unknown> = {}
    for (const [key, value] of Object.entries(flat)) {
        const normalizedKey = key
            .replace(/^spring\.datasource\./, '')
            .replace(/^datasource\./, '')
            .replace(/^spring\./, '')
        result[normalizedKey] = value
    }
    return result
}

function parseText(text: string): Record<string, unknown> {
    const trimmed = text.trim()
    if (trimmed.includes('\n') && trimmed.includes(':')) {
        try {
            const yamlResult = parseYaml(text)
            if (Object.keys(yamlResult).length > 0) {
                return yamlResult
            }
        } catch {
            // fall through
        }
    }
    return parseProperties(text)
}

function pickDataSource(
    flat: Record<string, unknown>,
    source: 'test' | 'dev',
): Partial<Record<DataSourceKey, string>> {
    const result: Partial<Record<DataSourceKey, string>> = {}

    const entries = Object.entries(flat)

    // First pass: try prefixed keys
    const prefixes = [
        `spring.datasource.`,
        `datasource.`,
        `dataSource.base.`,
        `dataSource.${source}.`,
    ]

    for (const [key, value] of entries) {
        for (const prefix of prefixes) {
            if (key.startsWith(prefix)) {
                const field = key.slice(prefix.length)
                const dataKey = normalizeKey(field)
                if (dataKey && typeof value === 'string') {
                    result[dataKey] = value
                }
            }
        }
    }

    // Second pass: fallback to plain keys if no prefixed match found
    const hasPrefixedMatch = Object.keys(result).length > 0
    if (!hasPrefixedMatch) {
        for (const [key, value] of entries) {
            const dataKey = normalizeKey(key)
            if (dataKey && typeof value === 'string') {
                result[dataKey] = value
            }
        }
    }

    return result
}

function inferDialect(driverClassName?: string, jdbcUrl?: string): string | undefined {
    // OceanBase 驱动同时支持 MySQL / Oracle 兼容模式，优先按 URL 区分模式
    if (jdbcUrl && jdbcUrl.trim().toLowerCase().startsWith('jdbc:oceanbase:oracle:')) {
        return 'oceanbase_oracle'
    }
    if (driverClassName) {
        const normalized = driverClassName.trim()
        for (const [driver, dialect] of Object.entries(DRIVER_TO_DIALECT)) {
            if (driver.toLowerCase() === normalized.toLowerCase()) {
                return dialect
            }
        }
    }
    if (jdbcUrl) {
        const lower = jdbcUrl.toLowerCase()
        for (const [prefix, dialect] of Object.entries(URL_PREFIX_TO_DIALECT)) {
            if (lower.startsWith(prefix)) {
                return dialect
            }
        }
    }
    return undefined
}

export function parseDataSourceConfig(text: string, source: 'test' | 'dev'): Partial<Database> {
    const flat = parseText(text)
    const picked = pickDataSource(flat, source)

    const dialect = inferDialect(picked.driverClassName, picked.jdbcUrl)
    const result: Partial<Database> = {}

    if (picked.jdbcUrl) result.jdbcUrl = picked.jdbcUrl
    if (picked.driverClassName) result.driverClassName = picked.driverClassName
    if (picked.username) result.username = picked.username
    if (picked.password) result.password = picked.password
    if (picked.schema) result.schema = picked.schema
    if (dialect) result.dialect = dialect

    return result
}
