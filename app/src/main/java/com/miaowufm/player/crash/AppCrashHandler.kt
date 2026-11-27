package com.miaowufm.player.crash

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.system.exitProcess

/**
 * 全局崩溃接管：主进程发生未捕获异常时保存完整堆栈，并打开独立 :crash 进程中的日志页。
 * 独立进程不会执行播放器、网络和缓存初始化，因此主进程退出后日志页仍可继续显示。
 */
object AppCrashHandler {
    private const val CRASH_FILE = "last_crash.txt"
    private val handling = AtomicBoolean(false)

    fun install(application: Application) {
        if (isCrashProcess(application)) return
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            if (!handling.compareAndSet(false, true)) {
                previous?.uncaughtException(thread, throwable)
                return@setDefaultUncaughtExceptionHandler
            }
            runCatching {
                val log = buildCrashLog(application, thread, throwable)
                application.openFileOutput(CRASH_FILE, Context.MODE_PRIVATE).bufferedWriter().use { it.write(log) }
                application.startActivity(
                    Intent(application, CrashLogActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
                    }
                )
                Thread.sleep(380L)
            }
            Process.killProcess(Process.myPid())
            exitProcess(10)
        }
    }

    fun isCrashProcess(context: Context): Boolean {
        val processName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            Application.getProcessName()
        } else {
            val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            manager?.runningAppProcesses?.firstOrNull { it.pid == Process.myPid() }?.processName.orEmpty()
        }
        return processName.endsWith(":crash")
    }

    fun readLastCrash(context: Context): String = runCatching {
        context.openFileInput(CRASH_FILE).bufferedReader().use { it.readText() }
    }.getOrDefault("未读取到崩溃日志。")

    fun clearLastCrash(context: Context) {
        runCatching { context.deleteFile(CRASH_FILE) }
    }

    private fun buildCrashLog(application: Application, thread: Thread, throwable: Throwable): String {
        val stack = StringWriter().also { writer -> throwable.printStackTrace(PrintWriter(writer)) }.toString()
        val packageInfo = runCatching {
            application.packageManager.getPackageInfo(application.packageName, 0)
        }.getOrNull()
        val versionName = packageInfo?.versionName.orEmpty()
        val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            packageInfo?.longVersionCode ?: 0L
        } else {
            @Suppress("DEPRECATION")
            (packageInfo?.versionCode ?: 0).toLong()
        }
        return buildString {
            appendLine("喵呜FM 崩溃日志")
            appendLine("时间：${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())}")
            appendLine("版本：$versionName ($versionCode)")
            appendLine("线程：${thread.name}")
            appendLine("设备：${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("系统：Android ${Build.VERSION.RELEASE} / API ${Build.VERSION.SDK_INT}")
            appendLine("ABI：${Build.SUPPORTED_ABIS.joinToString()}")
            appendLine()
            append(stack)
        }
    }
}
