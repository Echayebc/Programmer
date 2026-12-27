package com.programmer.assistant.utils

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File

/**
 * Helper to store downloaded APKs in a FileProvider-accessible folder and launch Android's installer.
 */
object ApkInstaller {

    fun getApkOutputDir(context: Context): File {
        val extBase = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        val dir = if (extBase != null) {
            File(extBase, "apks")
        } else {
            File(context.cacheDir, "apks")
        }
        dir.mkdirs()
        return dir
    }

    /**
     * Launches the system APK installer, or opens the "Install unknown apps" permission screen
     * if permission is not yet granted. Returns a status message in Arabic.
     */
    fun launchInstall(context: Context, apkFile: File): Pair<Boolean, String> {
        if (!apkFile.exists()) {
            return false to "ملف APK غير موجود على الهاتف، أعد التحميل."
        }

        return try {
            if (!context.packageManager.canRequestPackageInstalls()) {
                val permIntent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(permIntent)
                false to "اسمح للتطبيق بتثبيت التطبيقات من هذا المصدر ثم اضغط زر «تثبيت APK»."
            } else {
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    apkFile
                )
                val installIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(installIntent)
                true to "تم فتح مثبت النظام لتثبيت ${apkFile.name}."
            }
        } catch (_: Exception) {
            false to "تعذر فتح المثبت تلقائياً. تجد الملف في: ${apkFile.name}"
        }
    }
}
