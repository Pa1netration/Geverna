package com.geverna.presentation.ui.chat

fun main() {
    var count = 0
    fun verify(condition: Boolean) { check(condition); count++ }
    for (task in ComposerTask.entries) {
        verify(appendComposerTask("", task) == task.starter)
        verify(appendComposerTask("Existing draf 日本語", task) == "Existing draf 日本語\n\n${task.starter}")
        verify(appendComposerTask("Existing\n", task) == "Existing\n${task.starter}")
        verify(appendComposerTask("x".repeat(48 * 1024), task) == null)
        val exact = "x".repeat(48 * 1024 - task.starter.length - 2)
        verify(appendComposerTask(exact, task)?.length == 48 * 1024)
        verify(appendComposerTask(exact + "x", task) == null)
    }
    println("$count composer checks passed")
}
