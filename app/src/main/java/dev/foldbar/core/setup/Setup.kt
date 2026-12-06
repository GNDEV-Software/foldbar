package dev.foldbar.core.setup

/** How Foldbar is opened: the module's swipe (needs root) or One Hand Operation+. */
enum class Mode { ROOT, NO_ROOT }

/** What the setup screen found on the phone. */
data class DeviceFacts(
    val rootManagerInstalled: Boolean = false,
    val rootGranted: Boolean = false,
    /** The hook inside One UI Home has talked to Foldbar since the phone started. */
    val hookSeen: Boolean = false,
) {
    val rooted: Boolean get() = rootManagerInstalled || rootGranted || hookSeen
}

/**
 * A phone without root uses One Hand Operation+. A rooted phone uses what the owner chose, and
 * null means they have not chosen yet.
 */
fun detectMode(facts: DeviceFacts, override: Mode? = null): Mode? = when {
    !facts.rooted -> Mode.NO_ROOT
    else -> override
}

/** The home-screen swipe opens Foldbar only in root mode. */
fun swipeActive(swipeSetting: Boolean, override: Mode?): Boolean = swipeSetting && override == Mode.ROOT
