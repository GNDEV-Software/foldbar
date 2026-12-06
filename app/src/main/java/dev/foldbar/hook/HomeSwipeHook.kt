package dev.foldbar.hook

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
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
    }

    /** Returns true when this event must not reach System UI. */
    private fun onTouch(event: MotionEvent): Boolean {
        val phase = when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> SwipeGate.Phase.START
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> SwipeGate.Phase.END
            else -> SwipeGate.Phase.MOVE
        }
        if (phase == SwipeGate.Phase.START) {
            refreshSettings()
            density = currentApp().resources.displayMetrics.density // once a gesture: it changes with the screen in use
        }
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
        // one thread for the life of One UI Home, not a new one per touch
        reader.execute {
            try {
                readSettings()
            } finally {
                refreshing.set(false)
            }
        }
    }

    private val reader = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "foldbar-settings").apply { isDaemon = true } }
    @Volatile private var density = 1f
    private var app: Application? = null

    private fun readSettings() {
        try {
            currentApp().contentResolver.query(Uri.parse("content://$FOLDBAR.config"), null, null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    enabled = c.getInt(0) != 0
                    distanceDp = c.getInt(1)
                }
            }
        } catch (t: Throwable) {
            if (!settingsWarned) Log.w(TAG, "could not read Foldbar settings; using the last known ones", t)
            settingsWarned = true
        }
    }

    // looked up by reflection once, then kept: it is One UI Home's own Application for the life of the process
    private fun currentApp(): Application = app ?: (
        Class.forName("android.app.ActivityThread").getMethod("currentApplication").invoke(null) as Application
    ).also { app = it }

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
