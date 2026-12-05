package me.teble.xposed.autodaily.utils

import android.content.Context
import android.os.Process
import me.teble.xposed.autodaily.hook.base.modulePath
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipFile

object NativeUtil {
    /** Extract XA's own library from the exact cached payload, not the host's loader. */
    fun getNativeLibrary(context: Context, libName: String): File {
        require(libName == "xa_native")
        check(Process.is64Bit()) { "XA Zygisk preview requires a 64-bit process" }
        val dir = File(context.filesDir, "xa_lib")
        check(dir.isDirectory || dir.mkdirs()) { "cannot prepare XA native directory" }
        val apk = File(modulePath)
        val dest = File(dir, "lib${libName}-${apk.nameWithoutExtension}.so")
        val tmp = File.createTempFile("xa-native-", ".tmp", dir)
        try {
            ZipFile(apk).use { zip ->
                val entry = zip.getEntry("lib/arm64-v8a/lib$libName.so") ?: error("XA native library missing")
                FileOutputStream(tmp).use { out ->
                    check(tmp.setReadOnly()) { "cannot mark XA native file read-only" }
                    zip.getInputStream(entry).use { it.copyTo(out) }
                    out.fd.sync()
                }
                check(entry.size == tmp.length()) { "XA native library truncated" }
            }
            check(tmp.renameTo(dest)) { "cannot publish XA native library" }
            return dest
        } finally {
            tmp.delete()
        }
    }
}
