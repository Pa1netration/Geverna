import com.geverna.data.context.messagesThroughBranchTurn
import com.geverna.data.database.entity.MessageV2

fun main() {
    fun user(id: Int) = MessageV2(id = id, content = "question", platformType = null)
    fun reply(id: Int, link: Int) = MessageV2(id = id, content = "answer", platformType = "model", linkedMessageId = link)
    val rows = listOf(user(1), reply(2, 1), user(3), reply(4, 3), user(5), reply(6, 5), reply(7, 1))
    fun selected(id: Int) = messagesThroughBranchTurn(rows, id).map { it.id }
    check(selected(1) == listOf(1, 2, 7))
    check(selected(3) == listOf(1, 2, 3, 4, 7))
    check(selected(5) == rows.map { it.id })
    check(runCatching { selected(2) }.isFailure)
    check(runCatching { selected(0) }.isFailure)
    check(runCatching { selected(99) }.isFailure)
    check(runCatching { messagesThroughBranchTurn(emptyList(), 1) }.isFailure)
    check(messagesThroughBranchTurn(rows.reversed(), 1).map { it.id } == listOf(1, 2, 7))
    check(messagesThroughBranchTurn(listOf(user(1), reply(2, 0), user(3), reply(4, 0)), 1).map { it.id } == listOf(1, 2))
    check(rows.size == 7)
    println("10 branch selection checks passed")
}
