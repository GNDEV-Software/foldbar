package dev.foldbar.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.provider.ContactsContract
import android.provider.Telephony
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.foldbar.core.search.SearchResult
import dev.foldbar.core.search.Source
import dev.foldbar.core.search.Target
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Icon for a result: the app's own icon, or for other sources the icon of the app that owns
 * that kind of thing (Settings, Contacts, Messages, My Files).
 */
object ResultIcons {
    private const val SIZE_PX = 96
    private val icons = LruCache<String, ImageBitmap>(300)
    private val ownerOfSource = HashMap<Source, String?>()

    fun cached(result: SearchResult): ImageBitmap? = cachedPackage(result)?.let(icons::get)

    suspend fun load(context: Context, result: SearchResult): ImageBitmap? = withContext(Dispatchers.IO) {
        val pkg = packageFor(context.applicationContext, result) ?: return@withContext null
        icons.get(pkg) ?: runCatching {
            val drawable = context.packageManager.getApplicationIcon(pkg)
            val bitmap = Bitmap.createBitmap(SIZE_PX, SIZE_PX, Bitmap.Config.ARGB_8888)
            drawable.setBounds(0, 0, SIZE_PX, SIZE_PX)
            drawable.draw(Canvas(bitmap))
            bitmap.asImageBitmap()
        }.getOrNull()?.also { icons.put(pkg, it) }
    }

    private fun cachedPackage(result: SearchResult): String? =
        (result.target as? Target.App)?.packageName ?: synchronized(ownerOfSource) { ownerOfSource[result.source] }

    private fun packageFor(context: Context, result: SearchResult): String? {
        (result.target as? Target.App)?.let { return it.packageName }
        synchronized(ownerOfSource) {
            if (result.source in ownerOfSource) return ownerOfSource[result.source]
        }
        val pm = context.packageManager
        fun handlerOf(intent: Intent) = pm.resolveActivity(intent, 0)?.activityInfo?.packageName?.takeIf { it != "android" }
        val owner = runCatching {
            when (result.source) {
                Source.APP -> null
                Source.SETTING -> "com.android.settings"
                Source.CONTACT -> handlerOf(Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI))
                Source.MESSAGE -> Telephony.Sms.getDefaultSmsPackage(context)
                Source.FILE -> "com.sec.android.app.myfiles".takeIf { pm.getLaunchIntentForPackage(it) != null }
            }
        }.getOrNull()
        synchronized(ownerOfSource) { ownerOfSource[result.source] = owner }
        return owner
    }
}

@Composable
fun ResultIcon(result: SearchResult, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val icon by produceState(ResultIcons.cached(result), result.key) {
        if (value == null) value = ResultIcons.load(context, result)
    }
    val bitmap = icon
    if (bitmap != null) Image(bitmap, contentDescription = null, modifier = modifier.size(36.dp))
    else Box(modifier.size(36.dp))
}
