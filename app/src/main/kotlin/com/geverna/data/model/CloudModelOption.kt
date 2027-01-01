package com.geverna.data.model

/** Presentation label never substitutes for the provider's model ID. */
data class CloudModelOption(val id: String, val label: String = "") {
    val displayName: String get() = label.ifBlank { id }
}

internal object CloudModelPolicy {
    const val MAX_MODELS = 50
    fun validate(options: List<CloudModelOption>): List<CloudModelOption>? {
        val clean = options.map { CloudModelOption(it.id.trim(), it.label.trim()) }
        return clean.takeIf { it.size in 1..MAX_MODELS && it.all { row ->
            row.id.isNotBlank() && row.id.length <= 512 && row.label.length <= 120 &&
                row.id.none(Char::isISOControl) && row.label.none(Char::isISOControl)
        } && it.map(CloudModelOption::id).distinct().size == it.size }
    }

    /** The database's existing default remains authoritative after migration or interrupted saves. */
    fun withDefault(defaultId: String, saved: List<CloudModelOption>): List<CloudModelOption> {
        val clean = validate(saved).orEmpty()
        if (defaultId.isBlank()) return clean
        val first = clean.firstOrNull { it.id == defaultId } ?: CloudModelOption(defaultId)
        return (listOf(first) + clean.filterNot { it.id == defaultId }).take(MAX_MODELS)
    }

    fun displayName(id: String, options: List<CloudModelOption>): String =
        options.firstOrNull { it.id == id }?.displayName ?: id
}
