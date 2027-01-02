package com.geverna.studio.engine.ui

fun main() {
    var count = 0
    fun verify(ok: Boolean) { check(ok) { "Check ${count + 1} failed" }; count++ }
    fun rejects(f: () -> Unit) = verify(runCatching(f).isFailure)
    val image = LibraryItem("i", 5, "Tropical mountain lake", "SDXL", "42", 512, 768, "", false, false)
    val video = LibraryItem("v", 10, "Mountain motion", "Wan", null, 512, 512, "clip", true, false)
    val song = LibraryItem("a", 3, "Morning music", "Audio", null, 0, 0, "", true, true)
    val unknown = LibraryItem("u", 7, null, null, null, 0, 0, "", false, false)
    val rows = listOf(image,video,song,unknown)
    val empty = CollectionCatalog()
    verify(image.kind == LibraryKind.IMAGES)
    verify(video.kind == LibraryKind.VIDEOS)
    verify(song.kind == LibraryKind.AUDIO)
    verify(image.copy(isSong = true).kind == LibraryKind.IMAGES)
    verify(LibraryFilter(query="MOUNTAIN",sort=LibrarySort.NEWEST).apply(rows,empty) == listOf("v","i"))
    verify(LibraryFilter(query="lake SDXL 512x768 42").apply(rows,empty) == listOf("i"))
    verify(LibraryFilter(query="no-match").apply(rows,empty).isEmpty())
    verify(LibraryFilter(query="   ").apply(rows,empty).size == 4)
    verify(LibraryFilter(kind=LibraryKind.IMAGES,sort=LibrarySort.NEWEST).apply(rows,empty) == listOf("u","i"))
    verify(LibraryFilter(kind=LibraryKind.VIDEOS).apply(rows,empty) == listOf("v"))
    verify(LibraryFilter(kind=LibraryKind.AUDIO).apply(rows,empty) == listOf("a"))
    verify(LibraryFilter(sort=LibrarySort.OLDEST).apply(rows,empty) == listOf("a","i","u","v"))
    verify(LibraryFilter(sort=LibrarySort.MODEL).apply(rows,empty) == listOf("a","i","v","u"))
    verify(LibraryFilter(sort=LibrarySort.NEWEST).apply(rows,empty) == listOf("v","u","i","a")
    )
    verify(LibraryFilter().apply(rows,empty) == listOf("i","v","a","u"))
    verify(!LibraryFilter().active)
    verify(LibraryFilter(collection="c").active)
    val c = empty.create("c", "  Nature  ")
    verify(c.collections.single().name == "Nature")
    verify(empty.collections.isEmpty())
    rejects { c.create("d","NATURE") }
    rejects { c.create("c","Other") }
    rejects { c.create("d", " ") }
    rejects { c.create("d", "x".repeat(81)) }
    rejects { c.create("d", "a\nb") }
    rejects { c.create("", "Valid") }
    val added = c.add("c", setOf("i","v","a"),setOf("i","a"))
    verify(added.collections.single().members == setOf("i","a"))
    verify(added.add("c",setOf("i"),setOf("i")) == added)
    verify(LibraryFilter(collection="c").apply(rows,added) == listOf("i","a"))
    verify(LibraryFilter(collection="c",kind=LibraryKind.AUDIO).apply(rows,added) == listOf("a"))
    verify(LibraryFilter(collection="missing").apply(rows,added).isEmpty())
    verify(added.remove("c",setOf("i","a"),setOf("i")).collections.single().members == setOf("a"))
    verify(added.rename("c","Landscapes").collections.single().members == setOf("i","a"))
    verify(added.delete("c").collections.isEmpty())
    verify(rows.size == 4)
    rejects { added.add("missing",setOf("i"),setOf("i")) }
    rejects { CollectionCatalog(List(51) { MediaCollection("c$it","Name $it") }) }
    rejects { CollectionCatalog(listOf(MediaCollection("c","Name",(0..2000).map { "r$it" }.toSet()))) }
    verify(LibraryFilter(query="mountain", kind=LibraryKind.AUDIO).apply(rows,added).isEmpty())
    verify(LibraryFilter(sort=LibrarySort.NEWEST).apply(listOf(image.copy(id="z"),image),empty)==listOf("i","z"))
    println("PASS: $count media library policy checks")
}
