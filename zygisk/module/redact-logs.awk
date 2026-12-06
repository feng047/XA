# Strict diagnostic export: unknown lines fail closed, including old unlabelled payload fragments.
{
  line=$0; prefix=""; body=line
  if (prefix=="" && match(line, /^[0-9-]+T[0-9:.]+ [0-9]+ XALog: /)) { prefix=substr(line,1,RLENGTH); body=substr(line,RLENGTH+1) }
  if (prefix=="" && match(line, /^[0-9-]+ [0-9:.]+ [VDIWEF] pid=[0-9]+ tid=[0-9]+ /)) { prefix=substr(line,1,RLENGTH); body=substr(line,RLENGTH+1) }
  if (prefix=="" && match(line, /^[0-9-]+ [0-9:.]+ +[0-9]+ +[0-9]+ [VDIWEF] (AndroidRuntime|libc|DEBUG|XALog|XA-Zygisk|ZygiskEntry|ZygiskHookBridge) *: /)) { prefix=substr(line,1,RLENGTH); body=substr(line,RLENGTH+1) }
  if (prefix=="" && line ~ /^(===== XA Zygisk diagnostic report [0-9-]+ [0-9:]+ =====)$/) { print line; next }
  if (prefix=="" && line ~ /^(===== (Android crash buffer \(recent, includes other apps\)|Recent XA \/ runtime logcat|Persisted per-user XA logs|events|business|debug|end of report) =====)$/) { print line; next }
  if (prefix=="" && line ~ /^(===== user=[0-9]+ package=com\.tencent\.(mobileqq|tim) uid=[0-9]+ =====)$/) { print line; next }
  if (prefix=="" && line ~ /^(\[Device\] [A-Za-z0-9 _.-]+)$/) { print line; next }
  if (prefix=="" && line ~ /^(\[Android\] [0-9.]+ SDK=[0-9]+)$/) { print line; next }
  if (prefix=="" && line ~ /^(\[Kernel\] [A-Za-z0-9_.-]+ pageSize=([0-9]+|unknown))$/) { print line; next }
  if (prefix=="" && line ~ /^(\[SELinux\] (Enforcing|Permissive|unknown))$/) { print line; next }
  if (prefix=="" && line ~ /^(id=xa_zygisk)$/) { print line; next }
  if (prefix=="" && line ~ /^(name=XA Zygisk \(XAutoDaily\))$/) { print line; next }
  if (prefix=="" && line ~ /^(version=3\.0\.37-z0\.[0-9]+)$/) { print line; next }
  if (prefix=="" && line ~ /^(versionCode=[0-9]+)$/) { print line; next }
  if (prefix=="" && line ~ /^(\[(Detailed logging|Runtime trace)\])$/) { print line; next }
  if (prefix=="" && line ~ /^(enabled|disabled)$/) { print line; next }
  if (prefix=="" && line ~ /^(\[Files collected: [0-9]+\])$/) { print line; next }
  if (prefix=="" && line ~ /^(\[App\/user scopes inspected: [0-9]+\])$/) { print line; next }
  if (prefix=="" && line ~ /^( *versionName=[0-9.]+)$/) { print line; next }
  if (prefix=="" && line ~ /^(----- \/data\/user\/[0-9]+\/com\.tencent\.(mobileqq|tim)\/(xa-zygisk-logs\/com_tencent_(mobileqq|tim)(_tool)?\.(events|debug)\.log(\.[123])?|files\/xa_log\/(log\.txt|log_[0-9T:.-]+\.log)) \(last 256 KiB\) -----)$/) { print line; next }
  if (prefix=="" && line ~ /^(\[Privacy filter active; unknown content omitted\])$/) { print line; next }
  if (body ~ /^[ \t]*at [A-Za-z_$][A-Za-z0-9_.$]*\(([A-Za-z0-9_$]+\.(java|kt):[0-9]+|Native Method|Unknown Source(:[0-9]+)?|[A-Za-z0-9_$]+:[0-9]+)\)$/) { print prefix body; next }
  if (body ~ /^[ \t]*\.\.\. [0-9]+ more$/) { print prefix body; next }
  if (body ~ /^(FATAL EXCEPTION: (main|Thread-[0-9]+)|Process: com\.tencent\.(mobileqq|tim)(:tool)?, PID: [0-9]+)$/) { print prefix body; next }
  if (body ~ /^Fatal signal [0-9]+ \(SIG[A-Z]+\), code -?[0-9]+ \([A-Z_]+\) in tid [0-9]+ \([A-Za-z0-9_.:-]+\), pid [0-9]+ \([A-Za-z0-9_.:-]+\)$/) { print prefix body; next }
  if (body ~ /^crash_dump helper failed to exec, or was killed$/) { print prefix body; next }
  if (body ~ /^[ \t]*#[0-9]+ pc [0-9a-fA-F]+ +(\/[A-Za-z0-9_.\/+-]+)?( \([A-Za-z0-9_.$+ -]+\))?$/) { print prefix body; next }
  if (body ~ /^\[XA-Zygisk\] (XA accepted host application: com\.tencent\.common\.app\.BaseApplicationImpl|XA wrapper com\.tencent\.common\.app\.QFixApplicationImplProxy; waiting for com\.tencent\.common\.app\.BaseApplicationImpl\.onCreate|bootstrap registered: com\.tencent\.(mobileqq|tim)(:tool)?)$/) { print prefix body; next }
  if (body ~ /^XA accepted host application: com\.tencent\.common\.app\.BaseApplicationImpl$/) { print prefix body; next }
  if (body ~ /^XA wrapper com\.tencent\.common\.app\.QFixApplicationImplProxy; waiting for com\.tencent\.common\.app\.BaseApplicationImpl\.onCreate$/) { print prefix body; next }
  if (body ~ /^bootstrap registered: com\.tencent\.(mobileqq|tim)(:tool)?$/) { print prefix body; next }
  if (body ~ /^art_hook_init: method_size=[0-9]+ entry_offset=[0-9]+ flags_offset=[0-9]+ api=[0-9]+$/) { print prefix body; next }
  if (body ~ /^register_hook_bridge_natives: ZygiskHookBridge natives registered$/) { print prefix body; next }
  if (body ~ /^ZygiskEntry\.nativeArtInit: ART hook engine ready$/) { print prefix body; next }
  if (body ~ /^XA settings entry: (registered|shown|removed|open requested|open failed|registration failed|view unavailable|attach failed)$/) { print prefix body; next }
  if (body ~ /^Java bootstrap returned$/) { print prefix body; next }
  if (body ~ /^startup process=com\.tencent\.(mobileqq|tim)(:tool)? user=[0-9]+ debug=[01]$/) { print prefix body; next }
  if (body ~ /^\[XA-Zygisk\] hooked #[0-9]+ [A-Za-z_$][A-Za-z0-9_.$]*$/) { print prefix body; next }
  if (body ~ /^hooked #[0-9]+ [A-Za-z_$][A-Za-z0-9_.$]*$/) { print prefix body; next }
  if (body ~ /^XA host bootstrap failed$/) { print prefix body; next }
  if (body ~ /^模块加载完毕$/) { print prefix body; next }
  if (body ~ /^资源注入成功$/) { print prefix body; next }
  if (body ~ /^Resources injection result: 资源注入成功$/) { print prefix body; next }
  if (body ~ /^injectRes$/) { print prefix body; next }
  if (body ~ /^inject servlet: class me\.teble\.xposed\.autodaily\.[A-Za-z0-9_.$]+$/) { print prefix body; next }
  if (body ~ /^没有找到类：[A-Za-z_$][A-Za-z0-9_.$]*$/) { print prefix body; next }
  if (body ~ /^任务调度器启动成功$/) { print prefix body; next }
  if (body ~ /^任务调度器存在任务：\[task_timer, check_update_task\]$/) { print prefix body; next }
  if (body ~ /^CoreService 进程已经启动，启动时间 -> [0-9T:.-]+$/) { print prefix body; next }
  if (body ~ /^定时执行$/) { print prefix body; next }
  if (body ~ /^conf length -> [0-9]+$/) { print prefix body; next }
  if (body ~ /^networkTime: [0-9]+$/) { print prefix body; next }
  if (body ~ /^重复请求次数 -> [0-9]+$/) { print prefix body; next }
  if (body ~ /^开始执行请求$/) { print prefix body; next }
  if (body ~ /^header 头构造完毕$/) { print prefix body; next }
  if (body ~ /^cookie 构造完毕$/) { print prefix body; next }
  if (body ~ /^\[XA level task: (video|short_drama|novel) (request|accepted|interrupted|timeout|failed|incompatible)\]$/) { print prefix body; next }
  if (body ~ /^\[XA vip signin: (query|sign|signed|already_signed|interrupted|unknown_status|timeout|failed|incompatible)\]$/) { print prefix body; next }
  if (body ~ /^\[XA task compatibility: (video|short_drama|novel|vip_signin|unknown) manual_required\]$/) { print prefix body; next }
  if (body ~ /^\[XA task diagnostic: (empty_requests|missing_response|invalid_response|function_failed|message_timeout|message_failed)\]$/) { print prefix body; next }
  if (body ~ /^\[XA vip diagnostic: (setup|query|sign|verify) (transport_rejected|empty_reply|service_rejected|command_mismatch|missing_body|empty_body|missing_status|missing_result|exception)\]$/) { print prefix body; next }
  if (body ~ /^\[XA log: (write_failed|output_failed)\]$/) { print prefix body; next }
  if (body ~ /^\[XA trace: id=[0-9]{1,3} parent=[0-9]{1,3} stage=(task_function|task_http|prepare|function_call|http_call|callback) phase=(start|end result=(returned|failed|exception) ms=[0-9]{1,9})\]$/) { print prefix body; next }
  if (body ~ /^\[XA scheduler: submission_rejected\]$/) { print prefix body; next }
  if (body ~ /^\[private log omitted\]$/) { print prefix body; next }
  if (body ~ /^\[task status: (success|failure|start|interrupted)\]$/) { print prefix body; next }
  if (body ~ /^\[account ending [0-9][0-9][0-9][0-9]\]$/) { print prefix body; next }
  if (match(body, /^[ \t]*(Caused by: |Suppressed: )?[A-Za-z_$][A-Za-z0-9_.$]*(Exception|Error|Throwable)(:|$)/)) { v=substr(body,1,RLENGTH); sub(/:$/, "", v); print prefix v; next }
  if (tolower(body) ~ /^(uin|qq|account|qq账号|qq号|账号)[ \t]*[:=：][ \t]*[oo]?[0-9][0-9][0-9][0-9][0-9]+$/) { print prefix "[account ending " substr(body,length(body)-3) "]"; next }
  if (body ~ /^任务/ && body ~ /执行失败/) { print prefix "[task status: failure]"; next }
  if (body ~ /^任务/ && body ~ /执行成功/) { print prefix "[task status: success]"; next }
  if (body ~ /任务执行中断/) { print prefix "[task status: interrupted]"; next }
  if (line=="") { print ""; next }
  print prefix "[private log omitted]"
}
