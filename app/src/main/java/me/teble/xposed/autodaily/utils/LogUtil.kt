package me.teble.xposed.autodaily.utils

import android.util.Log
import me.teble.xposed.autodaily.zygisk.HookBridge
import me.teble.xposed.autodaily.BuildConfig
import me.teble.xposed.autodaily.hook.base.ProcUtil
import me.teble.xposed.autodaily.hook.base.hostInit
import me.teble.xposed.autodaily.hook.config.Config
import me.teble.xposed.autodaily.ui.ConfUnit
import java.time.LocalDateTime

object LogUtil {
    private const val tagName = "XALog"
    private const val maxLength = 2000
    private val pid by lazy { ProcUtil.mPid }
    private val toXposed: Boolean get() = Config.isInit && ConfUnit.logToXposed
    private val enableDebug get() = BuildConfig.DEBUG || Config.isInit && ConfUnit.enableDebugLog

    private fun doLog(
        f: (String, String) -> Unit,
        msg: String?,
        e: Throwable?,
        forceLogcat: Boolean = false,
    ) {
        val str = LogPrivacy.redact(buildString {
            msg?.let { append(it) }
            e?.let { append("\n").append(it.stackTraceToString()) }
        })
        str.chunked(maxLength).forEach { part ->
            if (hostInit) {
                try {
                    FileUtil.appendLog("${LocalDateTime.now()} $pid $tagName: $part\n")
                } catch (_: Exception) {
                    // Diagnostics must not abort host operations; never print raw paths/payloads.
                    Log.w(tagName, "[XA log: write_failed]")
                }
            }
            try {
                if (!forceLogcat && toXposed) HookBridge.log("$tagName : $part") else f(tagName, part)
            } catch (_: Exception) {
                Log.w(tagName, "[XA log: output_failed]")
            }
        }
    }

    @JvmStatic
    fun log(msg: String) {
        i(msg)
    }

    @JvmStatic
    fun d(msg: String) {
        if (enableDebug) doLog(Log::d, msg, null)
    }

    @JvmStatic
    fun i(msg: String) {
        doLog(Log::i, msg, null)
    }

    // Trace records also use the same persistent, sanitized log path.
    internal fun trace(msg: String) { doLog(Log::i, msg, null, forceLogcat = true) }

    @JvmStatic
    fun w(msg: String) {
        doLog(Log::w, msg, null)
    }

    @JvmStatic
    fun e(t: Throwable, msg: String = "") {
        doLog(Log::e, msg, t)
    }

    @JvmStatic
    fun printStackTrace(e: Throwable = RuntimeException("---getStackTrace---")) {
        d(e.stackTraceToString())
    }
}