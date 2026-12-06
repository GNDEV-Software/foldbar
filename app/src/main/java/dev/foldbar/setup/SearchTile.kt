package dev.foldbar.setup

import android.app.PendingIntent
import android.content.Intent
import android.service.quicksettings.TileService
import dev.foldbar.ui.SearchActivity

/** A Quick settings tile that opens the search panel: one more way in without root. */
class SearchTile : TileService() {
    override fun onClick() {
        val intent = Intent(this, SearchActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivityAndCollapse(PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE))
    }
}
