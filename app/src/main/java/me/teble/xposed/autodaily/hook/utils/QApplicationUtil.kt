package me.teble.xposed.autodaily.hook.utils

import com.tencent.common.app.AppInterface
import com.tencent.common.app.BaseApplicationImpl
import com.tencent.mobileqq.app.QQAppInterface
import com.tencent.qphone.base.remote.ToServiceMsg
import me.teble.xposed.autodaily.config.MsfServiceSdk
import me.teble.xposed.autodaily.hook.base.ProcUtil
import me.teble.xposed.autodaily.hook.base.hostApp
import me.teble.xposed.autodaily.hook.base.load
import me.teble.xposed.autodaily.utils.invoke
import mqq.app.AppRuntime

object QApplicationUtil {

    // Do not resolve a host object or account runtime during class initialization.
    // An unavailable runtime must not poison QApplicationUtil for the entire process.
    val application: BaseApplicationImpl
        get() = hostApp as? BaseApplicationImpl
            ?: error("XA host application is not compatible: ${hostApp.javaClass.name}")
    val appRuntime: AppRuntime
        get() = checkNotNull(application.waitAppRuntime(null)) { "XA account runtime unavailable" }

    val appInterface: AppInterface
        get() {
            check(ProcUtil.isMain) { "appInterface is not available in ${ProcUtil.procName}" }
            return appRuntime as? QQAppInterface
                ?: error("XA QQAppInterface unavailable for current runtime")
        }

    val currentUin: Long inline get() = appRuntime.longAccountUin
    private val msf: Any get() = load(MsfServiceSdk)!!.invoke("get")!!

    fun send(toServiceMsg: ToServiceMsg) {
        msf.invoke("sendMsg", toServiceMsg)
    }

    fun isNtQQ(): Boolean {
        return load("com.tencent.qqnt.base.BaseActivity") != null
    }
}