package me.teble.xposed.autodaily.hook

import me.teble.xposed.autodaily.zygisk.findMethod
import me.teble.xposed.autodaily.zygisk.hookAfter
import me.teble.xposed.autodaily.activity.common.MainActivity

object ModuleHook {

    fun hookSelf() {
        findMethod(MainActivity::class.java) { name == "isEnabled" }.hookAfter {
            it.result = true
        }
    }


}