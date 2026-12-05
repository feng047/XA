package me.teble.xposed.autodaily.zygisk

import android.util.Log
import me.teble.xposed.autodaily.hook.base.hostClassLoader
import org.json.JSONArray
import org.json.JSONObject
import java.lang.reflect.Member
import java.lang.reflect.Method
import java.lang.reflect.Modifier

/** XA's subset of the former EzXHelper API, backed by the independent ART bridge. */
typealias Hooker = (HookParam) -> Unit

fun loadClass(name: String): Class<*> = hostClassLoader.loadClass(name)

fun findAllMethods(clazz: Class<*>, predicate: Method.() -> Boolean): List<Method> =
    clazz.declaredMethods.filter { it.predicate() }.onEach { it.isAccessible = true }

fun findMethod(clazz: Class<*>, predicate: Method.() -> Boolean): Method =
    findAllMethods(clazz, predicate).firstOrNull() ?: throw NoSuchMethodException(clazz.name)

fun findMethod(name: String, predicate: Method.() -> Boolean): Method = findMethod(loadClass(name), predicate)

val Method.emptyParam: Boolean get() = parameterTypes.isEmpty()
val Method.paramCount: Int get() = parameterTypes.size
val Method.isPublic: Boolean get() = Modifier.isPublic(modifiers)

fun Method.hookBefore(priority: Int = 50, callback: Hooker): Unhook =
    ZygiskHookBridge.hookBefore(this, priority, callback)
fun Method.hookAfter(priority: Int, callback: Hooker): Unhook =
    ZygiskHookBridge.hookAfter(this, priority, callback)
fun Method.hookAfter(callback: Hooker): Unhook = hookAfter(50, callback)
fun Iterable<Method>.hookAfter(priority: Int = 50, callback: Hooker): List<Unhook> =
    map { it.hookAfter(priority, callback) }
fun Method.hookReplace(priority: Int = 50, callback: (HookParam) -> Any?): Unhook =
    ZygiskHookBridge.hookReplace(this, priority) { callback(it) }

fun argTypes(vararg types: Class<*>): Array<out Class<*>> = types
fun Any.method(name: String, argTypes: Array<out Class<*>>): Method {
    var cls: Class<*>? = javaClass
    while (cls != null) {
        val current = cls
        try { return current.getDeclaredMethod(name, *argTypes).apply { isAccessible = true } }
        catch (_: NoSuchMethodException) { cls = current.superclass }
    }
    return javaClass.getMethod(name, *argTypes).apply { isAccessible = true }
}

fun buildJSONObject(block: JSONObject.() -> Unit): JSONObject = JSONObject().apply(block)
fun buildJSONArray(block: JSONArray.() -> Unit): JSONArray = JSONArray().apply(block)

object HookBridge {
    fun invokeOriginalMethod(method: Member, receiver: Any?, args: Array<Any?>): Any? =
        ZygiskHookBridge.invokeOriginal(method, receiver, args)
    fun log(text: String) { Log.i("XALog", text) }
}
