package com.geverna.studio.engine.ui

fun main() {
    var passed = 0
    fun verify(condition: Boolean) { check(condition); passed++ }
    verify(StudioDestination.primary == listOf(StudioDestination.HOME, StudioDestination.CREATE, StudioDestination.EDIT, StudioDestination.LIBRARY, StudioDestination.MODELS))
    val expected = mapOf(
        StudioDestination.HOME to ("home" to StudioLibraryTarget.NONE),
        StudioDestination.CREATE to ("quick-image" to StudioLibraryTarget.NONE),
        StudioDestination.EDIT to ("image-editor" to StudioLibraryTarget.FLOWS),
        StudioDestination.LIBRARY to ("home" to StudioLibraryTarget.RESULTS),
        StudioDestination.MODELS to ("home" to StudioLibraryTarget.MODELS),
        StudioDestination.VIDEO to ("video" to StudioLibraryTarget.FLOWS),
        StudioDestination.MUSIC to ("music" to StudioLibraryTarget.FLOWS),
        StudioDestination.WORKFLOWS to ("workflows" to StudioLibraryTarget.FLOWS),
    )
    for ((destination, pair) in expected) {
        verify(destination.section == pair.first)
        verify(destination.library == pair.second)
        verify(!destination.section.contains(":") && !destination.section.contains("/"))
    }
    verify(StudioDestination.entries.toSet() == expected.keys)
    println("PASS: $passed Studio destination checks")
}
