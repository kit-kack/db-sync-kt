import type { Database } from '@/store/scene'

type Result = Partial<Pick<Database, 'host' | 'port' | 'catalog'>> & { valid: boolean }

const DIALECT_PATTERN = /^([^:]+):/

const MYSQL_URL_PATTERN = /^mysql:\/\/([^:\/]+)(?::(\d+))?(?:\/([^?]+))?/
const POSTGRESQL_URL_PATTERN = /^postgresql:\/\/([^:\/]+)(?::(\d+))?(?:\/([^?]+))?/
const ORACLE_URL_PATTERN_1 = /^oracle:thin:@([^:]+)(?::(\d+))?(?::([^?]+))?/
const ORACLE_URL_PATTERN_2 = /^oracle:thin:@([^:]+):(\d+):([^?]+)/
const ORACLE_URL_PATTERN_3 = /^oracle:thin:@\/\/([^:\/]+)(?::(\d+))?\/([^?]+)/
const SQLSERVER_URL_PATTERN = /^sqlserver:\/\/([^:\/;]+)(?::(\d+))?(?:;databaseName=([^;]+))?/i
const H2_URL_PATTERN = /^h2:tcp:\/\/([^:\/]+)(?::(\d+))?(?:\/([^?]+))?/
const OCEANBASE_URL_PATTERN = /^oceanbase:(?:oracle:)?\/\/([^:\/]+)(?::(\d+))?(?:\/([^?]+))?/
const GENERIC_URL_PATTERN = /^[^:]+:\/\/([^:\/]+)(?::(\d+))?(?:\/([^?]+))?/

export function parseJdbcUrl(database: Readonly<Database>): Result {
    const url = database.jdbcUrl
    if (!url) return { host: '', port: '0', catalog: '', valid: false }
    try {
        // Remove jdbc: prefix if present
        const cleanUrl = url.replace(/^jdbc:/, '')

        // Extract dialect (database type)
        const dialectMatch = DIALECT_PATTERN.exec(cleanUrl)
        if (!dialectMatch) {
            return { host: '', port: '0', catalog: '', valid: false }
        }

        const dialect = dialectMatch[1]

        // Common JDBC URL patterns
        let host = ''
        let port = '0'
        let catalog = ''

        if (dialect === 'mysql') {
            const mysqlMatch = MYSQL_URL_PATTERN.exec(cleanUrl)
            if (mysqlMatch) {
                host = mysqlMatch[1]
                port = mysqlMatch[2] || '3306'
                catalog = mysqlMatch[3] || ''
            }
        } else if (dialect === 'postgresql') {
            const pgMatch = POSTGRESQL_URL_PATTERN.exec(cleanUrl)
            if (pgMatch) {
                host = pgMatch[1]
                port = pgMatch[2] || '5432'
                catalog = pgMatch[3] || ''
            }
        } else if (dialect === 'oracle') {
            const oracleMatch = ORACLE_URL_PATTERN_1.exec(cleanUrl)
            if (oracleMatch) {
                host = oracleMatch[1]
                port = oracleMatch[2] || '1521'
                catalog = oracleMatch[3] || ''
            } else {
                // Try Oracle SID format: oracle:thin:@host:port:SID
                const oracleSidMatch = ORACLE_URL_PATTERN_2.exec(cleanUrl)
                if (oracleSidMatch) {
                    host = oracleSidMatch[1]
                    port = oracleSidMatch[2]
                    catalog = oracleSidMatch[3]
                } else {
                    // Try Oracle service name format: oracle:thin:@//host:port/service_name
                    const oracleServiceMatch = ORACLE_URL_PATTERN_3.exec(cleanUrl)
                    if (oracleServiceMatch) {
                        host = oracleServiceMatch[1]
                        port = oracleServiceMatch[2] || '1521'
                        catalog = oracleServiceMatch[3]
                    }
                }
            }
            // oracle需要加上当前用户
            if (catalog) {
                catalog = `${database.username}@${catalog}`
            }
        } else if (dialect === 'sqlserver') {
            const sqlServerMatch = SQLSERVER_URL_PATTERN.exec(cleanUrl)
            if (sqlServerMatch) {
                host = sqlServerMatch[1]
                port = sqlServerMatch[2] || '1433'
                catalog = sqlServerMatch[3] || ''
            }
        } else if (dialect === 'h2') {
            const h2Match = H2_URL_PATTERN.exec(cleanUrl)
            if (h2Match) {
                host = h2Match[1]
                port = h2Match[2] || '9092'
                catalog = h2Match[3] ? h2Match[3].split('/').pop() || '' : ''
            }
        } else if (dialect === 'oceanbase' || dialect === 'oceanbase_oracle') {
            const oceanbaseMatch = OCEANBASE_URL_PATTERN.exec(cleanUrl)
            if (oceanbaseMatch) {
                host = oceanbaseMatch[1]
                port = oceanbaseMatch[2] || '2881'
                catalog = oceanbaseMatch[3] || ''
            }
        } else {
            // Generic pattern for other databases
            const genericMatch = GENERIC_URL_PATTERN.exec(cleanUrl)
            if (genericMatch) {
                host = genericMatch[1]
                port = genericMatch[2] || '0'
                catalog = genericMatch[3] || ''
            }
        }

        return {
            host,
            port,
            catalog,
            valid: host !== '',
        }
    } catch (error) {
        return { host: '', port: '0', catalog: '', valid: false }
    }
}
