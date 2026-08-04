package com.kit.dbsync.core.dialect.postgresql.utils

import com.kit.kitool.common.syntax.SyntaxTokenizer
import java.io.IOException
import java.io.StringReader

/**
 * PG显式类型移除工具类
 */
object PgExplicitTypeRemover {
    class ObjectContainer(var property: String, val value: String = "") {
        var children: MutableList<ObjectContainer> = mutableListOf()

        companion object {
            val SPACE = ObjectContainer("plain", " ")
        }
    }

    fun removeExplicitType(sql: String): String {
        val tz = SyntaxTokenizer(StringReader(sql))
        var root = ObjectContainer("root")
        resolve(root, -1, tz)
        root = optimize(root,null)!!
        root.property = "root"
        return format(root)
    }

    private fun format(node: ObjectContainer): String {
        if ("plain" == node.property) {
            return node.value
        }
        // bracket
        val str: String = node.children.joinToString("") {
            this.format(it)
        }
        if ("root" == node.property) {
            return str
        }
        return "($str)"
    }

    private fun optimize(node: ObjectContainer, parent: ObjectContainer?): ObjectContainer? {
        if ("type" == node.property) {
            // 判断结尾是否包含空格
            if (node.value.endsWith(" ")) {
                return ObjectContainer.SPACE
            }
            return null
        }
        if ("bracket" == node.property || "root" == node.property) {
            // 遍历子节点

            val newChildrenList: List<ObjectContainer> = node.children.mapNotNull {
                optimize(it,node)
            }

            val size = newChildrenList.size
            if (size == 0) {
                // 无子节点且父节点只有当前节点的情况下，移除当前节点
                if(parent != null && parent.children.size == 1){
                    return null
                }
            }
            if (size == 1) {
                val nestedChild: ObjectContainer = newChildrenList[0]
                if ("bracket" == nestedChild.property) {
                    // 双层括号，直接使用内部括号
                    return nestedChild
                }
            }
            node.children = newChildrenList.toMutableList()
        }
        return node
    }

    private fun addNewPlainIfNotEmpty(sb: StringBuilder, parent: ObjectContainer) {
        if (sb.isNotEmpty()) {
            val plain = ObjectContainer("plain", sb.toString())
            parent.children.add(plain)
            sb.setLength(0)
        }
    }

    @Throws(IOException::class)
    private fun resolve(parent: ObjectContainer, end: Int, tz: SyntaxTokenizer) {
        val sb = StringBuilder()
        while (tz.hasNext()) {
            val ch = tz.next()
            val ph = tz.peek()
            if (ch == end || ch == -1) {
                break
            }
            if (ch == '('.code) {
                addNewPlainIfNotEmpty(sb, parent)
                val bracket = ObjectContainer("bracket")
                resolve(bracket, ')'.code, tz)
                parent.children.add(bracket)
                continue
            }
            if (ch == ':'.code && ph == ':'.code) {
                tz.next()
                addNewPlainIfNotEmpty(sb, parent)
                val type = ObjectContainer("type", resolveTypeCast(tz))
                parent.children.add(type)
                continue
                // resolve type
            }
            sb.append(ch.toChar())
            // plain text
        }
        addNewPlainIfNotEmpty(sb, parent)
    }

    @Throws(IOException::class)
    private fun resolveTypeCast(tz: SyntaxTokenizer): String {
        val sb = StringBuilder()
        var bracket = 0
        while (tz.hasNext()) {
            val ch = tz.next()
            if (ch == -1) {
                break
            }

            if (Character.isLetterOrDigit(ch) || Character.isWhitespace(ch) || ch == '_'.code || ch == '.'.code) {
                sb.append(ch.toChar())
                continue
            }
            if (ch == '('.code) {
                bracket++
                sb.append(ch.toChar())
                continue
            }
            if (ch == ')'.code) {
                bracket--
                if (bracket >= 0) {
                    sb.append(ch.toChar())
                    continue
                }
            }
            tz.putBack()
            break
        }
        return sb.toString()
    }

}