#!/system/bin/sh
# TCQT-inspired local diagnostic report. Only read known XA log files as their
# owning app UID, not as root. No uploads, credentials search or security hooks.
set -eu
umask 077
export PATH=/system/bin:/system/xbin:$PATH
module=/data/adb/modules/xa_zygisk
outdir=/sdcard/Download
[ -d "$outdir" ] || { echo '无法访问 Download 目录' >&2; exit 1; }
work=$(mktemp -d /data/local/tmp/xa-report.XXXXXX) || exit 1
trap 'rm -rf "$work"' EXIT
trap 'exit 1' HUP INT TERM
report="$work/report.txt"
filter="$module/redact-logs.awk"
[ -r "$filter" ] && command -v awk >/dev/null 2>&1 || { echo '隐私过滤器不可用，已取消导出' >&2; exit 1; }
[ "$(printf '%s\n' 'Cookie: test-secret' | awk -f "$filter")" = '[private log omitted]' ] || { echo '隐私过滤器自检失败，已取消导出' >&2; exit 1; }
# Read fixed file patterns only, after checking that su really dropped the UID.
# Do not read arbitrary paths or follow symlinks as root.
reader=$(cat <<'READER'
[ "$(id -u)" = "$expected" ] && [ "$expected" != 0 ] || exit 41
emit() {
    [ -f "$1" ] && [ ! -L "$1" ] || return 0
    [ "$count" -lt "$limit" ] || return 0
    count=$((count+1))
    printf '\n----- %s (last 256 KiB) -----\n' "$1"
    tail -c 262144 "$1" || echo '[read failed]'
    printf '\n'
}
# Current files and bounded rotated logs; do not export payloads, cache, or config.
for kind in events business debug; do
    echo "===== $kind ====="
    count=0; limit=8
    case "$kind" in
        events|debug)
            dir="$base/xa-zygisk-logs"
            if [ -d "$dir" ] && [ ! -L "$dir" ]; then
                for suffix in '' .1 .2 .3; do
                    for proc in "$procbase" "${procbase}_tool"; do
                        emit "$dir/$proc.$kind.log$suffix"
                    done
                done
            fi ;;
        business)
            dir="$base/files/xa_log"; limit=4
            if [ -d "$dir" ] && [ ! -L "$dir" ] && [ ! -L "$base/files" ]; then
                emit "$dir/log.txt"
                # Original XA rotates into log_<ISO timestamp>.log; only recent files.
                for f in $(ls -1t "$dir"/log_*.log 2>/dev/null | head -n 3); do
                    case "$f" in "$dir"/log_*.log) emit "$f" ;; esac
                done
            fi ;;
    esac
    echo "[Files collected: $count]"
done
READER
)
{
    echo "===== XA Zygisk diagnostic report $(date '+%F %T') ====="
    echo '[Privacy filter active; unknown content omitted]'
    echo "[Device] $(getprop ro.product.manufacturer) $(getprop ro.product.model)"
    echo "[Android] $(getprop ro.build.version.release) SDK=$(getprop ro.build.version.sdk)"
    echo "[Kernel] $(uname -r) pageSize=$(getconf PAGE_SIZE 2>/dev/null || echo unknown)"
    echo "[SELinux] $(getenforce 2>/dev/null || echo unknown)"
    cat "$module/module.prop" 2>/dev/null || true
    echo '[Detailed logging]'
    if [ -f "$module/debug.enable" ]; then echo enabled; else echo disabled; fi
    echo '[Runtime trace]'
    if [ -f "$module/trace.enable" ]; then echo enabled; else echo disabled; fi
    echo '===== Android crash buffer (recent, includes other apps) ====='
    logcat -b crash -d -v threadtime -t 4000 2>&1 || echo '[crash buffer unavailable]'
    echo '===== Recent XA / runtime logcat ====='
    logcat -b main -b system -d -v threadtime -t 20000 -s 'XALog:V' 'XA-Zygisk:V' 'ZygiskEntry:V' 'ZygiskHookBridge:V' 'AndroidRuntime:E' 'libc:F' 'DEBUG:V' 2>&1 || echo '[logcat unavailable]'
    echo '===== Persisted per-user XA logs ====='
    users=$(pm list users 2>/dev/null | sed -n 's/.*UserInfo{\([0-9][0-9]*\):.*/\1/p' | sort -nu)
    [ -n "$users" ] || echo '[User enumeration failed; logcat still included]'
    scopes=0
    for user in $users; do
        case "$user" in ''|*[!0-9]*) continue ;; esac
        [ "$user" -le 21474 ] 2>/dev/null || continue
        for pkg in com.tencent.mobileqq com.tencent.tim; do
            # Exact package match; get the full per-user app UID from PackageManager.
            appuid=$(pm list packages -U --user "$user" "$pkg" 2>/dev/null | awk -v pkg="package:$pkg" '$1==pkg { for(i=2;i<=NF;i++) if($i~/^uid:[0-9]+$/){sub(/^uid:/,"",$i); print $i; exit} }')
            case "$appuid" in ''|*[!0-9]*) continue ;; esac
            [ "$appuid" -le 2147483647 ] 2>/dev/null || continue
            [ $((appuid / 100000)) -eq "$user" ] && [ $((appuid % 100000)) -ge 10000 ] || continue
            if [ "$scopes" -ge 12 ]; then echo '[Report scope limit reached: 12 installed app/user pairs]'; break 2; fi
            scopes=$((scopes+1))
            echo "===== user=$user package=$pkg uid=$appuid ====="
            dumpsys package "$pkg" 2>/dev/null | grep -m1 versionName || true
            procbase=$(printf '%s' "$pkg" | tr '.' '_')
            if ! timeout 8 su "$appuid" -c "expected=$appuid; base=/data/user/$user/$pkg; procbase=$procbase; $reader"; then
                echo '[Persisted logs unavailable: UID switch, SELinux or read timeout; use original XA log export if needed.]'
            fi
        done
    done
    echo "[App/user scopes inspected: $scopes]"
    echo '===== end of report ====='
} 2>&1 | awk -f "$filter" > "$report" || { echo '脱敏失败，未导出原始日志' >&2; exit 1; }
out="$outdir/XA-private-report-$(date +%Y%m%d-%H%M%S)-$$.txt"
# Exclusive creation: do not overwrite an existing destination.
if ! (set -C; cat "$report" > "$out"); then
    echo '导出失败，请检查 Download 目录权限' >&2; exit 1
fi
printf '已导出诊断报告：%s\n已过滤敏感及未知内容；仍请在分享前检查。\n' "$out"
