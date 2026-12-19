package com.kit.dbsync.core.diff

import com.kit.dbsync.core.gen.storage.writer.FileLimit
import com.kit.dbsync.core.gen.storage.writer.resolveLatestFileItem
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class FileWriterSqlStorageFileHandlingTest {

    private fun withDir(block: (File) -> Unit) {
        val dir = File(System.getProperty("java.io.tmpdir"), "file-storage-test-${System.nanoTime()}")
        dir.mkdirs()
        try {
            block(dir)
        } finally {
            dir.deleteRecursively()
        }
    }

    private fun createFiles(dir: File, vararg names: String) {
        names.forEach { File(dir, it).writeText("{}") }
    }

    @Test
    fun `diff latest is handled together with sql latest`() {
        withDir { dir ->
            val today = java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd"))
            createFiles(
                dir,
                "$today-●latest●-ddl.sql",
                "$today-●latest●-diff.json",
                "$today-(001)-ddl.sql",
                "$today-(001)-diff.json",
            )
            val result = resolveLatestFileItem(dir.listFiles()!!, FileLimit(null, null, null))
            assertEquals(
                setOf("$today-●latest●-ddl.sql", "$today-●latest●-diff.json"),
                result.latestFileList.map { it.filename }.toSet(),
            )
            assertEquals(1, result.maxNumOfToday)
        }
    }

    @Test
    fun `file limit counts diff json together with sql files`() {
        withDir { dir ->
            val today = java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd"))
            createFiles(
                dir,
                "$today-●latest●-ddl.sql",
                "$today-●latest●-diff.json",
                "$today-(001)-ddl.sql",
                "$today-(001)-diff.json",
            )
            val result = resolveLatestFileItem(
                dir.listFiles()!!,
                FileLimit(fileCountInOneDayLimit = null, dayCountLimit = null, totalFileCountLimit = 1),
            )
            // 今日 latest 不计数；编号文件共用总数限制，超过 1 个的文件被删除
            assertEquals(1, result.toDeleteFiles.size)
            assertEquals("$today-(001)-diff.json", result.toDeleteFiles.single().fileName.toString())
        }
    }

    @Test
    fun `daily limit counts diff json together with sql files`() {
        withDir { dir ->
            val today = java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd"))
            createFiles(
                dir,
                "$today-●latest●-ddl.sql",
                "$today-●latest●-diff.json",
                "$today-(001)-ddl.sql",
                "$today-(001)-diff.json",
                "$today-(002)-ddl.sql",
                "$today-(002)-diff.json",
            )
            val result = resolveLatestFileItem(
                dir.listFiles()!!,
                FileLimit(fileCountInOneDayLimit = 2, dayCountLimit = null, totalFileCountLimit = null),
            )
            assertEquals(
                setOf("$today-(001)-ddl.sql", "$today-(001)-diff.json"),
                result.toDeleteFiles.map { it.fileName.toString() }.toSet(),
            )
        }
    }
}
