package com.geverna.data.context

/** Shared arithmetic for estimated request budgets. Estimates are not provider usage. */
object UnifiedTokenBudget {
    fun sum(vararg counts: Int): Int = counts.fold(0L) { total, count ->
        (total + count.coerceAtLeast(0)).coerceAtMost(Int.MAX_VALUE.toLong())
    }.toInt()

    fun remaining(limit: Int, vararg counts: Int): Int =
        (limit.toLong() - counts.sumOf { it.coerceAtLeast(0).toLong() })
            .coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt()

    fun exceeds(limit: Int, vararg counts: Int): Boolean = remaining(limit, *counts) < 0

    fun atLimit(limit: Int, vararg counts: Int): Boolean = remaining(limit, *counts) <= 0

    fun nearLimit(limit: Int, input: Int, reserve: Int): Boolean =
        limit > 0 && (input.coerceAtLeast(0).toLong() + reserve.coerceAtLeast(0)) * 100 >= limit.toLong() * 85

    fun usageAdjustment(input: Int, estimate: Int, output: Int): Int =
        (input.toLong() - estimate + output).coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt()
}
