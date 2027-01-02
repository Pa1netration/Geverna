package com.geverna.studio.engine.ui

internal enum class StudioLibraryTarget { NONE, MODELS, FLOWS, RESULTS }

/** UI routes only. No route contains a remote provider, executable graph or file path. */
internal enum class StudioDestination(val section: String, val library: StudioLibraryTarget) {
    HOME("home", StudioLibraryTarget.NONE),
    CREATE("quick-image", StudioLibraryTarget.NONE),
    EDIT("image-editor", StudioLibraryTarget.FLOWS),
    LIBRARY("home", StudioLibraryTarget.RESULTS),
    MODELS("home", StudioLibraryTarget.MODELS),
    VIDEO("video", StudioLibraryTarget.FLOWS),
    MUSIC("music", StudioLibraryTarget.FLOWS),
    WORKFLOWS("workflows", StudioLibraryTarget.FLOWS);

    companion object {
        val primary = listOf(HOME, CREATE, EDIT, LIBRARY, MODELS)
    }
}
