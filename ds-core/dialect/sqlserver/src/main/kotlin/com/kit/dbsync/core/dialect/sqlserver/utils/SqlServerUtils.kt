package com.kit.dbsync.core.dialect.sqlserver.utils

import com.kit.dbsync.core.model.TableColumn
import com.kit.dbsync.core.model.TableColumnType
import com.kit.dbsync.core.query.SCHEMA_PARAM
import com.kit.dbsync.core.query.TableNameSpace
import com.kit.dbsync.core.result.SqlGenerator

/**
 * SQL Server 方言公共工具。
 */
object SqlServerUtils {

    /** SQL Server 默认 schema */
    const val DEFAULT_SCHEMA = "dbo"

    private val SQL_STRING_LITERAL_REGEX = Regex("""^(?:[nN])?'((?:[^']|'')*)'$""")

    /** 日期时间类型：部分方言（如 MySQL）的默认值是不带引号的字面量 */
    private val TEMPORAL_TYPES = setOf("date", "time", "datetime", "timestamp", "datetime2", "smalldatetime", "datetimeoffset")
    private val TEMPORAL_LITERAL_REGEX = Regex(
        """^\d{4}-\d{1,2}-\d{1,2}([ T]\d{1,2}:\d{1,2}:\d{1,2}(\.\d{1,7})?)?$|^\d{1,2}:\d{1,2}:\d{1,2}(\.\d{1,7})?$"""
    )

    /**
     * 元数据查询使用的 schema：未配置或为空时使用 dbo。
     */
    fun resolveSchema(tableNameSpace: TableNameSpace): String {
        return tableNameSpace.schemaName?.takeIf { it.isNotBlank() } ?: DEFAULT_SCHEMA
    }

    /**
     * 元数据查询参数：schema 缺失时补成 dbo。
     */
    fun tableQueryParams(tableNameSpace: TableNameSpace): Map<String, Any?> {
        val params = LinkedHashMap<String, Any?>(tableNameSpace.toMap())
        params[SCHEMA_PARAM] = resolveSchema(tableNameSpace)
        return params
    }

    /**
     * 默认值 / 生成列表达式格式化。
     * SQL Server 目录视图返回的 default_constraints.definition / computed_columns.definition 已带括号，
     * 跨方言来源（如 MySQL）给出的默认值可能是裸表达式，统一补一层括号。
     */
    fun addBracketIfNeed(content: String, columnType: TableColumnType, sqlGenerator: SqlGenerator): String {
        val trimmed = content.trim()
        if (trimmed.isEmpty()) {
            return trimmed
        }
        // SQL Server 目录返回的 definition 已带括号；MySQL 表达式默认值同样以括号包裹
        if (trimmed.startsWith("(") && trimmed.endsWith(")")) {
            return trimmed
        }
        // Oracle / PostgreSQL / SQL Server 默认值中的 SQL 字符串字面量已是合法表达式
        if (SQL_STRING_LITERAL_REGEX.matches(trimmed)) {
            return trimmed
        }
        // MySQL 的字符类型默认值是去掉引号的裸字符串（charOctetLength 表示字符类型）
        if (columnType.charOctetLength > 0) {
            return sqlGenerator.translateEscapeCharsWhenStorage(content, TableColumnType.TEXT_TYPE)
        }
        // MySQL 日期时间类型默认值是不带引号的日期时间字面量
        if (columnType.name.lowercase() in TEMPORAL_TYPES && TEMPORAL_LITERAL_REGEX.matches(trimmed)) {
            return sqlGenerator.translateEscapeCharsWhenStorage(trimmed, TableColumnType.TEXT_TYPE)
        }
        // 数字、函数等表达式统一补一层括号
        return "($trimmed)"
    }

