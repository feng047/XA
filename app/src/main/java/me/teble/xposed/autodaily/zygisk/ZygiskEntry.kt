package me.teble.xposed.autodaily.zygisk

import android.app.Application
import android.app.Instrumentation
import android.os.Build
import android.util.Log
import androidx.annotation.Keep
import me.teble.xposed.autodaily.hook.MainHook
import java.util.concurrent.atomic.AtomicBoolean

/** Standalone bootstrap. Runs before host Application.onCreate; no LSPosed service. */
@Keep
object ZygiskEntry {
    private const val TAG = "XA-Zygisk"
    private val installed = AtomicBoolean(false)
    private val started = AtomicBoolean(false)

    @JvmStatic private external fun nativeArtInit(): Boolean
    @JvmStatic private external fun nativeLog(priority: Int, tag: String, msg: String)
    @JvmStatic private external fun nativeIsDebugLogging(): Boolean
    @JvmStatic external fun isCompatMode(): Boolean
    @JvmStatic external fun nativeIsCompatMode(): Boolean

    fun log(priority: Int, tag: String, msg: String, t: Throwable? = null) {
        val text = if (t == null) msg else "$msg\n${Log.getStackTraceString(t)}"
        Log.println(priority, tag, text)
        // Only bridge diagnostics; no session credentials are read here.
    }

    @Keep @JvmStatic
    fun init(processName: String, dataDir: String, apkPath: String) {
        val pkg = processName.substringBefore(':')
        if (pkg !in setOf("com.tencent.mobileqq", "com.tencent.tim")) return
        if (processName != pkg && processName != "$pkg:tool") return
        if (Build.VERSION.SDK_INT < 28 || !installed.compareAndSet(false, true)) return
        try {
            check(nativeArtInit()) { "ART initialization failed" }
            val method = Instrumentation::class.java.getDeclaredMethod("callApplicationOnCreate", Application::class.java)
            method.hookBefore { param ->
                val app = param.args.getOrNull(0) as? Application ?: return@hookBefore
                if (app.packageName != pkg || !started.compareAndSet(false, true)) return@hookBefore
                try {
                    MainHook().initializeHost(app, processName, apkPath)
                } catch (t: Throwable) {
                    Log.e(TAG, "XA host bootstrap failed", t)
                }
            }
            Log.i(TAG, "bootstrap registered: $processName")
        } catch (t: Throwable) {
            Log.e(TAG, "XA standalone bootstrap unavailable", t)
        }
    }
}
