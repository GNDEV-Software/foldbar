package dev.foldbar.search

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import dev.foldbar.core.search.Target
import dev.foldbar.core.text.tr

sealed interface OpenOutcome {
    data object Opened : OpenOutcome
    data class Failed(val message: String) : OpenOutcome
}

object Opener {
    val FAILED_MESSAGE get() = tr("Không mở được, mục này có thể đã bị gỡ", "Couldn't open; this item may have been removed")

    fun open(context: Context, target: Target): OpenOutcome = try {
        // A viewer still "opens" a deleted file or contact, so check that the row is there first.
        val uri = (target as? Target.FileItem)?.contentUri ?: (target as? Target.Contact)?.lookupUri
        if (uri != null && !exists(context, Uri.parse(uri))) throw java.io.FileNotFoundException(uri)
        context.startActivity(intentFor(target).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        OpenOutcome.Opened
    } catch (e: Exception) {
        // ActivityNotFoundException, SecurityException, FileUriExposedException...
        Log.w("Foldbar", "open failed for $target", e)
        OpenOutcome.Failed(FAILED_MESSAGE)
    }

    private fun exists(context: Context, uri: Uri): Boolean =
        context.contentResolver.query(uri, arrayOf("_id"), null, null, null)?.use { it.count > 0 } ?: false

    private fun intentFor(target: Target): Intent = when (target) {
        is Target.App -> Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(ComponentName(target.packageName, target.activity))
            .addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        is Target.SettingPage -> Intent(target.action).apply {
            if (target.packageName != null && target.className != null) {
                component = ComponentName(target.packageName, target.className)
            }
        }
        is Target.Contact -> Intent(Intent.ACTION_VIEW, Uri.parse(target.lookupUri))
        is Target.Conversation -> Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(target.address)))
        is Target.FileItem -> Intent(Intent.ACTION_VIEW)
            .setDataAndType(Uri.parse(target.contentUri), target.mimeType ?: "*/*")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}
