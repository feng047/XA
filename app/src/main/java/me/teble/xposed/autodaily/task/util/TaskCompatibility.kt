package me.teble.xposed.autodaily.task.util

/** Static route capability allowlist; no network calls or account data. */
object TaskCompatibility {
    const val MANUAL_REQUIRED = "当前模块缺少此任务执行器，请在QQ官方页面手动完成"
    const val UNSUPPORTED_CODE = 501
    // Keep this allowlist in sync with FuncTaskReqUtil. Never invoke arbitrary methods from configuration.
    private val supportedRoutes = setOf(
        "xa://FavoriteManager/favoriteAllVoter",
        "xa://FavoriteManager/favorite",
        "xa://SendMessageManager/sendMessage/friend",
        "xa://SendMessageManager/sendMessage/group",
        "xa://GroupSignInManager/signIn",
        "xa://PublicAccountManager/vipPublicAccountSignIn",
        "xa://YunDongStepsManager/reportSteps",
        "xa://QZIntimateSpaceManager/doCheckInRequest",
        "xa://LevelTaskManager/syncSignIn1117",
        "xa://LevelTaskManager/syncCompleteVideo0720",
        "xa://LevelTaskManager/syncCompleteVideo0730",
        "xa://LevelTaskManager/syncCompleteRead0916"
    )
    fun route(url: String): String = url.substringBefore('?')
    // Unresolved template paths are checked after expansion by executor, not blocked early.
    fun unsupportedTask(url: String, expanded: Boolean = false): String? {
        val path = route(url)
        if (path in supportedRoutes) return null
        if (!expanded && (path.contains('$') || path.contains('{'))) return null
        return "unknown"
    }
    fun diagnostic(task: String): String? = when (task) {
        "video", "short_drama", "novel", "vip_signin", "unknown" -> "[XA task compatibility: $task manual_required]"
        else -> null
    }
}
