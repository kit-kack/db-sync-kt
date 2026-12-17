package com.kit.dbsync.core.gen.structure

import com.kit.dbsync.core.dialect.Dialect
import com.kit.dbsync.core.dialect.DialectConstants
import com.kit.dbsync.core.dialect.mysql.MySqlDialect
import com.kit.dbsync.core.dialect.mysql.sql.MysqlIndexCreateSqlBuilder
import com.kit.dbsync.core.dialect.mysql.sql.MysqlTableCreateSqlBuilder
import com.kit.dbsync.core.dialect.oracle.OracleDialect
import com.kit.dbsync.core.dialect.oracle.sql.OracleIndexCreateSqlBuilder
import com.kit.dbsync.core.model.IndexType
import com.kit.dbsync.core.model.Table
import com.kit.dbsync.core.model.TableColumn
import com.kit.dbsync.core.model.TableColumnType
import com.kit.dbsync.core.model.TableIndex
import com.kit.dbsync.core.model.type.QuoteStr
import com.kit.dbsync.core.result.SqlGenerator
import com.kit.dbsync.core.result.SqlOutputStyle
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CrossDialectIndexAttrTest {

    private fun cols(vararg names: String) =
        names.map { QuoteStr(it.chars().toArray()) }

    private fun oraclePkWithSuffix(): TableIndex {
        val index = TableIndex("EMMS_PROJECT_FOLDER", "PK_EMMS_PROJECT_FOLDER", IndexType.PRIMARY, cols("ID"))
        index.attrs[TableIndex.ORACLE_SUFFIX_PARAMS] = QuoteStr("TABLESPACE TBS".chars().toArray())
        index.attrs[TableIndex.COMMON_IS_GENERATED] = true
        return index
    }

    private fun mysqlPk(): TableIndex =
        TableIndex("emms_project_folder", "PRIMARY", IndexType.PRIMARY, cols("ID"))

    @Test
    fun `oracle private index attrs do not cause diff against mysql pk`() {
        val dev = oraclePkWithSuffix()
        val test = mysqlPk()
        // 不指定可比较属性时，来源方言私有属性会造成误判
        assertTrue(dev.isDiff(test, ignoreColumnCase = true))

        val comparableKeys = OracleDialect().supportedIndexAttrs.map { it.key }.toSet()
            .intersect(MySqlDialect().supportedIndexAttrs.map { it.key }.toSet())
        assertFalse(dev.isDiff(test, ignoreColumnCase = true, comparableAttrKeys = comparableKeys))
    }

    @Test
    fun `common index attr difference is still detected across dialects`() {
        val dev = mysqlPk().apply { attrs[TableIndex.COMMON_HAS_EXPRESSION] = true }
        val test = mysqlPk()
        val comparableKeys = OracleDialect().supportedIndexAttrs.map { it.key }.toSet()
            .intersect(MySqlDialect().supportedIndexAttrs.map { it.key }.toSet())
        assertTrue(dev.isDiff(test, ignoreColumnCase = true, comparableAttrKeys = comparableKeys))
    }

    @Test
    fun `mysql index builder ignores oracle suffix attrs`() {
        val index = oraclePkWithSuffix()
        val table = Table(
            schemaName = null,
            tableName = "EMMS_PROJECT_FOLDER",
            tableComment = null,
            columnList = emptyList(),
            primaryKeys = listOf("ID"),
            indexList = listOf(index),
        )
        val generator = mysqlGenerator(table, OracleDialect())
        val sql = MysqlIndexCreateSqlBuilder(generator, index).output()
        assertEquals(
            "-- 索引部分属性在目标dialect不支持，原始为: alter table EMMS_PROJECT_FOLDER add constraint PK_EMMS_PROJECT_FOLDER primary key(ID);\n" +
                    "alter table EMMS_PROJECT_FOLDER add primary key (ID);",
            sql,
        )
    }

    @Test
    fun `supported index attrs do not generate comment`() {
        val index = TableIndex("emms_project_folder", "IDX_NAME", IndexType.NORMAL, cols("NAME"))
        index.attrs[TableIndex.MYSQL_IS_PREFIX] = true
        val generator = mysqlGenerator(
            Table(null, "emms_project_folder", null, emptyList(), emptyList(), listOf(index))
        )
        val sql = MysqlIndexCreateSqlBuilder(generator, index).output()
        assertFalse(sql.contains("目标dialect不支持"))
        assertContains(sql, "create index")
    }

    @Test
    fun `mysql table create keeps comment for unsupported source index attrs`() {
        val index = oraclePkWithSuffix()
        val idColumn = TableColumn(
            tableName = "EMMS_PROJECT_FOLDER",
            columnName = "ID",
            columnType = TableColumnType("NUMBER", 10, 0, -1).apply {
                lowerHumanReadableType = "bigint"
            },
            nonNull = true,
            defaultEl = null,
            remarks = null,
            expr = null,
            isAutoIncrement = false,
        )
        val table = Table(
            schemaName = null,
            tableName = "EMMS_PROJECT_FOLDER",
            tableComment = null,
            columnList = listOf(idColumn),
            primaryKeys = listOf("ID"),
            indexList = listOf(index),
        )
        val sql = MysqlTableCreateSqlBuilder(mysqlGenerator(table, OracleDialect()), table).output()
        assertContains(sql, "create table")
        assertContains(
            sql,
            "-- 索引部分属性在目标dialect不支持，原始为: alter table EMMS_PROJECT_FOLDER add constraint PK_EMMS_PROJECT_FOLDER primary key(ID);"
        )
    }

    @Test
    fun `oracle index builder comments mysql private attrs ignored`() {
        val index = TableIndex("emms_project_folder", "IDX_NAME", IndexType.NORMAL, cols("NAME"))
        index.attrs[TableIndex.MYSQL_IS_PREFIX] = true
        val generator = SqlGenerator(
            table = Table(null, "emms_project_folder", null, emptyList(), emptyList(), listOf(index)),
            dialectInstance = OracleDialect(),
            style = { it },
            transformIfIsKeyword = { it },
            isIncludeSchema = false,
            sqlOutputStyle = SqlOutputStyle.LOWERCASE,
            sourceSqlGenerator = SqlGenerator(
                table = Table(null, "emms_project_folder", null, emptyList(), emptyList(), listOf(index)),
                dialectInstance = MySqlDialect(),
                style = { it },
                transformIfIsKeyword = { it },
                isIncludeSchema = false,
                sqlOutputStyle = SqlOutputStyle.LOWERCASE,
            ),
        )
        val sql = OracleIndexCreateSqlBuilder(generator, index).output()
        assertContains(
            sql,
            "-- 索引部分属性在目标dialect不支持，原始为: create index IDX_NAME on emms_project_folder (NAME);"
        )
        assertContains(sql, "create index")
    }

    @Test
    fun `unsupported index type is still rejected`() {
        val bitmap = TableIndex(
            "t",
            "idx_bitmap",
            IndexType(keyword = "BITMAP", supportDialect = listOf(DialectConstants.ORACLE)),
            cols("a"),
        )
        assertFailsWith<IllegalStateException> {
            bitmap.checkTypeSupport(DialectConstants.MYSQL)
        }
    }

    private fun mysqlGenerator(table: Table, sourceDialect: Dialect = MySqlDialect()) = SqlGenerator(
        table = table,
        dialectInstance = MySqlDialect(),
        style = { it },
        transformIfIsKeyword = { it },
        isIncludeSchema = false,
        sqlOutputStyle = SqlOutputStyle.LOWERCASE,
        sourceSqlGenerator = SqlGenerator(
            table = table,
            dialectInstance = sourceDialect,
            style = { it },
            transformIfIsKeyword = { it },
            isIncludeSchema = false,
            sqlOutputStyle = SqlOutputStyle.LOWERCASE,
        ),
    )
}
