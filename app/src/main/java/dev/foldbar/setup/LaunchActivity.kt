package dev.foldbar.setup

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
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
        // One UI Home sends the tapped icon's position; its launches for One Hand Operation+ carry none
        val fromIcon = intent.sourceBounds != null
        Log.i("Foldbar", "launch from=${referrer?.host} flags=0x${Integer.toHexString(intent.flags)} bounds=${intent.sourceBounds}")
        val target = when (launchTarget(ConfigStore(this).load().setupDone, referrer?.host, homes, fromIcon)) {
            LaunchTarget.SETUP -> SetupActivity::class.java
            LaunchTarget.SETTINGS -> SettingsActivity::class.java
            LaunchTarget.SEARCH -> SearchActivity::class.java
        }
        // Settings and setup get their own task. Left in this one (shared with the search panel), they
        // would sit under the panel the next time it opens and show through it.
        startActivity(Intent(this, target).let { if (target == SearchActivity::class.java) it else it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) })
        finish()
        overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
    }
}
