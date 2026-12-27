package com.kit.dbsync.core.dialect.sqlserver

import com.alibaba.druid.DbType
import com.kit.dbsync.core.dialect.DialectConstants
import com.kit.dbsync.core.dialect.DialectRegistry
import com.kit.dbsync.core.dialect.sqlserver.sql.SqlServerColumnAddSqlBuilder
import com.kit.dbsync.core.dialect.sqlserver.sql.SqlServerColumnModifySqlBuilder
import com.kit.dbsync.core.dialect.sqlserver.sql.SqlServerIndexCreateSqlBuilder
import com.kit.dbsync.core.dialect.sqlserver.sql.SqlServerIndexDropSqlBuilder
import com.kit.dbsync.core.dialect.sqlserver.sql.SqlServerTableCreateSqlBuilder
import com.kit.dbsync.core.model.DbProcedure
import com.kit.dbsync.core.model.DbSequence
import com.kit.dbsync.core.model.GeneratedColumnType
import com.kit.dbsync.core.model.IndexType
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.model.TableColumn
import com.kit.dbsync.core.model.TableColumnType
import com.kit.dbsync.core.model.TableIndex
import com.kit.dbsync.core.model.TableRow
import com.kit.dbsync.core.model.type.QuoteStr
import com.kit.dbsync.core.model.type.TypeMappingHelper
import com.kit.dbsync.core.model.type.TypeMappingResolver
import com.kit.dbsync.core.model.type.TypeMappingValidator
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.SqlOutputStyle
import com.kit.dbsync.core.result.SqlType
import com.kit.dbsync.core.utils.Some
import java.sql.Timestamp
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class SqlServerDialectTest {

    private val allDialects = listOf(
        "mysql", "oracle", "postgresql", "kingbase", "oceanbase", "oceanbase_oracle", "sqlserver"
    )

    private fun tableColumn(
        name: String,
        typeName: String,
        readableType: String,
        nonNull: Boolean = false,
        defaultEl: String? = null,
        remarks: String? = null,
        autoIncrement: Boolean = false,
        expr: QuoteStr? = null,
        generatedColumnType: GeneratedColumnType = GeneratedColumnType.NONE,
        charOctetLength: Int = -1,
    ): TableColumn = TableColumn(
        tableName = "t",
        columnName = name,
        columnType = TableColumnType(typeName, 10, 2, charOctetLength, isAutoIncrement = autoIncrement).apply {
            lowerHumanReadableType = readableType
        },
        nonNull = nonNull,
        defaultEl = defaultEl,
        remarks = remarks,
        expr = expr,
        isAutoIncrement = autoIncrement,
        generatedColumnType = generatedColumnType,
    )

    private fun quote(str: String, dialect: SqlServerDialect = SqlServerDialect()): QuoteStr =
        QuoteStr.newQuoteStr(str, dialect)

    private fun generator(table: Table, includeSchema: Boolean = true): SqlGenerator = SqlGenerator(
        table = table,
        dialectInstance = SqlServerDialect(),
        style = { it },
        transformIfIsKeyword = { it },
        isIncludeSchema = includeSchema,
        sqlOutputStyle = SqlOutputStyle.LOWERCASE,
    )

    @Test
    fun `sqlserver dialect is registered through SPI`() {
        val dialect = DialectRegistry.load(DialectConstants.SQLSERVER)
        assertIs<SqlServerDialect>(dialect)
        assertEquals(DbType.sqlserver, dialect.dbType)
        assertEquals('[' to ']', dialect.keywordQuote)
    }

    @Test
    fun `type mappings cover every dialect pair`() {
        for (source in allDialects) {
            for (target in allDialects) {
                val mapping = TypeMappingHelper.loadRawTypeMapping("$source/$target.yml")
                assertTrue(mapping.isNotEmpty(), "$source -> $target 的类型映射为空")
            }
        }
    }

    @Test
    fun `type mapping converts to and from sqlserver`() {
        val resolver = TypeMappingResolver.BUILTIN
        fun type(name: String, precision: Int, scale: Int, octet: Int = -1) =
            TableColumnType(name, precision, scale, octet)

        assertEquals("nvarchar(10)", resolver.convertType(type("varchar", 10, -1, 10), "mysql", "sqlserver"))
        assertEquals("nvarchar(max)", resolver.convertType(type("varchar", 5000, -1, 5000), "mysql", "sqlserver"))
        assertEquals("datetime2(3)", resolver.convertType(type("datetime", 3, 3, -1), "mysql", "sqlserver"))
        assertEquals("decimal(10, 2)", resolver.convertType(type("decimal", 10, 2, -1), "oracle", "sqlserver"))
        assertEquals("nvarchar(10)", resolver.convertType(type("varchar2", 10, -1, 40), "oracle", "sqlserver"))
        assertEquals("datetime2(6)", resolver.convertType(type("timestamp", 6, 6, -1), "postgresql", "sqlserver"))
        assertEquals("uniqueidentifier", resolver.convertType(type("uuid", -1, -1, -1), "postgresql", "sqlserver"))
        assertEquals("nchar(10)", resolver.convertType(type("charbyte", 10, -1, -1), "kingbase", "sqlserver"))
        assertEquals("nvarchar(10)", resolver.convertType(type("varchar", 10, -1, 10), "oceanbase", "sqlserver"))
        assertEquals("decimal(10, 2)", resolver.convertType(type("number", 10, 2, -1), "oceanbase_oracle", "sqlserver"))

        assertEquals("longtext", resolver.convertType(type("nvarchar", -1, -1, -1), "sqlserver", "mysql"))
        assertEquals("varchar(20)", resolver.convertType(type("varchar", 20, -1, 20), "sqlserver", "mysql"))
        assertEquals("datetime(6)", resolver.convertType(type("datetime2", 7, 7, -1), "sqlserver", "mysql"))
        assertEquals("char(36)", resolver.convertType(type("uniqueidentifier", -1, -1, -1), "sqlserver", "mysql"))

        assertEquals("text", resolver.convertType(type("nvarchar", -1, -1, -1), "sqlserver", "postgresql"))
        assertEquals("timestamp(6)", resolver.convertType(type("datetime2", 7, 7, -1), "sqlserver", "postgresql"))
        assertEquals("boolean", resolver.convertType(type("bit", 1, 0, -1), "sqlserver", "postgresql"))

        assertEquals("varchar2(10 char)", resolver.convertType(type("nvarchar", 10, -1, 20), "sqlserver", "oracle"))
        assertEquals("blob", resolver.convertType(type("varbinary", -1, -1, -1), "sqlserver", "oracle"))
        assertEquals("number(10)", resolver.convertType(type("int", 10, 0, -1), "sqlserver", "oracle"))

        assertEquals("varchar(max)", resolver.convertType(type("varchar", -1, -1, -1), "sqlserver", "sqlserver"))
        assertEquals("datetime2(7)", resolver.convertType(type("datetime2", 7, 7, -1), "sqlserver", "sqlserver"))
        assertEquals("nvarchar(50)", resolver.convertType(type("nvarchar", 50, -1, 100), "sqlserver", "sqlserver"))
    }

    @Test
    fun `type mapping validator accepts sqlserver dialects`() {
        val normalized = TypeMappingValidator.normalize(
            mapOf(
                "mysql" to mapOf("sqlserver" to mapOf("varchar" to "nvarchar(\${precision})")),
                "sqlserver" to mapOf("oracle" to mapOf("nvarchar" to "varchar2(\${precision} char)")),
            )
        )
        assertEquals("nvarchar(\${precision})", normalized["mysql"]!!["sqlserver"]!!["varchar"])
        assertEquals(
            "varchar2(\${precision} char)",
            normalized["sqlserver"]!!["oracle"]!!["nvarchar"]
        )
    }

    @Test
    fun `create table generates identity computed default comment and indexes`() {
        val dialect = SqlServerDialect()
        val columns = listOf(
            tableColumn("id", "int", "int", nonNull = true, autoIncrement = true),
            tableColumn(
                "name", "nvarchar", "nvarchar(50)", defaultEl = "('a')", remarks = "名称"
            ),
            tableColumn(
                "full_name", "nvarchar", "nvarchar(100)",
                expr = quote("([name])", dialect), generatedColumnType = GeneratedColumnType.STORED
            ),
        )
        val pk = TableIndex("t", "PK_t", IndexType.PRIMARY, listOf(quote("id", dialect))).apply {
            attrs[TableIndex.SQLSERVER_IS_CLUSTERED] = true
        }
        val uq = TableIndex("t", "UQ_t_name", IndexType.UNIQUE, listOf(quote("name", dialect))).apply {
            attrs[TableIndex.SQLSERVER_IS_CLUSTERED] = false
            attrs[TableIndex.SQLSERVER_IS_UNIQUE_CONSTRAINT] = true
        }
        val idx = TableIndex("t", "IX_t_name", IndexType.NORMAL, listOf(quote("name DESC", dialect))).apply {
            attrs[TableIndex.SQLSERVER_IS_CLUSTERED] = false
            attrs[TableIndex.SQLSERVER_INCLUDED_COLUMNS] = quote("full_name", dialect)
            attrs[TableIndex.COMMON_FILTER_CONDITION] = quote("name is not null", dialect)
        }
        val table = Table(
            schemaName = "dbo",
            tableName = "t",
            tableComment = "表注释",
            columnList = columns,
            primaryKeys = listOf("id"),
            indexList = listOf(pk, uq, idx),
        )
        val sql = SqlServerTableCreateSqlBuilder(generator(table), table).output()

        assertContains(sql, "create table dbo.t (")
        assertContains(sql, "id int identity(1, 1) not null")
        assertContains(sql, "name nvarchar(50) null default ('a')")
        assertContains(sql, "full_name as ((name)) persisted")
        assertContains(sql, "constraint PK_t primary key clustered (id)")
        assertContains(sql, "alter table dbo.t add constraint UQ_t_name unique nonclustered (name);")
        assertContains(
            sql,
            "create index IX_t_name on dbo.t nonclustered (name DESC) include (full_name) where name is not null;"
        )
        assertContains(
            sql,
            "EXEC sys.sp_addextendedproperty @name = N'MS_Description', @value = N'表注释'"
        )
        assertContains(
            sql,
            "EXEC sys.sp_addextendedproperty @name = N'MS_Description', @value = N'名称'"
        )
    }

    @Test
    fun `add and modify column generate sqlserver alter table statements`() {
        val addColumn = tableColumn(
            "remark", "nvarchar", "nvarchar(50)", nonNull = true,
            defaultEl = "('x')", remarks = "备注"
        )
        val addSql = SqlServerColumnAddSqlBuilder(
            generator(Table("dbo", "t", null, emptyList(), emptyList(), emptyList())), addColumn
        ).output()
        assertContains(addSql, "alter table dbo.t add remark nvarchar(50) not null default ('x');")
        assertContains(addSql, "sp_addextendedproperty")
        assertContains(addSql, "@level2name = N'remark'")

        val modifyColumn = tableColumn(
            "remark", "nvarchar", "nvarchar(100)", nonNull = true,
            defaultEl = "('y')", remarks = "新备注"
        )
        val modifySql = SqlServerColumnModifySqlBuilder(
            generator(Table("dbo", "t", null, emptyList(), emptyList(), emptyList())), modifyColumn
        ).output()
        assertContains(modifySql, "DECLARE @df_")
        assertContains(modifySql, "DROP CONSTRAINT ' + QUOTENAME(")
        assertContains(modifySql, "alter table dbo.t alter column remark nvarchar(100) not null;")
        assertContains(modifySql, "alter table dbo.t add default ('y') for remark;")
        assertContains(modifySql, "sp_updateextendedproperty")
    }

    @Test
    fun `mysql bare default values are converted for sqlserver`() {
        val table = Table("dbo", "t", null, emptyList(), emptyList(), emptyList())
        val stringColumn = tableColumn(
            "name", "varchar", "nvarchar(20)", defaultEl = "abc", charOctetLength = 60
        )
        val stringSql = SqlServerColumnAddSqlBuilder(generator(table), stringColumn).output()
        assertContains(stringSql, "add name nvarchar(20) null default N'abc';")

        val dateColumn = tableColumn(
            "created", "datetime", "datetime2(0)", defaultEl = "2024-01-02 03:04:05"
        )
        val dateSql = SqlServerColumnAddSqlBuilder(generator(table), dateColumn).output()
        assertContains(dateSql, "default N'2024-01-02 03:04:05';")
    }

    @Test
    fun `modify computed column rebuilds column`() {
        val column = tableColumn(
            "full_name", "nvarchar", "nvarchar(100)",
            expr = QuoteStr.newQuoteStr("([name])", SqlServerDialect()),
            generatedColumnType = GeneratedColumnType.STORED,
        )
        val sql = SqlServerColumnModifySqlBuilder(
            generator(Table("dbo", "t", null, emptyList(), emptyList(), emptyList())), column
        ).output()
        assertContains(sql, "alter table dbo.t drop column full_name;")
        assertContains(sql, "alter table dbo.t add full_name as ((name)) persisted;")
    }

    @Test
    fun `index create and drop handle constraints and plain indexes`() {
        val fill = Table("dbo", "t", null, emptyList(), emptyList(), emptyList())
        val pk = TableIndex("t", "PK_t", IndexType.PRIMARY, listOf(quote("id"))).apply {
            attrs[TableIndex.SQLSERVER_IS_CLUSTERED] = true
        }
        val normal = TableIndex("t", "IX_t_name", IndexType.NORMAL, listOf(quote("name"))).apply {
            attrs[TableIndex.SQLSERVER_IS_CLUSTERED] = false
        }
        assertContains(
            SqlServerIndexCreateSqlBuilder(generator(fill), pk).output(),
            "alter table dbo.t add constraint PK_t primary key clustered (id);"
        )
        assertEquals(
            "alter table dbo.t drop constraint PK_t;",
            SqlServerIndexDropSqlBuilder(generator(fill), pk).output()
        )
        assertContains(
            SqlServerIndexCreateSqlBuilder(generator(fill), normal).output(),
            "create index IX_t_name on dbo.t nonclustered (name);"
        )
        assertEquals(
            "drop index IX_t_name on dbo.t;",
            SqlServerIndexDropSqlBuilder(generator(fill), normal).output()
        )
    }

    @Test
    fun `insert into identity table emits plain insert and exposes section hooks`() {
        val idColumn = tableColumn("id", "int", "int", nonNull = true, autoIncrement = true)
        val nameColumn = tableColumn("name", "nvarchar", "nvarchar(50)")
        val table = Table("dbo", "t", null, listOf(idColumn, nameColumn), listOf("id"), emptyList())
        val row = TableRow(table).apply {
            put("id", 1)
            put("name", "abc")
        }
        val sqlGenerator = generator(table)
        val option = sqlGenerator.unsafeGenSql(SqlType.INSERT, row)
        val sql = (option as Some).get().sql
        assertEquals(
            "insert into dbo.t(id, name) values (1, N'abc');",
            sql
        )

        // IDENTITY_INSERT 开关作为独立的 0300_insert_prefix / 0320_insert_suffix SqlType 生成
        val prefixOption = sqlGenerator.unsafeGenSql(SqlType.INSERT_PREFIX, null)
        assertEquals(
            "set identity_insert dbo.t on;",
            (prefixOption as Some).get().sql
        )
        val suffixOption = sqlGenerator.unsafeGenSql(SqlType.INSERT_SUFFIX, null)
        assertEquals(
            "set identity_insert dbo.t off;",
            (suffixOption as Some).get().sql
        )

        val plainTable = Table("dbo", "t_plain", null, emptyList(), emptyList(), emptyList())
        val plainGenerator = generator(plainTable)
        assertFalse(plainGenerator.unsafeGenSql(SqlType.INSERT_PREFIX, null) is Some)
        assertFalse(plainGenerator.unsafeGenSql(SqlType.INSERT_SUFFIX, null) is Some)
        val dialect = SqlServerDialect()
        assertEquals(1, dialect.sqlChannelCallbacks(sqlGenerator).size)
        assertTrue(dialect.sqlChannelCallbacks(plainGenerator).isEmpty())
    }

    @Test
    fun `module and sequence ddl are generated`() {
        val table = Table("dbo", "t", null, emptyList(), emptyList(), emptyList())
        val g = generator(table)

        val createProc = g.unsafeGenSql(
            SqlType.ADD_PROCEDURE,
            DbProcedure("p", "CREATE PROCEDURE dbo.p AS BEGIN SELECT 1; END")
        )
        val createSql = (createProc as Some).get().sql
        assertTrue(createSql.startsWith("GO\nCREATE PROCEDURE dbo.p"))
        assertTrue(createSql.endsWith("END;\nGO"))

        val modifyProc = g.unsafeGenSql(
            SqlType.MODIFY_PROCEDURE,
            DbProcedure("p", "CREATE PROCEDURE dbo.p AS BEGIN SELECT 2; END") to
                    DbProcedure("p", "CREATE PROCEDURE dbo.p AS BEGIN SELECT 1; END")
        )
        val modifySql = (modifyProc as Some).get().sql
        assertContains(modifySql, "CREATE OR ALTER PROCEDURE dbo.p")

        val sequenceSource = "CREATE SEQUENCE [seq] AS bigint START WITH 1 INCREMENT BY 1 " +
                "MINVALUE 1 MAXVALUE 100 NO CYCLE CACHE 10"
        val modifySeq = g.unsafeGenSql(
            SqlType.MODIFY_SEQUENCE,
            DbSequence("seq", sequenceSource) to DbSequence("seq", sequenceSource)
        )
        val modifySeqSql = (modifySeq as Some).get().sql
        assertEquals(
            "ALTER SEQUENCE [seq] RESTART WITH 1 INCREMENT BY 1 MINVALUE 1 MAXVALUE 100 NO CYCLE CACHE 10;",
            modifySeqSql
        )
    }

    @Test
    fun `literal escaping uses sqlserver syntax`() {
        val table = Table("dbo", "t", null, emptyList(), emptyList(), emptyList())
        val g = generator(table)

        assertEquals(
            "N'a''b'",
            g.translateEscapeCharsWhenStorage("a'b", TableColumnType("nvarchar", 20, -1, 40))
        )
        assertEquals(
            "0x0a0b",
            g.translateEscapeCharsWhenStorage(byteArrayOf(0x0A, 0x0B), TableColumnType("varbinary", 10, -1, 10))
        )
        assertEquals(
            "1",
            g.translateEscapeCharsWhenStorage(true, TableColumnType("bit", 1, 0, -1))
        )
        assertEquals(
            "'2024-01-02 03:04:05.123'",
            g.translateEscapeCharsWhenStorage(
                Timestamp.valueOf("2024-01-02 03:04:05.123"),
                TableColumnType("datetime2", 3, 3, -1)
            )
        )
        assertEquals(
            "'2024-01-02'",
            g.translateEscapeCharsWhenStorage(
                java.sql.Date.valueOf("2024-01-02"),
                TableColumnType("date", -1, 0, -1)
            )
        )
        assertFalse(g.translateEscapeCharsWhenStorage("abc", TableColumnType("varchar", 10, -1, 10)).startsWith("'"))
    }
}
