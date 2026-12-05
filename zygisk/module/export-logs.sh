#!/system/bin/sh
# Export bounded XA-tag logcat only; never traverse application-controlled files as root.
umask 077
outdir=/sdcard/Download
[ -d "$outdir" ] || { echo '无法访问 Download 目录' >&2; exit 1; }
tmp=$(mktemp /data/local/tmp/xa-log.XXXXXX) || exit 1
trap 'rm -f "$tmp"' EXIT HUP INT TERM
if ! logcat -b main -b system -d -v threadtime -t 15000 -s XA-Zygisk:V > "$tmp"; then
 echo '日志读取失败' >&2; exit 1
fi
out="$outdir/XA-debug-$(date +%Y%m%d-%H%M%S)-$$.txt"
cp "$tmp" "$out" || { echo '导出失败，请使用 Termux logcat' >&2; exit 1; }
printf '已导出 XA 标签日志（所有用户）：%s\n' "$out"
