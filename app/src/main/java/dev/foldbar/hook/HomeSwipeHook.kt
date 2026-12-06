package dev.foldbar.hook

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.pm.LauncherActivityInfo
import android.net.Uri
import android.os.UserHandle
import android.util.Log
import android.view.MotionEvent
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage
import dev.foldbar.core.gesture.SwipeGate
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Runs inside One UI Home. The launcher forwards the home-screen swipe-down touch stream to
 * System UI through ISystemUiProxy.onStatusBarTouchEvent; we swallow that stream and open Foldbar
 * once the finger has travelled the distance set in Foldbar's settings. Any failure disables the hook for the life of the process, leaving stock behaviour.
 */
class HomeSwipeHook : IXposedHookLoadPackage {
    @Volatile private var broken = false
    private val gate = SwipeGate()
    @Volatile private var enabled = true
    @Volatile private var distanceDp = DEFAULT_DISTANCE_DP
    private val refreshing = AtomicBoolean(false)
    @Volatile private var settingsWarned = false
    @Volatile private var hideIconSetting: Boolean? = null
    @Volatile private var iconWarned = false

    override fun handleLoadPackage(lpparam: XC_LoadPackage.LoadPackageParam) {
        if (lpparam.packageName != LAUNCHER) return
        try {
            XposedHelpers.findAndHookMethod(
                PROXY, lpparam.classLoader, "onStatusBarTouchEvent", MotionEvent::class.java,
                object : XC_MethodHook() {
                    override fun beforeHookedMethod(param: MethodHookParam) {
                        if (broken) return
                        try {
                            if (onTouch(param.args[0] as MotionEvent)) param.result = null
                        } catch (t: Throwable) {
                            fail("touch handling failed", t)
                        }
                    }
                },
            )
        } catch (t: Throwable) {
            fail("could not hook $PROXY", t)
        }
        hideIconFromDrawer(lpparam.classLoader)
    }

    /**
     * With the module running, Foldbar opens by swiping, so its icon is left out of the app list One
     * UI Home asks for. If the module stops, the icon comes back on its own. Any failure leaves the list as it is.
     */
    private fun hideIconFromDrawer(loader: ClassLoader) {
        try {
            XposedHelpers.findAndHookMethod(
                "android.content.pm.LauncherApps", loader, "getActivityList", String::class.java, UserHandle::class.java,
                object : XC_MethodHook() {
                    override fun afterHookedMethod(param: MethodHookParam) {
                        try {
                            val list = param.result as? List<*> ?: return
                            if (list.none { (it as? LauncherActivityInfo)?.componentName?.packageName == FOLDBAR }) return
                            if (!hideIcon()) return
                            param.result = list.filter { (it as? LauncherActivityInfo)?.componentName?.packageName != FOLDBAR }
                        } catch (t: Throwable) {
                            if (!iconWarned) Log.w(TAG, "could not hide the Foldbar icon", t)
                            iconWarned = true
                        }
                    }
                },
            )
        } catch (t: Throwable) {
            Log.w(TAG, "could not hook the app list; the Foldbar icon stays", t)
        }
    }

    /** Known after the first answer from Foldbar; asked synchronously once, then kept fresh by each swipe. */
    private fun hideIcon(): Boolean {
        hideIconSetting?.let { return it }
        readSettings()
        return hideIconSetting ?: false
    }

    /** Returns true when this event must not reach System UI. */
    private fun onTouch(event: MotionEvent): Boolean {
        val phase = when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> SwipeGate.Phase.START
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> SwipeGate.Phase.END
            else -> SwipeGate.Phase.MOVE
        }
        if (phase == SwipeGate.Phase.START) refreshSettings()
        val density = currentApp().resources.displayMetrics.density
        return when (gate.onEvent(phase, event.rawY, distanceDp * density, enabled)) {
            SwipeGate.Decision.PASS -> false
            SwipeGate.Decision.SWALLOW -> true
            SwipeGate.Decision.OPEN -> open()
        }
    }

    /**
     * Reads the owner's gesture settings from Foldbar, off the touch thread; a change applies from the
     * next swipe. If Foldbar cannot be asked, the last known values (or the defaults) stay.
     */
    private fun refreshSettings() {
        if (!refreshing.compareAndSet(false, true)) return
        Thread {
            try {
                readSettings()
            } finally {
                refreshing.set(false)
            }
        }.start()
    }

    private fun readSettings() {
        try {
            currentApp().contentResolver.query(Uri.parse("content://$FOLDBAR.config"), null, null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    enabled = c.getInt(0) != 0
                    distanceDp = c.getInt(1)
                    hideIconSetting = c.getInt(2) != 0
                }
            }
        } catch (t: Throwable) {
            if (!settingsWarned) Log.w(TAG, "could not read Foldbar settings; using the last known ones", t)
            settingsWarned = true
        }
    }

    private fun currentApp(): Application =
        Class.forName("android.app.ActivityThread").getMethod("currentApplication").invoke(null) as Application

    private fun open(): Boolean = try {
        currentApp().startActivity(
            Intent()
                .setComponent(ComponentName(FOLDBAR, ACTIVITY))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION),
        )
        true
    } catch (t: Throwable) {
        fail("could not start Foldbar", t)
        false
    }

    private fun fail(what: String, t: Throwable) {
        if (!broken) Log.w(TAG, "$what; swipe-down left to the launcher", t)
        broken = true
    }

    private companion object {
        const val TAG = "Foldbar"
        const val LAUNCHER = "com.sec.android.app.launcher"
        const val PROXY = "com.android.systemui.shared.recents.ISystemUiProxy\$Stub\$Proxy"
        const val FOLDBAR = "dev.foldbar"
        const val DEFAULT_DISTANCE_DP = 90
        const val ACTIVITY = "dev.foldbar.ui.SearchActivity"
    }
}
