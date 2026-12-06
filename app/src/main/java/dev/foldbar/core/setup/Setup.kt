package dev.foldbar.core.setup

/** How Foldbar is opened and how much it can do on this phone. */
enum class Mode { ROOT, NO_ROOT }

/** What the setup screen found on the phone. */
data class DeviceFacts(
    val rootManagerInstalled: Boolean = false,
    val rootGranted: Boolean = false,
    /** The hook inside One UI Home has talked to Foldbar since the phone started. */
    val hookSeen: Boolean = false,
)

fun detectMode(facts: DeviceFacts, override: Mode? = null): Mode = override
    ?: if (facts.rootManagerInstalled || facts.rootGranted || facts.hookSeen) Mode.ROOT else Mode.NO_ROOT
