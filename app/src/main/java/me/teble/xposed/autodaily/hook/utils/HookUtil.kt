package me.teble.xposed.autodaily.hook.utils

private val flags = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()
fun isInjector(flag: String): Boolean = flag.isNotEmpty() && !flags.add(flag)
