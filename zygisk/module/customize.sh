#!/system/bin/sh
[ "$BOOTMODE" = true ] || abort "Install in KernelSU or a compatible root manager"
[ "$ARCH" = arm64 ] || abort "XA preview requires ARM64"
[ "$API" -ge 28 ] || abort "XA preview requires Android 9 or newer"
[ -s "$MODPATH/payload.apk" ] || abort "Missing XA APK"
[ -s "$MODPATH/zygisk/arm64-v8a.so" ] || abort "Missing ARM64 loader"
set_perm_recursive "$MODPATH" 0 0 0755 0644
# Allow Zygote to read the module folder through getModuleDir when supported.
chcon -R u:object_r:system_file:s0 "$MODPATH" 2>/dev/null || ui_print "Note: module context could not be set"
chcon u:object_r:system_lib_file:s0 "$MODPATH/zygisk/arm64-v8a.so" 2>/dev/null || true
ui_print "XA 3.0.37 Zygisk preview"
ui_print "Disable original XAutoDaily LSPosed scope before using."
ui_print "Reboot after installation. ARM64 QQ/TIM only."
