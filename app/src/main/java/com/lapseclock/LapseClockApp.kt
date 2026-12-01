package com.lapseclock

import android.app.Application

class LapseClockApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // 尽早装上，App 启动阶段（含夜里自动合成）的异常也能留下记录
        CrashLog.install(this)
    }
}
