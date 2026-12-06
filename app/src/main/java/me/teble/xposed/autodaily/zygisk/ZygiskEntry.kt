package me.teble.xposed.autodaily.zygisk

import me.teble.xposed.autodaily.utils.LogPrivacy
import android.app.Application
import android.app.Instrumentation
import android.os.Build
import android.util.Log
import androidx.annotation.Keep
import me.teble.xposed.autodaily.hook.MainHook
import me.teble.xposed.autodaily.config.BaseApplicationImpl
import java.lang.reflect.Modifier
import java.util.concurrent.atomic.AtomicBoolean

/** Standalone bootstrap. Runs before host Application.onCreate; no LSPosed service. */
@Keep
object ZygiskEntry {
    private const val TAG = "XA-Zygisk"
    private val installed = AtomicBoolean(false)
    private val prepared = AtomicBoolean(false)
    private val started = AtomicBoolean(false)
    // Framework Application may be a wrapper distinct from the XA business host.
    @Volatile internal var lifecycleApplication: Application? = null
        private set

    @JvmStatic private external fun nativeArtInit(): Boolean
    @JvmStatic private external fun nativeLog(priority: Int, tag: String, msg: String)
    @JvmStatic private external fun nativeIsDebugLogging(): Boolean
    // Independent opt-in is read once by the module loader, before host startup.
    @Volatile private var traceEnabled = false
    fun runtimeTraceEnabled(): Boolean = traceEnabled
    @JvmStatic external fun isCompatMode(): Boolean
    @JvmStatic external fun nativeIsCompatMode(): Boolean

    fun log(priority: Int, tag: String, msg: String, t: Throwable? = null) {
        val text = LogPrivacy.redact(if (t == null) msg else "$msg\n${t.stackTraceToString()}")
        // Keep full stack traces in bounded chunks in logcat. The existing
        // native writer keeps INFO/WARN/ERROR even when debug is disabled.
        text.chunked(1000).forEach { Log.println(priority, tag, it) }
        try {
            text.chunked(8000).forEach { nativeLog(priority, tag, it) }
        } catch (_: Throwable) {
            // File logging must never replace or interrupt the host exception.
        }
    }

    /** Use the receiver of the same application lifecycle method as upstream XA. */
    private fun startHost(app: Application, hostType: Class<*>, pkg: String, processName: String, apkPath: String) {
        if (!hostType.isInstance(app) || app.packageName != pkg) return
        if (!started.compareAndSet(false, true)) return
        try {
            log(Log.INFO, TAG, "XA accepted host application: ${app.javaClass.name}")
            MainHook().initializeHost(app, processName, apkPath)
        } catch (t: Throwable) {
            log(Log.ERROR, TAG, "XA host bootstrap failed", t)
        }
    }

    private fun prepareHost(app: Application, pkg: String, processName: String, apkPath: String) {
        if (app.packageName != pkg || !prepared.compareAndSet(false, true)) return
        lifecycleApplication = app
        try {
            val hostType = app.classLoader.loadClass(BaseApplicationImpl)
            check(Application::class.java.isAssignableFrom(hostType)) { "XA host class is not an Application" }
            if (hostType.isInstance(app)) {
                startHost(app, hostType, pkg, processName, apkPath)
                return
            }
            // A wrapper is not a valid substitute for the actual XA host.
            // Wait for the original BaseApplicationImpl.onCreate receiver, as upstream XA did.
            log(Log.INFO, TAG, "XA wrapper ${app.javaClass.name}; waiting for $BaseApplicationImpl.onCreate")
            val onCreate = hostType.getDeclaredMethod("onCreate")
            check(onCreate.returnType == Void.TYPE && !Modifier.isStatic(onCreate.modifiers) &&
                !Modifier.isAbstract(onCreate.modifiers)) { "Unsupported host onCreate signature" }
            onCreate.isAccessible = true
            onCreate.hookBefore { param ->
                val receiver = param.thisObject as? Application ?: return@hookBefore
                startHost(receiver, hostType, pkg, processName, apkPath)
            }
        } catch (t: Throwable) {
            log(Log.ERROR, TAG, "XA host lifecycle unavailable; business initialization skipped", t)
        }
    }

    @Keep @JvmStatic
    fun init(processName: String, dataDir: String, apkPath: String, enableTrace: Boolean) {
        val pkg = processName.substringBefore(':')
        if (pkg !in setOf("com.tencent.mobileqq", "com.tencent.tim")) return
        if (processName != pkg && processName != "$pkg:tool") return
        if (Build.VERSION.SDK_INT < 28 || !installed.compareAndSet(false, true)) return
        traceEnabled = enableTrace
        try {
            check(nativeArtInit()) { "ART initialization failed" }
            val method = Instrumentation::class.java.getDeclaredMethod("callApplicationOnCreate", Application::class.java)
            method.hookBefore { param ->
                val app = param.args.getOrNull(0) as? Application ?: return@hookBefore
                prepareHost(app, pkg, processName, apkPath)
            }
            method.hookAfter { param ->
                val app = param.args.getOrNull(0) as? Application ?: return@hookAfter
                if (app.packageName == pkg && prepared.get() && !started.get()) {
                    log(Log.WARN, TAG, "XA compatible host callback not observed during Application.onCreate; XA remains inactive until a valid receiver is available")
                }
            }
            log(Log.INFO, TAG, "bootstrap registered: $processName")
        } catch (t: Throwable) {
            log(Log.ERROR, TAG, "XA standalone bootstrap unavailable", t)
        }
    }
}
