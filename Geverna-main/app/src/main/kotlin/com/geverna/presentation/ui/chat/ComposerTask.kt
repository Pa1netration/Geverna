package com.geverna.presentation.ui.chat

/** Editable text starters, not provider routing or automatic execution. */
internal enum class ComposerTask(val label: String, val starter: String) {
    ANALYZE_DOCUMENT("Analyze document", "Analyze the document and summarize the key findings. "),
    VISUALIZE_DATA("Visualize data", "Visualize the data using an appropriate chart. "),
    WRITE_CODE("Write code", "Write code for the following task: "),
    CREATE_DOCUMENT("Create document", "Create a document with the following requirements: ")
}

internal fun appendComposerTask(draft: String, task: ComposerTask): String? {
    val separator = if (draft.isEmpty() || draft.endsWith('\n')) "" else "\n\n"
    if (draft.length.toLong() + separator.length + task.starter.length > 48 * 1024) return null
    return draft + separator + task.starter
}
