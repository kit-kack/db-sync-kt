package com.kit.dbsync.core.utils

import org.jgrapht.Graph


/**
 * 依赖图查找，从source是否可以到达target
 */
fun <V, E> Graph<V, E>.isReachable(source: V, target: V): Boolean {
    if (!this.containsVertex(source) || !this.containsVertex(target)) {
        return false
    }
    if (source == target) {
        return true
    }
    val edges = this.outgoingEdgesOf(source)
    if (edges.isNullOrEmpty()) {
        return false
    }
    for (edge in edges) {
        val next = this.getEdgeTarget(edge)
        if (this.isReachable(next, target)) {
            return true
        }
    }
    return false
}

/**
 * 遍历所有入度顶点，递归调用block
 */
fun <V, E> Graph<V, E>.traverseAllIncomingVertex(
    target: V,
    visitedVertexSet: MutableSet<V> = mutableSetOf(),
    block: (vertex: V, edge: E) -> Unit
) {
    if (!this.containsVertex(target)) {
        return
    }
    val incomingEdges = this.incomingEdgesOf(target)
    if (incomingEdges.isNullOrEmpty()) {
        return
    }
    for (edge in incomingEdges) {
        val prev = this.getEdgeSource(edge)
        if (prev in visitedVertexSet) {
            continue
        }
        block(prev, edge)
        visitedVertexSet.add(prev)

        this.traverseAllIncomingVertex(prev, visitedVertexSet, block)
    }
}