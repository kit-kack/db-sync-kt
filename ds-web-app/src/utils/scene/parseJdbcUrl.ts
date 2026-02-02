import type { Database } from '@/store/scene'

type Result = Partial<Pick<Database, 'host' | 'port' | 'catalog' | 'dialect'>> & { valid: boolean }

const MYSQL_URL_PATTERN = /^mysql:\/\/([^:\/]+)(?::(\d+))?(?:\/([^?]+))?/
const POSTGRESQL_URL_PATTERN = /^postgresql:\/\/([^:\/]+)(?::(\d+))?(?:\/([^?]+))?/
const ORACLE_URL_PATTERN_1 = /^oracle:thin:@([^:]+)(?::(\d+))?(?::([^?]+))?/
const ORACLE_URL_PATTERN_2 = /^oracle:thin:@([^:]+):(\d+):([^?]+)/
const ORACLE_URL_PATTERN_3 = /^oracle:thin:@\/\/([^:\/]+)(?::(\d+))?\/([^?]+)/
const SQLSERVER_URL_PATTERN = /^sqlserver:\/\/([^:\/;]+)(?::(\d+))?(?:;databaseName=([^;]+))?/
const H2_URL_PATTERN = /^h2:tcp:\/\/([^:\/]+)(?::(\d+))?(?:\/([^?]+))?/
const GENERIC_URL_PATTERN = /^[^:]+:\/\/([^:\/]+)(?::(\d+))?(?:\/([^?]+))?/

export function parseJdbcUrl(url: string): Result {
    try {
        // Remove jdbc: prefix if present
        const cleanUrl = url.replace(/^jdbc:/, '')

        // Extract dialect (database type)
        const dialectMatch = cleanUrl.match(/^([^:]+):/)
        if (!dialectMatch) {
            return { host: '', port: '0', catalog: '', dialect: '', valid: false }
        }

        const dialect = dialectMatch[1]

        // Common JDBC URL patterns
        let host = ''
        let port = '0'
        let catalog = ''

        if (dialect === 'mysql') {
            const mysqlMatch = cleanUrl.match(MYSQL_URL_PATTERN)
            if (mysqlMatch) {
                host = mysqlMatch[1]
                port = mysqlMatch[2] || '3306'
                catalog = mysqlMatch[3] || ''
            }
        } else if (dialect === 'postgresql') {
            const pgMatch = cleanUrl.match(POSTGRESQL_URL_PATTERN)
            if (pgMatch) {
                host = pgMatch[1]
                port = pgMatch[2] || '5432'
                catalog = pgMatch[3] || ''
            }
        } else if (dialect === 'oracle') {
            const oracleMatch = cleanUrl.match(ORACLE_URL_PATTERN_1)
            if (oracleMatch) {
                host = oracleMatch[1]
                port = oracleMatch[2] || '1521'
                catalog = oracleMatch[3] || ''
            } else {
                // Try Oracle SID format: oracle:thin:@host:port:SID
                const oracleSidMatch = cleanUrl.match(ORACLE_URL_PATTERN_2)
                if (oracleSidMatch) {
                    host = oracleSidMatch[1]
                    port = oracleSidMatch[2]
                    catalog = oracleSidMatch[3]
                } else {
                    // Try Oracle service name format: oracle:thin:@//host:port/service_name
                    const oracleServiceMatch = cleanUrl.match(ORACLE_URL_PATTERN_3)
                    if (oracleServiceMatch) {
                        host = oracleServiceMatch[1]
                        port = oracleServiceMatch[2] || '1521'
                        catalog = oracleServiceMatch[3]
                    }
                }
            }
        } else if (dialect === 'sqlserver') {
            const sqlServerMatch = cleanUrl.match(SQLSERVER_URL_PATTERN)
            if (sqlServerMatch) {
                host = sqlServerMatch[1]
                port = sqlServerMatch[2] || '1433'
                catalog = sqlServerMatch[3] || ''
            }
        } else if (dialect === 'h2') {
            const h2Match = cleanUrl.match(H2_URL_PATTERN)
            if (h2Match) {
                host = h2Match[1]
                port = h2Match[2] || '9092'
                catalog = h2Match[3] ? h2Match[3].split('/').pop() || '' : ''
            }
        } else {
            // Generic pattern for other databases
            const genericMatch = cleanUrl.match(GENERIC_URL_PATTERN)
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
            dialect,
            valid: host !== '',
        }
    } catch (error) {
        return { host: '', port: '0', catalog: '', dialect: '', valid: false }
    }
}
