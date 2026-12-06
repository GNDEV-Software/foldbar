package dev.foldbar.core.setup

enum class LaunchTarget { SETUP, SETTINGS, SEARCH }

/**
 * Where the app's launcher entry leads. Tapping the icon in the home app opens settings; another
 * app starting Foldbar (One Hand Operation+ and the like) wants the search panel.
 */
fun launchTarget(setupDone: Boolean, openerPackage: String?, homePackages: Set<String>): LaunchTarget = when {
    !setupDone -> LaunchTarget.SETUP
    openerPackage == null || openerPackage in homePackages -> LaunchTarget.SETTINGS
    else -> LaunchTarget.SEARCH
}

/** The module hides the icon only while Foldbar is used the root way. */
fun hideIcon(hideSetting: Boolean, override: Mode?): Boolean = hideSetting && override != Mode.NO_ROOT