    /**
     * SQL Server 方括号标识符。
     */
    fun quoteIdentifier(identifier: String): String {
        return "[${identifier.replace("]", "]]")}]"
    }

    /**
     * 字符串字面量（N'...'），用于扩展属性 level 名称等非 SQL 生成器通道的值。
     */
    fun quoteString(value: String): String {
        return "N'${value.replace("'", "''")}'"
    }

    /**
     * 表所在的 schema，未知时回退 dbo。
     */
    fun schemaName(sqlGenerator: SqlGenerator): String {
        return sqlGenerator.table.schemaName?.takeIf { it.isNotBlank() } ?: DEFAULT_SCHEMA
    }

    /**
     * 带 schema 的方括号对象名（用于 OBJECT_ID 等函数参数）。
     */
    fun qualifiedObjectName(sqlGenerator: SqlGenerator): String {
        return quoteIdentifier(schemaName(sqlGenerator)) + "." + quoteIdentifier(sqlGenerator.table.tableName)
    }

    /**
     * 修改表/列注释时必须先更新已存在的 MS_Description 扩展属性，不存在时再新增。
     */
    fun modifyExtendedPropertySql(
        sqlGenerator: SqlGenerator,
        comment: String,
        column: TableColumn? = null
    ): String {
        val schema = schemaName(sqlGenerator)
        val tableName = sqlGenerator.table.tableName
        val objectNameLiteral = quoteString(qualifiedObjectName(sqlGenerator))
        val valueLiteral = sqlGenerator.translateEscapeCharsWhenStorage(comment, TableColumnType.TEXT_TYPE)
        val minorId = if (column == null) {
            "0"
        } else {
            "COLUMNPROPERTY(OBJECT_ID($objectNameLiteral), ${quoteString(column.columnName)}, 'ColumnId')"
        }
        val levelParams = StringBuilder()
            .append("@level0type = N'SCHEMA', @level0name = ").append(quoteString(schema))
            .append(", @level1type = N'TABLE', @level1name = ").append(quoteString(tableName))
        if (column != null) {
            levelParams.append(", @level2type = N'COLUMN', @level2name = ").append(quoteString(column.columnName))
        }
        val commonParams = "@name = N'MS_Description', @value = $valueLiteral, $levelParams"
        return buildString {
            append("IF EXISTS (SELECT 1 FROM sys.extended_properties WHERE class = 1 AND major_id = OBJECT_ID(")
                .append(objectNameLiteral)
                .append(") AND minor_id = ")
                .append(minorId)
                .append(" AND name = N'MS_Description')\n")
                .append("    EXEC sys.sp_updateextendedproperty ")
                .append(commonParams)
                .append(";\n")
                .append("ELSE\n")
                .append("    EXEC sys.sp_addextendedproperty ")
                .append(commonParams)
                .append(";")
        }
    }

    /**
     * 删除列上已存在的默认约束（约束名由系统生成，需要查询目录后动态执行）。
     * 使用按表名+列名生成的独立变量名，保证同批次内多个列的修改语句可以共存。
     */
    fun dropDefaultConstraintSql(sqlGenerator: SqlGenerator, column: TableColumn): String {
        val objectNameLiteral = quoteString(qualifiedObjectName(sqlGenerator))
        val columnLiteral = quoteString(column.columnName)
        val variableName = "@df_" + Integer.toHexString(
            (sqlGenerator.table.tableName + "." + column.columnName).hashCode()
        )
        val tableForDynamicSql = sqlGenerator.transformedTableName.replace("'", "''")
        val whereCondition = "dc.parent_object_id = OBJECT_ID($objectNameLiteral) AND c.name = $columnLiteral"
        val joinCondition = "c.object_id = dc.parent_object_id AND c.column_id = dc.parent_column_id"
        return buildString {
            append("DECLARE ").append(variableName).append(" sysname;\n")
            append("SELECT ").append(variableName).append(" = dc.name FROM sys.default_constraints dc JOIN sys.columns c ON ")
                .append(joinCondition)
                .append(" WHERE ").append(whereCondition).append(";\n")
            append("IF ").append(variableName).append(" IS NOT NULL\n")
            append("    EXEC(N'ALTER TABLE ").append(tableForDynamicSql).append(" DROP CONSTRAINT ' + QUOTENAME(")
                .append(variableName).append("));")
        }
    }
}
