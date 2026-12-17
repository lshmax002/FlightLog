package com.example.util

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import android.provider.Settings
import java.util.Locale

/**
 * Broad OEM family buckets for device-specific launcher, widget pinning, and graphics workarounds.
 */
enum class OemFamily {
    VIVO,
    XIAOMI,
    HUAWEI_HARMONY,
    HONOR,
    OTHER;

    /** OEMs whose default launchers often suppress [android.appwidget.AppWidgetManager.requestPinAppWidget]. */
    val mayBlockPinWidget: Boolean
        get() = this != OTHER
}

/**
 * Lightweight, zero-permission runtime compatibility helper for vivo/OriginOS, Xiaomi/MIUI/HyperOS,
 * Huawei/HarmonyOS, Honor/MagicOS, low-RAM devices, and older Android versions.
 */
object OemCompat {
    @Volatile
    private var cachedLiveBackdrop: Boolean? = null

    @Volatile
    private var cachedAgslLens: Boolean? = null

    private val harmonyOsCached: Boolean by lazy(LazyThreadSafetyMode.PUBLICATION) {
        runCatching {
            val buildEx = Class.forName("com.huawei.system.BuildEx")
            val osBrand = buildEx.getMethod("getOsBrand").invoke(null)?.toString()
            osBrand.equals("harmony", ignoreCase = true)
        }.getOrDefault(false)
    }

    private val oemFamilyCached: OemFamily by lazy(LazyThreadSafetyMode.PUBLICATION) {
        classifyOem(
            manufacturer = Build.MANUFACTURER,
            brand = Build.BRAND,
            isHarmonyOs = harmonyOsCached
        )
    }

    fun isHarmonyOs(): Boolean = harmonyOsCached

    fun detectOemFamily(): OemFamily = oemFamilyCached

    internal fun classifyOem(
        manufacturer: String?,
        brand: String?,
        isHarmonyOs: Boolean
    ): OemFamily {
        val m = manufacturer?.trim()?.lowercase(Locale.ROOT).orEmpty()
        val b = brand?.trim()?.lowercase(Locale.ROOT).orEmpty()
        return when {
            m.contains("vivo") || m.contains("iqoo") ||
                b.contains("vivo") || b.contains("iqoo") -> OemFamily.VIVO
            m.contains("xiaomi") || m.contains("redmi") || m.contains("poco") || m.contains("blackshark") ||
                b.contains("xiaomi") || b.contains("redmi") || b.contains("poco") || b.contains("blackshark") ->
                OemFamily.XIAOMI
            isHarmonyOs || m.contains("huawei") || b.contains("huawei") -> OemFamily.HUAWEI_HARMONY
            m.contains("honor") || b.contains("honor") -> OemFamily.HONOR
            else -> OemFamily.OTHER
        }
    }

    /**
     * Whether real-time `RenderEffect` backdrop blur/vibrancy is safe and responsive on this device.
     *
     * Automatically disables offscreen backdrop capture on Android < 12, low-RAM devices,
     * HarmonyOS 4.x (AOSP 12 / API 31-32 compatibility layer where chained backdrop RenderEffects
     * can glitch or stall RenderThread on Huawei GPUs), or any ROM where probing RenderEffect fails.
     */
    fun supportsLiveBackdrop(context: Context): Boolean {
        cachedLiveBackdrop?.let { return it }
        val appContext = context.applicationContext
        val supported = computeLiveBackdropSupport(appContext)
        cachedLiveBackdrop = supported
        return supported
    }

    private fun computeLiveBackdropSupport(appContext: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
        val isLowRam = runCatching {
            val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            am?.isLowRamDevice == true
        }.getOrDefault(false)
        if (isLowRam) return false
        if (isHarmonyOs() && Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2) return false
        return runCatching {
            val blur = RenderEffect.createBlurEffect(8f, 8f, Shader.TileMode.CLAMP)
            RenderEffect.createColorFilterEffect(ColorMatrixColorFilter(ColorMatrix()), blur)
            true
        }.getOrDefault(false)
    }

    /**
     * Whether AGSL [RuntimeShader] optical lens refraction is supported on this device (API 33+).
     */
    fun supportsAgslLens(context: Context): Boolean {
        cachedAgslLens?.let { return it }
        val appContext = context.applicationContext
        val supported = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || !supportsLiveBackdrop(appContext)) {
            false
        } else {
            runCatching {
                RuntimeShader("half4 main(float2 p) { return half4(1.0); }")
                true
            }.getOrDefault(false)
        }
        cachedAgslLens = supported
        return supported
    }

    /**
     * Opens the app's permission/details screen, trying MIUI/HyperOS's dedicated permission editor
     * on Xiaomi devices before falling back to standard Android App Details settings.
     */
    fun openAppSettings(context: Context): Boolean {
        if (detectOemFamily() == OemFamily.XIAOMI) {
            val miuiOpened = runCatching {
                val intent = Intent("miui.intent.action.APP_PERM_EDITOR").apply {
                    putExtra("extra_pkgname", context.packageName)
                    if (context !is Activity) {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                }
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (miuiOpened) return true
        }
        return runCatching {
            val intent = Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", context.packageName, null)
            ).apply {
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
