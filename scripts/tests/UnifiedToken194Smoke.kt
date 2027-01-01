import com.geverna.data.context.UnifiedTokenBudget as B

fun main() {
    val cases = listOf(
        "normal sum" to (B.sum(100, 200, 300) == 600),
        "empty sum" to (B.sum() == 0),
        "negative component" to (B.sum(-1, 5) == 5),
        "saturating sum" to (B.sum(Int.MAX_VALUE, 1) == Int.MAX_VALUE),
        "remaining" to (B.remaining(8192, 2000, 1000) == 5192),
        "exact fit" to (!B.exceeds(100, 70, 30)),
        "at limit" to B.atLimit(100, 70, 30),
        "over limit" to B.exceeds(100, 71, 30),
        "under limit" to (!B.atLimit(100, 69, 30)),
        "overflow detection" to B.exceeds(Int.MAX_VALUE, Int.MAX_VALUE, 1),
        "negative remaining saturation" to (B.remaining(1, Int.MAX_VALUE, Int.MAX_VALUE) == Int.MIN_VALUE),
        "warning threshold" to B.nearLimit(100, 65, 20),
        "below warning" to (!B.nearLimit(100, 64, 20)),
        "unknown capacity" to (!B.nearLimit(0, 100, 100)),
        "large warning" to B.nearLimit(Int.MAX_VALUE, Int.MAX_VALUE, 1),
        "usage adjustment" to (B.usageAdjustment(110, 100, 20) == 30),
        "negative adjustment" to (B.usageAdjustment(80, 100, 5) == -15),
        "adjustment saturation" to (B.usageAdjustment(Int.MAX_VALUE, 0, Int.MAX_VALUE) == Int.MAX_VALUE)
    )
    cases.forEach { (name, passed) -> check(passed) { name }; println("PASS: $name") }
    println("${cases.size}/${cases.size} PASS")
}
