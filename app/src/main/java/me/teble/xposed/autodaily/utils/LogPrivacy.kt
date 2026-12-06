package me.teble.xposed.autodaily.utils

/** Privacy-first diagnostics: retain only recognized diagnostic shapes, never raw payloads. */
object LogPrivacy {
    private const val omitted = "[private log omitted]"
    private val prefixes = listOf(
        Regex("^[0-9-]+T[0-9:.]+ [0-9]+ XALog: "),
        Regex("^[0-9-]+ [0-9:.]+ [VDIWEF] pid=[0-9]+ tid=[0-9]+ "),
        Regex("^[0-9-]+ [0-9:.]+ +[0-9]+ +[0-9]+ [VDIWEF] (AndroidRuntime|libc|DEBUG|XALog|XA-Zygisk|ZygiskEntry|ZygiskHookBridge) *: ")
    )
    private val safe = listOf(
        Regex("\\[XA trace: id=[0-9]{1,3} parent=[0-9]{1,3} stage=(task_function|task_http|prepare|function_call|http_call|callback) phase=(start|end result=(returned|failed|exception) ms=[0-9]{1,9})\\]"),
        Regex("[ \\t]*at [A-Za-z_\$][A-Za-z0-9_.\$]*\\(([A-Za-z0-9_\$]+\\.(java|kt):[0-9]+|Native Method|Unknown Source(:[0-9]+)?|[A-Za-z0-9_\$]+:[0-9]+)\\)"),
        Regex("[ \\t]*\\.\\.\\. [0-9]+ more"),
        Regex("(FATAL EXCEPTION: (main|Thread-[0-9]+)|Process: com\\.tencent\\.(mobileqq|tim)(:tool)?, PID: [0-9]+)"),
        Regex("Fatal signal [0-9]+ \\(SIG[A-Z]+\\), code -?[0-9]+ \\([A-Z_]+\\) in tid [0-9]+ \\([A-Za-z0-9_.:-]+\\), pid [0-9]+ \\([A-Za-z0-9_.:-]+\\)"),
        Regex("crash_dump helper failed to exec, or was killed"),
        Regex("[ \\t]*#[0-9]+ pc [0-9a-fA-F]+ +(/[A-Za-z0-9_./+-]+)?( \\([A-Za-z0-9_.\$+ -]+\\))?"),
        Regex("\\[XA-Zygisk\\] (XA accepted host application: com\\.tencent\\.common\\.app\\.BaseApplicationImpl|XA wrapper com\\.tencent\\.common\\.app\\.QFixApplicationImplProxy; waiting for com\\.tencent\\.common\\.app\\.BaseApplicationImpl\\.onCreate|bootstrap registered: com\\.tencent\\.(mobileqq|tim)(:tool)?)"),
        Regex("XA accepted host application: com\\.tencent\\.common\\.app\\.BaseApplicationImpl"),
        Regex("XA wrapper com\\.tencent\\.common\\.app\\.QFixApplicationImplProxy; waiting for com\\.tencent\\.common\\.app\\.BaseApplicationImpl\\.onCreate"),
        Regex("bootstrap registered: com\\.tencent\\.(mobileqq|tim)(:tool)?"),
        Regex("art_hook_init: method_size=[0-9]+ entry_offset=[0-9]+ flags_offset=[0-9]+ api=[0-9]+"),
        Regex("register_hook_bridge_natives: ZygiskHookBridge natives registered"),
        Regex("ZygiskEntry\\.nativeArtInit: ART hook engine ready"),
        Regex("Java bootstrap returned"),
        Regex("XA settings entry: (registered|shown|removed|open requested|open failed|registration failed|view unavailable|attach failed)"),
        Regex("startup process=com\\.tencent\\.(mobileqq|tim)(:tool)? user=[0-9]+ debug=[01]"),
        Regex("\\[XA-Zygisk\\] hooked #[0-9]+ [A-Za-z_\$][A-Za-z0-9_.\$]*"),
        Regex("hooked #[0-9]+ [A-Za-z_\$][A-Za-z0-9_.\$]*"),
        Regex("XA host bootstrap failed"),
        Regex("模块加载完毕"),
        Regex("资源注入成功"),
        Regex("Resources injection result: 资源注入成功"),
        Regex("injectRes"),
        Regex("inject servlet: class me\\.teble\\.xposed\\.autodaily\\.[A-Za-z0-9_.\$]+"),
        Regex("没有找到类：[A-Za-z_\$][A-Za-z0-9_.\$]*"),
        Regex("任务调度器启动成功"),
        Regex("任务调度器存在任务：\\[task_timer, check_update_task\\]"),
        Regex("CoreService 进程已经启动，启动时间 -> [0-9T:.-]+"),
        Regex("定时执行"),
        Regex("conf length -> [0-9]+"),
        Regex("networkTime: [0-9]+"),
        Regex("重复请求次数 -> [0-9]+"),
        Regex("开始执行请求"),
        Regex("header 头构造完毕"),
        Regex("cookie 构造完毕"),
        Regex("\\[XA task compatibility: (video|short_drama|novel|vip_signin|unknown) manual_required\\]"),
        Regex("\\[XA task diagnostic: (empty_requests|missing_response|invalid_response|function_failed|message_timeout|message_failed)\\]"),
        Regex("\\[XA level task: (video|short_drama|novel) (request|accepted|interrupted|timeout|failed|incompatible)\\]"),
        Regex("\\[XA vip signin: (query|sign|signed|already_signed|interrupted|unknown_status|timeout|failed|incompatible)\\]"),
        Regex("\\[XA vip diagnostic: (setup|query|sign|verify) (transport_rejected|empty_reply|service_rejected|command_mismatch|missing_body|empty_body|missing_status|missing_result|exception)\\]"),
        Regex("\\[XA log: (write_failed|output_failed)\\]"),
        Regex("\\[XA scheduler: submission_rejected\\]"),
        Regex("\\[private log omitted\\]"),
        Regex("\\[task status: (success|failure|start|interrupted)\\]"),
        Regex("\\[account ending [0-9][0-9][0-9][0-9]\\]")
    )
    private val exception = Regex("^[ \\t]*(Caused by: |Suppressed: )?[A-Za-z_\$][A-Za-z0-9_.\$]*(Exception|Error|Throwable)(:|\$)")
    private val account = Regex("^(uin|qq|account|QQ账号|QQ号|账号)[ \\t]*[:=：][ \\t]*[oO]?[0-9][0-9][0-9][0-9][0-9]+\$", RegexOption.IGNORE_CASE)

    fun line(input: String): String {
        val prefix = prefixes.firstNotNullOfOrNull { it.find(input)?.value }.orEmpty()
        val body = input.substring(prefix.length)
        val result = when {
            safe.any { it.matches(body) } -> body
            exception.containsMatchIn(body) -> exception.find(body)!!.value.trimEnd(':')
            account.matches(body) -> "[account ending ${body.takeLast(4)}]"
            body.startsWith("任务") && body.contains("执行失败") -> "[task status: failure]"
            body.startsWith("任务") && body.contains("执行成功") -> "[task status: success]"
            body.contains("任务执行中断") -> "[task status: interrupted]"
            else -> omitted
        }
        return prefix + result
    }
    fun redact(input: String): String = try {
        input.lineSequence().joinToString("\n") { line(it) }
    } catch (_: Throwable) { omitted }
}
