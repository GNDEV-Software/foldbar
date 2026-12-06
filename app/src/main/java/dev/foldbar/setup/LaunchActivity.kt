package dev.foldbar.setup

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import dev.foldbar.config.ConfigStore
import dev.foldbar.core.setup.LaunchTarget
import dev.foldbar.core.setup.launchTarget
import dev.foldbar.ui.SearchActivity
import dev.foldbar.ui.SettingsActivity

/** The app's launcher entry: shows nothing, only passes on to setup, settings or the search panel. */
class LaunchActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val homes = packageManager.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.ResolveInfoFlags.of(0),
        ).map { it.activityInfo.packageName }.toSet()
        val target = when (launchTarget(ConfigStore(this).load().setupDone, referrer?.host, homes)) {
            LaunchTarget.SETUP -> SetupActivity::class.java
            LaunchTarget.SETTINGS -> SettingsActivity::class.java
            LaunchTarget.SEARCH -> SearchActivity::class.java
        }
        startActivity(Intent(this, target))
        finish()
        overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
    }
}

/** Makes One UI Home ask again for Foldbar's icon, so a change to hiding it shows at once. */
object IconRefresh {
    fun poke(context: Context) {
        val pm = context.packageManager
        val alias = ComponentName(context, "dev.foldbar.IconRefresh")
        // switching any component of ours sends a package-changed notice that home apps act on
        pm.setComponentEnabledSetting(alias, PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
        pm.setComponentEnabledSetting(alias, PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, PackageManager.DONT_KILL_APP)
    }
}
