// Created by kitkack on 2026/7/19.
package com.kit.dbsync.core.utils

import com.kit.dbsync.core.model.TableColumnType
import org.springframework.expression.Expression
import org.springframework.expression.EvaluationContext
import org.springframework.expression.ExpressionParser
import org.springframework.expression.spel.standard.SpelExpressionParser
import org.springframework.expression.spel.support.SimpleEvaluationContext
import java.util.regex.Pattern


/**
 * 动态类型示例: DECIMAL(${size_precision}, ${scale})
 */
class EmbedSpElPayload(val str: String,val parser: ExpressionParser = DEFAULT_PARSER) {
    companion object {
        val DEFAULT_PARSER = SpelExpressionParser()

        /**
         * 受限求值上下文：仅允许读取根对象属性与使用运算符/字面量，
         * 禁止类型引用、构造器、Bean 引用与方法调用，避免配置表达式执行任意代码。
         */
        private val SAFE_EVALUATION_CONTEXT: EvaluationContext by lazy {
            SimpleEvaluationContext.forReadOnlyDataBinding().build()
        }
    }

    private val pureTextOrElList by lazy {
        splitSpELExpr(str,parser)
    }

    fun ensureType(columnType: TableColumnType): String {
        return resolve(columnType)
    }

    fun resolve(context: Any): String {
        return pureTextOrElList.joinToString("") {
            when (it) {
                is String -> it
                is Expression -> it.getValue(SAFE_EVALUATION_CONTEXT, context).toString()
                else -> throw IllegalArgumentException("unsupported expr type: $it")
            }
        }
    }
}


private val typeStrPattern = Pattern.compile("\\$\\{([^}]*)}|([^$]+)|\\$")

/**
 * 解析格式示例： DECIMAL(${size_precision}, ${scale})
 */
private fun splitSpELExpr(str: String, parser: ExpressionParser): List<Any> {
    val list = mutableListOf<Any>()

    val matcher = typeStrPattern.matcher(str)
    while (matcher.find()) {
        var group = matcher.group(1)
        if (group != null) {
            // spel expression
            val condition = parser.parseExpression(group)
            list.add(condition)
            continue
        }
        group = matcher.group(2)
        if (group != null) {
            // pure text
            list.add(group)
        }
    }

    return list
}
