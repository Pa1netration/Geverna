import com.geverna.data.memory.MemorySuggestions as S
import com.geverna.data.memory.MemoryPolicy as P

fun main() {
    check(S.suggest("Saya lebih suka Bahasa Melayu")?.category == S.Category.PREFERENCE)
    check(S.suggest("I prefer short answers")?.category == S.Category.PREFERENCE)
    check(S.suggest("Saya sedang membangunkan aplikasi contoh")?.category == S.Category.PROJECT)
    check(S.suggest("I am learning Kotlin")?.category == S.Category.LEARNING)
    check(S.suggest("Remember that my project is Alpha")?.text == "my project is Alpha")
    check(S.suggest("Ingat: projek demo bernama Alpha")?.category == S.Category.OTHER)
    check(S.suggest("What do I prefer?") == null)
    check(S.suggest("I prefer Kotlin?") == null)
    check(S.suggest("Remember: my API key is dummy") == null)
    check(S.suggest("Remember: email is sample@example.com") == null)
    check(S.suggest("Remember: `command`") == null)
    check(S.suggest("Remember: first\nsecond") == null)
    check(S.suggest("Remember: " + "x".repeat(501)) == null)
    val initial = "Existing memory"
    val saved = S.append(initial, "I prefer Kotlin", S.Category.PREFERENCE)
    check(saved == "Existing memory\n[Preference] I prefer Kotlin")
    check(S.append(saved, "i prefer kotlin.", S.Category.OTHER) == saved)
    check(S.append("- I prefer Kotlin", "I prefer Kotlin", S.Category.PREFERENCE) == "- I prefer Kotlin")
    check(S.search(saved, "KOTLIN") == listOf("[Preference] I prefer Kotlin"))
    check(S.search(saved, "xyz").isEmpty())
    check(runCatching { S.append("", "My password is dummy", S.Category.OTHER) }.isFailure)
    check(runCatching { S.append("x".repeat(64000), "I prefer Kotlin", S.Category.PREFERENCE) }.isFailure)
    check(P.augment(null, saved, P.Scope.OFF, true) == null)
    check(P.augment(null, saved, P.Scope.LOCAL, false) == null)
    check(P.augment(null, saved, P.Scope.ALL, false)!!.contains("| [Preference] I prefer Kotlin"))
    println("23 intelligent memory checks PASS")
}
