package dev.foldbar.search

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import dev.foldbar.core.search.Target

sealed interface OpenOutcome {
    data object Opened : OpenOutcome
    data class Failed(val message: String) : OpenOutcome
}

object Opener {
    const val FAILED_MESSAGE = "Không mở được, mục này có thể đã bị gỡ"

    fun open(context: Context, target: Target): OpenOutcome = try {
        context.startActivity(intentFor(target).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        OpenOutcome.Opened
    } catch (e: Exception) {
        // ActivityNotFoundException, SecurityException, FileUriExposedException...
        Log.w("Foldbar", "open failed for $target", e)
        OpenOutcome.Failed(FAILED_MESSAGE)
    }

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
