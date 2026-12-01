package com.lapseclock

import android.content.Context
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 进程级异常记录。
 *
 * 未捕获异常先写进 `filesDir/crash.log` 再交回系统默认处理器：崩溃行为不变，
 * 但下次打开 App 能在设置页「诊断」里看到现场。夜里无人值守时尤其需要，
 * 出问题后不必非得连 adb 才能知道崩在哪。
 */
object CrashLog {

    private const val TAG = "LapseClock"
    private const val FILE_NAME = "crash.log"
    private const val MAX_BYTES = 64 * 1024L
    private val timeFmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

    @Volatile
    private var installed = false

    /** 在 Application.onCreate 里调用一次 */
    fun install(context: Context) {
        if (installed) return
        installed = true
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { record(app, thread, error) }
            if (previous != null) {
                previous.uncaughtException(thread, error)
            } else {
                android.os.Process.killProcess(android.os.Process.myPid())
            }
        }
    }

    private fun record(context: Context, thread: Thread, error: Throwable) {
        Log.e(TAG, "未捕获异常（线程 ${thread.name}）", error)
        val file = File(context.filesDir, FILE_NAME)
        // 只保留最近一份现场，避免日志无限增长把用户空间吃满
        if (file.length() > MAX_BYTES) file.delete()
        file.appendText(
            buildString {
                append(timeFmt.format(Date()))
                append("  线程: ").append(thread.name).append('\n')
                append(Log.getStackTraceString(error)).append("\n\n")
            }
        )
    }

    /** 读出全部记录；没有则返回 null */
    fun read(context: Context): String? = runCatching {
        File(context.filesDir, FILE_NAME)
            .takeIf { it.isFile && it.length() > 0L }
            ?.readText()
    }.getOrNull()

    fun clear(context: Context) {
        runCatching { File(context.filesDir, FILE_NAME).delete() }
    }
}
