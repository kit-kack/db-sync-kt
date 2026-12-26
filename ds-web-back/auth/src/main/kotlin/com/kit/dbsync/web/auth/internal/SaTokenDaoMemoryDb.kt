package com.kit.dbsync.web.auth.internal

import cn.dev33.satoken.SaManager
import cn.dev33.satoken.dao.SaTokenDao
import cn.dev33.satoken.dao.auto.SaTokenDaoByStringFollowObject
import cn.dev33.satoken.util.SaFoxUtil
import com.kit.dbsync.web.auth.model.Session
import com.kit.dbsync.web.auth.model.SessionMapper
import org.springframework.dao.DuplicateKeyException
import org.springframework.stereotype.Component
import java.util.concurrent.ConcurrentHashMap

/**
 * Sa-Token 会话存储：优先读写 JVM 内存，内存不存在时回退查询数据库会话表。
 */
@Component
class SaTokenDaoMemoryDb(
    private val sessionMapper: SessionMapper,
) : SaTokenDaoByStringFollowObject {

    private val memory = ConcurrentHashMap<String, MemoryEntry>()
    private val serializer get() = SaManager.getSaSerializerTemplate()

    private data class MemoryEntry(val value: Any?, val expireAt: Long?)
    private data class DbEntry(val value: String?, val expireAt: Long?)

    override fun getObject(key: String): Any? {
        loadMemoryEntry(key)?.let { return it.value }
        val dbEntry = loadDbEntry(key) ?: return null
        val value = deserialize(dbEntry.value)
        memory[key] = MemoryEntry(value, dbEntry.expireAt)
        return value
    }

    @Suppress("UNCHECKED_CAST")
    override fun <T> getObject(key: String, classType: Class<T>): T {
        val memoryEntry = loadMemoryEntry(key)
        if (memoryEntry != null) {
            return memoryEntry.value?.let(classType::cast) ?: (null as T)
        }
        val dbEntry = loadDbEntry(key) ?: return null as T
        @Suppress("UNCHECKED_CAST")
        val value = deserialize(dbEntry.value, classType) as T
        memory[key] = MemoryEntry(value, dbEntry.expireAt)
        return value
    }

    override fun setObject(key: String, value: Any?, timeout: Long) {
        if (timeout == 0L || timeout <= SaTokenDao.NOT_VALUE_EXPIRE) {
            return
        }
        val expireAt = expireAtOf(timeout)
        saveRow(key, serializer.objectToString(value), expireAt)
        memory[key] = MemoryEntry(value, expireAt)
    }

    override fun updateObject(key: String, value: Any?) {
        val existing = loadEntry(key) ?: return
        val expireAt = existing.expireAt
        saveRow(key, serializer.objectToString(value), expireAt)
        memory[key] = MemoryEntry(value, expireAt)
    }

    override fun deleteObject(key: String) {
        sessionMapper.deleteById(key)
        memory.remove(key)
    }

    override fun getObjectTimeout(key: String): Long {
        val now = System.currentTimeMillis()
        val memoryEntry = loadMemoryEntry(key)
        if (memoryEntry != null) {
            return timeoutOf(memoryEntry.expireAt, now)
        }
        val dbEntry = loadDbEntry(key) ?: return SaTokenDao.NOT_VALUE_EXPIRE
        return timeoutOf(dbEntry.expireAt, now)
    }

    override fun updateObjectTimeout(key: String, timeout: Long) {
        val expireAt = expireAtOf(timeout)
        val memoryEntry = loadMemoryEntry(key)
        if (memoryEntry != null) {
            memory[key] = memoryEntry.copy(expireAt = expireAt)
            saveRow(key, serializer.objectToString(memoryEntry.value), expireAt)
            return
        }
        val dbEntry = loadDbEntry(key) ?: return
        saveRow(key, dbEntry.value, expireAt)
    }

    override fun searchData(
        prefix: String?,
        keyword: String?,
        start: Int,
        size: Int,
        sortType: Boolean,
    ): List<String> {
        val now = System.currentTimeMillis()
        val keys = LinkedHashSet<String>()
        memory.entries.forEach { (key, entry) ->
            if (entry.expireAt == null || entry.expireAt > now) {
                keys.add(key)
            } else {
                memory.remove(key, entry)
            }
        }
        sessionMapper.selectAll().forEach { session ->
            val key = session.sessionKey ?: return@forEach
            val expireAt = session.expireAt
            if (expireAt == null || expireAt > now) {
                keys.add(key)
            } else {
                sessionMapper.deleteById(key)
            }
        }
        return SaFoxUtil.searchList(keys.toList(), prefix, keyword, start, size, sortType)
    }

    private fun loadEntry(key: String): MemoryEntry? {
        loadMemoryEntry(key)?.let { return it }
        val dbEntry = loadDbEntry(key) ?: return null
        val value = deserialize(dbEntry.value)
        val entry = MemoryEntry(value, dbEntry.expireAt)
        memory[key] = entry
        return entry
    }

    private fun loadMemoryEntry(key: String): MemoryEntry? {
        val entry = memory[key] ?: return null
        if (entry.expireAt != null && entry.expireAt <= System.currentTimeMillis()) {
            memory.remove(key, entry)
            return null
        }
        return entry
    }

    private fun loadDbEntry(key: String): DbEntry? {
        val session = sessionMapper.selectOneById(key) ?: return null
        val expireAt = session.expireAt
        if (expireAt != null && expireAt <= System.currentTimeMillis()) {
            sessionMapper.deleteById(key)
            return null
        }
        return DbEntry(session.sessionValue, expireAt)
    }

    private fun saveRow(key: String, value: String?, expireAt: Long?) {
        val session = Session().apply {
            this.sessionKey = key
            this.sessionValue = value
            this.expireAt = expireAt
        }
        if (sessionMapper.update(session, false) > 0) {
            return
        }
        try {
            sessionMapper.insert(session)
        } catch (_: DuplicateKeyException) {
            sessionMapper.update(session, false)
        }
    }

    private fun deserialize(value: String?, classType: Class<*>? = null): Any? {
        if (value == null) {
            return null
        }
        return if (classType != null) {
            serializer.stringToObject(value, classType)
        } else {
            serializer.stringToObject(value)
        }
    }

    private fun expireAtOf(timeout: Long): Long? {
        return if (timeout == SaTokenDao.NEVER_EXPIRE) {
            null
        } else {
            System.currentTimeMillis() + timeout * 1000
        }
    }

    private fun timeoutOf(expireAt: Long?, now: Long): Long {
        if (expireAt == null) {
            return SaTokenDao.NEVER_EXPIRE
        }
        val remaining = (expireAt - now) / 1000
        return if (remaining < 0) SaTokenDao.NOT_VALUE_EXPIRE else remaining
    }
}
