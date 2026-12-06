package dev.foldbar.config

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import dev.foldbar.core.setup.hideIcon

/**
 * Read-only window on the two gesture settings, for the hook that runs inside One UI Home and
 * cannot read this app's preferences. Nothing personal is exposed.
 */
class ConfigProvider : ContentProvider() {
    override fun onCreate() = true

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor {
        val context = context!!
        // only One UI Home asks, from the hook; its asking is how the setup screen knows the module runs
        if (callingPackage == HookStatus.LAUNCHER) HookStatus.markSeen(context)
        val config = ConfigStore(context).load()
        return MatrixCursor(arrayOf(Config.SWIPE_ENABLED, Config.SWIPE_DISTANCE_DP, Config.HIDE_ICON)).apply {
            addRow(arrayOf<Any>(if (config.swipeEnabled) 1 else 0, config.swipeDistanceDp, if (hideIcon(config.hideIconWithModule, config.modeOverride)) 1 else 0))
        }
    }

    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = 0

    companion object {
        const val AUTHORITY = "dev.foldbar.config"
    }
}
