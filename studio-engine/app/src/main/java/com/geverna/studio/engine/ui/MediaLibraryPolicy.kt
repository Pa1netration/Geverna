package com.geverna.studio.engine.ui

import java.util.Locale

/** Library metadata only. No file paths, media copies, prompts in collection storage, or inference. */
internal enum class LibraryKind { ALL, IMAGES, VIDEOS, AUDIO }
internal enum class LibrarySort { ORIGINAL, NEWEST, OLDEST, MODEL }
internal data class LibraryItem(
    val id: String, val savedAt: Long, val prompt: String?, val model: String?, val seed: String?,
    val width: Int, val height: Int, val batchLabel: String, val hasClip: Boolean, val isSong: Boolean,
) {
    val kind get() = when {
        !hasClip -> LibraryKind.IMAGES
        isSong -> LibraryKind.AUDIO
        else -> LibraryKind.VIDEOS
    }
    fun matches(query: String): Boolean {
        val terms = query.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val text = listOfNotNull(prompt, model, seed, batchLabel, if (width > 0 && height > 0) "${width}x${height}" else null)
            .joinToString(" ")
        return terms.all { text.contains(it, ignoreCase = true) }
    }
}

internal data class LibraryFilter(
    val query: String = "", val kind: LibraryKind = LibraryKind.ALL,
    val sort: LibrarySort = LibrarySort.ORIGINAL, val collection: String? = null,
) {
    val active get() = this != LibraryFilter()

    fun apply(items: List<LibraryItem>, catalog: CollectionCatalog): List<String> {
        val membership = collection?.let { id -> catalog.collections.firstOrNull { it.id == id }?.members.orEmpty() }
        val filtered = items.filter { (kind == LibraryKind.ALL || it.kind == kind) &&
            (membership == null || it.id in membership) && it.matches(query) }
        // Stable sort, with a deterministic id tie-breaker.
        return when (sort) {
            LibrarySort.ORIGINAL -> filtered
            LibrarySort.NEWEST -> filtered.sortedWith(compareByDescending<LibraryItem> { it.savedAt }.thenBy { it.id })
            LibrarySort.OLDEST -> filtered.sortedWith(compareBy<LibraryItem> { it.savedAt }.thenBy { it.id })
            LibrarySort.MODEL -> filtered.sortedWith(compareBy<LibraryItem> { it.model.isNullOrBlank() }
                .thenBy { it.model.orEmpty().lowercase(Locale.ROOT) }.thenByDescending { it.savedAt }.thenBy { it.id })
        }.map { it.id }
    }
}

internal data class MediaCollection(val id: String, val name: String, val members: Set<String> = emptySet())

/** Bounded immutable catalog. Collection changes never remove or modify saved media. */
internal data class CollectionCatalog(val collections: List<MediaCollection> = emptyList()) {
    init {
        require(collections.size <= MAX_COLLECTIONS)
        require(collections.map { it.id }.distinct().size == collections.size)
        require(collections.map { it.name.lowercase(Locale.ROOT) }.distinct().size == collections.size)
        require(collections.sumOf { it.members.size } <= MAX_MEMBERSHIPS)
        require(collections.all { c -> validId(c.id) && validName(c.name) && c.members.all(::validId) })
    }
    fun create(id: String, name: String) = copy(collections = collections + MediaCollection(id, name.trim()))
    fun rename(id: String, name: String) = edit(id) { it.copy(name = name.trim()) }
    fun delete(id: String) = copy(collections = collections.filterNot { it.id == id })
    fun add(id: String, picked: Set<String>, visible: Set<String>) = edit(id) {
        it.copy(members = it.members + picked.intersect(visible))
    }
    fun remove(id: String, picked: Set<String>, visible: Set<String>) = edit(id) {
        it.copy(members = it.members - picked.intersect(visible))
    }
    private fun edit(id: String, change: (MediaCollection) -> MediaCollection): CollectionCatalog {
        require(collections.any { it.id == id })
        return copy(collections = collections.map { if (it.id == id) change(it) else it })
    }
    companion object {
        const val MAX_COLLECTIONS = 50
        const val MAX_MEMBERSHIPS = 2000
        const val MAX_NAME = 80
        fun validName(name: String) = name.isNotBlank() && name == name.trim() &&
            name.length <= MAX_NAME && name.none { it.isISOControl() }
        fun validId(id: String) = id.length in 1..128 && id.none { it.isISOControl() }
    }
}
