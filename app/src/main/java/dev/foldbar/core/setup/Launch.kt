package dev.foldbar.core.setup

enum class LaunchTarget { SETUP, SETTINGS, SEARCH }

/**
 * Where the app's launcher entry leads. Tapping the icon (home screen or app drawer) opens settings;
 * anything else starting Foldbar wants the search panel. A tap is told apart by [fromIcon]: One UI
 * Home sends the tapped icon's position with the launch, while One UI Home starting the app for One
 * Hand Operation+ sends none. (An earlier rule used the "excluded from Recents" flag, but the app's
 * own manifest puts that flag on every launch, so every tap went to search.)
 */
fun launchTarget(
    setupDone: Boolean,
    openerPackage: String?,
    homePackages: Set<String>,
    fromIcon: Boolean,
): LaunchTarget = when {
    !setupDone -> LaunchTarget.SETUP
    openerPackage == null -> LaunchTarget.SETTINGS
    openerPackage in homePackages -> if (fromIcon) LaunchTarget.SETTINGS else LaunchTarget.SEARCH
    else -> LaunchTarget.SEARCH
}
