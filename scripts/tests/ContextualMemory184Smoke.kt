import com.geverna.data.memory.MemoryRetrieval as R
import com.geverna.data.memory.MemoryPolicy as P

fun main() {
    val notes = "[Project] Projek Alpha menggunakan Kotlin\n[Learning] Saya belajar astronomi\n[Preference] Saya lebih suka Bahasa Melayu"
    val selected = R.select(notes, "Apakah bahasa pengaturcaraan projek Alpha?", 256)
    check(selected.notes.startsWith("[Project]"))
    check(!selected.notes.contains("astronomi"))
    check(selected.notes.contains("Bahasa Melayu"))
    check(selected.estimatedTokens == R.estimate(P.augment(null, selected.notes, P.Scope.ALL, true)!!))
    check(R.select(notes, "Apakah latar belakang saya?", 512).selected == 3)
    check(R.select(notes, "What do you know about me?", 512).selected == 3)
    check(R.select(notes, "Alpha", 0).selected == 0)
    check(R.select(notes, "Alpha", 20).estimatedTokens == 0)
    check(R.select("Alpha\nAlpha", "Alpha", 512).total == 1)
    check(R.select("Belajar astronomi", "Kotlin", 512).selected == 0)
    check(R.select("Alpha " + "x".repeat(2000) + "\nAlpha pendek", "Alpha", 256).notes == "Alpha pendek")
    check(R.budget(null, 0, 0, 0, 0, false) == 0)
    check(R.budget(1024, 0, 20, 256, 0, true) == 256)
    check(R.budget(4096, 500, 100, 256, 100, true) == 1024)
    check(R.budget(32768, 1000, 100, 4096, 0, false) == 4096)
    check(R.budget(2048, 1500, 500, 256, 0, true) == 0)
    check(R.budget(4096, 500, 100, 256, 3000, true) == 56)
    check(P.normalize("x".repeat(64000)).length == 64000)
    check(runCatching { P.normalize("界".repeat(22000)) }.isFailure)
    val unicode = R.select("Kotlin 学習\nKotlin éé", "Kotlin", 256)
    check(unicode.estimatedTokens == R.estimate(P.augment(null, unicode.notes, P.Scope.ALL, true)!!))
    check(P.augment("base", selected.notes, P.Scope.LOCAL, false) == "base")
    check(P.augment("base", selected.notes, P.Scope.OFF, true) == "base")
    println("22 contextual memory checks PASS")
}
