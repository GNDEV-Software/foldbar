package dev.foldbar.core.setup

enum class LaunchTarget { SETUP, SETTINGS, SEARCH }

/**
 * Where the app's launcher entry leads. Tapping the icon in the home app opens settings; another
 * app starting Foldbar wants the search panel. One Hand Operation+ has One UI Home do the starting,
 * but keeps the task out of Recents, which an icon tap never does.
 */
fun launchTarget(
    setupDone: Boolean,
    openerPackage: String?,
    homePackages: Set<String>,
    excludedFromRecents: Boolean = false,
): LaunchTarget = when {
    !setupDone -> LaunchTarget.SETUP
    excludedFromRecents -> LaunchTarget.SEARCH
    openerPackage == null || openerPackage in homePackages -> LaunchTarget.SETTINGS
    else -> LaunchTarget.SEARCH
}
