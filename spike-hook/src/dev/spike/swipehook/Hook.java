package dev.spike.swipehook;

import android.app.Application;
import android.content.Intent;
import android.provider.Settings;
import android.util.Log;
import android.view.MotionEvent;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

/**
 * THROWAWAY SPIKE. Proves that the home-screen swipe-down in One UI Home can be
 * redirected: the launcher forwards the gesture's touch stream to System UI through
 * ISystemUiProxy.onStatusBarTouchEvent; we swallow that stream and open Settings instead.
 */
public class Hook implements IXposedHookLoadPackage {
    private static final String TAG = "SwipeHookSpike";
    private static final String LAUNCHER = "com.sec.android.app.launcher";
    private static final String PROXY = "com.android.systemui.shared.recents.ISystemUiProxy$Stub$Proxy";

    /** True while the current gesture has already triggered a launch. */
    private boolean launchedForGesture;

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) throws Throwable {
        if (!LAUNCHER.equals(lpparam.packageName)) return;
        Log.i(TAG, "loaded into " + lpparam.processName);

        XposedHelpers.findAndHookMethod(PROXY, lpparam.classLoader, "onStatusBarTouchEvent",
                MotionEvent.class, new XC_MethodHook() {
                    @Override
                    protected void beforeHookedMethod(MethodHookParam param) {
                        MotionEvent ev = (MotionEvent) param.args[0];
                        int action = ev.getActionMasked();
                        Log.i(TAG, "onStatusBarTouchEvent action=" + action + " y=" + ev.getY());

                        if (action == MotionEvent.ACTION_DOWN) launchedForGesture = false;
                        if (!launchedForGesture) {
                            launchedForGesture = true;
                            open();
                        }
                        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                            launchedForGesture = false;
                        }
                        param.setResult(null); // never reaches System UI: panel stays closed
                    }
                });
        Log.i(TAG, "hook installed on " + PROXY);
    }

    private static void open() {
        try {
            Application app = (Application) Class.forName("android.app.ActivityThread")
                    .getMethod("currentApplication").invoke(null);
            app.startActivity(new Intent(Settings.ACTION_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            Log.i(TAG, "launched Settings");
        } catch (Throwable t) {
            Log.e(TAG, "launch failed", t);
        }
    }
}
