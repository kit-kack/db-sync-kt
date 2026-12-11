package com.kit.dbsync.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class NormalizeDefinitionTest {

    @Test
    fun `crlf cr and tab are folded to single spaces`() {
        assertEquals("a b c d", normalizeDefinition("a\r\nb\rc\td"))
    }

    @Test
    fun `bom is removed`() {
        assertEquals("a", normalizeDefinition("\uFEFFa"))
    }

    @Test
    fun `leading trailing and inner whitespace are collapsed`() {
        assertEquals("BEGIN declare x number; END", normalizeDefinition("  BEGIN   declare\t x   number; END  "))
    }

    @Test
    fun `blank lines are removed`() {
        assertEquals("a b", normalizeDefinition("a\n   \n\n\tb\n"))
    }

    @Test
    fun `multi line and single line definitions are equal`() {
        assertEquals(
            normalizeDefinition("BEGIN\n  RETURN 1;\nEND"),
            normalizeDefinition("BEGIN RETURN 1; END")
        )
    }

    @Test
    fun `empty text stays empty`() {
        assertEquals("", normalizeDefinition(""))
        assertEquals("", normalizeDefinition("  \n  "))
    }

    @Test
    fun `definer clause with backticks is ignored`() {
        assertEquals(
            normalizeDefinition("CREATE DEFINER=`root`@`%` FUNCTION f() RETURN INT BEGIN RETURN 1; END"),
            normalizeDefinition("CREATE DEFINER=`dev`@`localhost` FUNCTION f() RETURN INT BEGIN RETURN 1; END")
        )
    }

    @Test
    fun `definer clause with bare user host is ignored`() {
        assertEquals(
            normalizeDefinition("CREATE DEFINER=app@10.0.0.1 TRIGGER t BEFORE INSERT ON x FOR EACH ROW SET @a=1"),
            normalizeDefinition("CREATE TRIGGER t BEFORE INSERT ON x FOR EACH ROW SET @a=1")
        )
    }

    @Test
    fun `stripDefinerClause removes the clause with its leading whitespace only`() {
        val text = "CREATE\n  DEFINER='u'@'h'\n  VIEW v AS SELECT  1"
        assertEquals("CREATE\n  VIEW v AS SELECT  1", stripDefinerClause(text))
        assertEquals("CREATE PROCEDURE p()", stripDefinerClause("CREATE DEFINER=`a`@`%` PROCEDURE p()"))
        assertEquals("CREATE TRIGGER t", stripDefinerClause("CREATE DEFINER=a@b TRIGGER t"))
    }

    @Test
    fun `different bodies still differ after normalization`() {
        assertTrue(normalizeDefinition("BEGIN RETURN 1; END") != normalizeDefinition("BEGIN RETURN 2; END"))
    }
}
