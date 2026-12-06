package dev.foldbar.ui

import android.util.Log
import android.view.View

/**
 * One UI's own real-time blur. Samsung turns off Android's cross-window blur on its phones
 * (ro.surface_flinger.supports_background_blur=0) and blurs through SemBlurInfo instead, which a view
 * applies to whatever lies behind it. It is not in the public SDK, so it is reached by reflection;
 * every failure means "no blur here" and the panel stays opaque.
 */
object SamsungBlur {
    /**
     * [preset] names one of One UI's frosted-glass looks (SemBlurInfo.BLUR_UI_*), the same ones its
     * notification panel uses: besides blurring they lift (or deepen) and saturate what is behind,
     * so text stays readable while the glass stays clear.
     */
    fun apply(view: View, radius: Int, backgroundColor: Int, cornerRadius: Float = 0f, preset: String? = null): Boolean = try {
        val info = Class.forName("android.view.SemBlurInfo")
        val builderClass = Class.forName("android.view.SemBlurInfo\$Builder")
        val mode = info.getField("BLUR_MODE_WINDOW").getInt(null)
        val builder = builderClass.getConstructor(Int::class.javaPrimitiveType).newInstance(mode)
        builderClass.getMethod("setRadius", Int::class.javaPrimitiveType).invoke(builder, radius)
        builderClass.getMethod("setBackgroundColor", Int::class.javaPrimitiveType).invoke(builder, backgroundColor)
        builderClass.getMethod("setBackgroundCornerRadius", Float::class.javaPrimitiveType).invoke(builder, cornerRadius)
        if (preset != null) {
            val id = info.getField(preset).getInt(null)
            builderClass.getMethod("setColorCurvePreset", Int::class.javaPrimitiveType).invoke(builder, id)
        }
        val blur = builderClass.getMethod("build").invoke(builder)
        View::class.java.getMethod("semSetBlurInfo", info).invoke(view, blur)
        true
    } catch (t: Throwable) {
        Log.i("Foldbar", "Samsung blur unavailable: $t")
        false
    }
}
