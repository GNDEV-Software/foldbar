package dev.foldbar.hook

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.util.Log
import android.view.MotionEvent
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage

/**
 * Runs inside One UI Home. The launcher forwards the home-screen swipe-down touch stream to
 * System UI through ISystemUiProxy.onStatusBarTouchEvent; we open Foldbar instead and swallow
 * that stream. Any failure disables the hook for the life of the process, leaving stock behaviour.
 */
class HomeSwipeHook : IXposedHookLoadPackage {
    @Volatile private var broken = false
    private var gestureSeen = false
    private var swallowing = false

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
        val action = event.actionMasked
        if (action == MotionEvent.ACTION_DOWN) {
            gestureSeen = false
            swallowing = false
        }
        if (!gestureSeen) {
            gestureSeen = true
            swallowing = open()
        }
        val swallow = swallowing
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            gestureSeen = false
            swallowing = false
        }
        return swallow
    }

    private fun open(): Boolean = try {
        val app = Class.forName("android.app.ActivityThread").getMethod("currentApplication").invoke(null) as Application
        app.startActivity(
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
        const val ACTIVITY = "dev.foldbar.ui.SearchActivity"
    }
}
