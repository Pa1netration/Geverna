package com.geverna.presentation.ui.chat

internal fun nextFollowBottom(
    isFollowing: Boolean,
    isUserScrolling: Boolean,
    isScrollingAway: Boolean,
    canScrollForward: Boolean
): Boolean = when {
    isUserScrolling && isScrollingAway -> false
    !canScrollForward && !isUserScrolling -> true
    else -> isFollowing
}

@Suppress("UNUSED_PARAMETER")
internal fun shouldAutoScrollToBottom(
    isFollowing: Boolean,
    isUserDragging: Boolean,
    isScrollInProgress: Boolean,
    isScrollingAway: Boolean
): Boolean = isFollowing &&
    !isUserDragging &&
    !isScrollInProgress
