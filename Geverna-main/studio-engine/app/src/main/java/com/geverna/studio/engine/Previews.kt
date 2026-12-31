package com.geverna.studio.engine

/**
 * Which pictures the canvas can make **without a Run**, and when they go stale.
 *
 * ⚠⚠ Compose-free and Android-free on purpose, like `CanvasModel.kt` and for the
 * same reason: this is the half that fails *silently*. A preview that is never
 * refreshed shows the previous photo on a node whose params say otherwise, and a
 * preview that is refreshed too eagerly re-decodes a 12 MP JPEG on every frame
 * of a crop drag. Neither throws, and no screenshot of either is wrong-looking.
 * `HarnessViewModel` owns the coroutine and the debounce; the decisions are here.
 */

/**
 * The nodes [nodeId] needs, in the graph's own order — or null when any of them
 * would cost a backend.
 *
 * ⭐⭐ [NodeType.appSide] is the whole test, and it is exactly the Tier 0 set:
 * `load_image`, `crop`, `mask`, plugin nodes (docs/ARCHITECTURE.md §2).
 *
 * ⚠⚠ It USED to be `contextKey == null`, reusing the key the process scheduler
 * already needed. That was true until `image.upscale`: an upscaler is loaded per
 * request from a path, so it has no context key, and it still calls the backend.
 *
 * ⚠ A chain that needs the NPU returns null and is left to Run. Starting a
 * backend and a render because a sheet opened would be a far worse surprise than
 * a node that has no picture yet.
 *
 * ⚠ An unknown type — a plugin that is not installed — is NOT free. Its
 * flag cannot be asked, and guessing true would run a graph the executor
 * refuses by name.
 */
fun freeAncestry(graph: Graph, nodeId: String, types: Map<String, NodeType>): List<Node>? {
    if (graph.byId[nodeId] == null) return null
    val need = graph.nodes.filter { it.id == nodeId || graph.dependsOn(nodeId, it.id) }
    val free = need.all { n ->
        val t = types[n.type] ?: return@all false
        // ⚠⚠ [NodeType.appSide], NOT `contextKey == null`. Those agreed until
        // `image.upscale` arrived: it has no context key (the upscaler is loaded
        // per request from a path, so it never joins the launch contract) and it
        // calls /upscale anyway. Under the old test, merely OPENING a canvas
        // that held one would have started the backend and run a 4x upscale.
        // ⚠ A type whose flag throws on a malformed param is not free either.
        // It would throw again inside the run, on a background thread, for a
        // picture nobody asked for out loud.
        runCatching { t.appSide }.getOrDefault(false)
    }
    return if (free) need else null
}

/**
 * What a preview of that ancestry depends on, as one string.
 *
 * ⚠⚠ This is what makes refreshing idempotent, and the obvious alternative —
 * "does this node already have a picture?" — is wrong in *both* directions: a
 * `load_image` pointed at a new photo keeps the old picture forever, and a node
 * that legitimately has none is re-attempted on every keystroke.
 *
 * ⚠ Positions and node widths are deliberately absent. Dragging a node across
 * the canvas must not re-run its picture, and resizing it must not either — the
 * preview is scaled to the box at draw time.
 *
 * ⚠ Sorted maps, because a param map's iteration order is not part of what the
 * node computes; an unsorted one would make a preview stale for having been
 * rebuilt. Same rule as [cacheKey], one layer up.
 */
fun previewSig(need: List<Node>): String = need.joinToString("|") { n ->
    "${n.id}\u0000${n.type}\u0000${n.params.toSortedMap()}\u0000${n.inputs.toSortedMap()}"
}

/**
 * Which nodes are worth a picture: every node that MAKES one.
 *
 * ⚠ An IMAGE output is the filter, and it used to be doing more work than it
 * looked — it was the only thing keeping `encode_text` out of a preview, since
 * that node has no context key and calls the backend anyway. It emits a COND,
 * so the filter never reached it.
 *
 * ⚠⚠ **That load has moved to [NodeType.appSide], and it had to.** This comment
 * used to end "no node today turns a conditioning into an image without a
 * context key; if one ever does, NodeType needs an explicit appSide flag".
 * `image.upscale` is that node, [freeAncestry] now tests the flag, and the
 * IMAGE filter here is once again only what it says it is.
 *
 * ⚠ `output` is excluded by the same rule, and that is load-bearing rather than
 * incidental: it declares no outputs at all because it ends a graph, and it
 * SAVES A FILE when `save` is true. A preview of it would write one every time
 * the canvas was touched.
 *
 * ⚠⚠ The whole graph, not "the node whose sheet is open plus whatever already
 * has a picture" — which is what shipped first and resolves nothing at all on a
 * cold start, since no sheet is open and nothing has a picture yet.
 */
fun previewTargets(graph: Graph, types: Map<String, NodeType>): List<String> =
    graph.nodes
        // ⭐ VIDEO too: the Video node's poster (`Value.Video.previewImage`) showed only after a Run (the
        // user, 2026-10-16). Every other VIDEO maker is `appSide = false`, so [freeAncestry] drops it.
        .filter { n -> types[n.type]?.outputs?.any { it.type == "IMAGE" || it.type == "VIDEO" } == true }
        .map { it.id }
