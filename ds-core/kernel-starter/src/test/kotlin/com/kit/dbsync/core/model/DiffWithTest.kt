package com.kit.dbsync.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DiffWithTest {

    @Test
    fun `procedure whitespace only difference is not a diff`() {
        val a = DbProcedure("p", "BEGIN\n  RETURN 1;\nEND")
        val b = DbProcedure("p", "BEGIN RETURN 1; END")
        assertTrue(a.diffWith(b).isEmpty())
        assertFalse(a.isDiff(b))
    }

    @Test
    fun `procedure definition change is reported`() {
        val a = DbProcedure("p", "BEGIN RETURN 1; END")
        val b = DbProcedure("p", "BEGIN RETURN 2; END")
        assertEquals(listOf("definition changed"), a.diffWith(b))
    }

    @Test
    fun `comment change is reported as old to new`() {
        val a = DbProcedure("p", "x", "新备注")
        val b = DbProcedure("p", "x", "旧备注")
        assertEquals(listOf("comment: 旧备注 → 新备注"), a.diffWith(b))
    }

    @Test
    fun `function definer difference is ignored`() {
        val a = DbFunction("f", "CREATE DEFINER=`a`@`%` FUNCTION f() RETURNS INT RETURN 1")
        val b = DbFunction("f", "CREATE DEFINER=`b`@`%` FUNCTION f() RETURNS INT RETURN 1")
        assertTrue(a.diffWith(b).isEmpty())
    }

    @Test
    fun `view definition change is reported`() {
        val a = DbView("v", "CREATE VIEW v AS SELECT 1")
        val b = DbView("v", "CREATE VIEW v AS SELECT 2")
        assertEquals(listOf("definition changed"), a.diffWith(b))
    }

    @Test
    fun `sequence source change is reported`() {
        val a = DbSequence("s", "CREATE SEQUENCE s START WITH 2")
        val b = DbSequence("s", "CREATE SEQUENCE s START WITH 1")
        assertEquals(listOf("definition changed"), a.diffWith(b))
    }

    @Test
    fun `trigger event and definition changes are both reported`() {
        val a = TableTrigger("t", "trg", "BEFORE INSERT", "CREATE TRIGGER trg BEFORE INSERT ON t BEGIN SET @a=1; END")
        val b = TableTrigger("t", "trg", "AFTER INSERT", "CREATE TRIGGER trg AFTER INSERT ON t BEGIN SET @b=1; END")
        assertEquals(listOf("event: AFTER INSERT → BEFORE INSERT", "definition changed"), a.diffWith(b))
    }

    @Test
    fun `attrs difference is reported`() {
        val a = DbProcedure("p", "x")
        val b = DbProcedure("p", "x")
        a.attrs.attrs["k"] = "v"
        assertEquals(listOf("attrs changed"), a.diffWith(b))
    }

}
