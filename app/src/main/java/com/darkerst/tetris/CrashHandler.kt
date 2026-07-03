package com.darkerst.tetris

import android.content.Context
import android.content.Intent
import android.os.Process
import android.util.Log
import kotlin.system.exitProcess

object CrashHandler {
    private const val PREFS_NAME = "crash_prefs"
    private const val KEY_TRACE = "last_crash_trace"

    fun install(context: Context) {
        val appContext = context.applicationContext

        Thread.setDefaultUncaughtExceptionHandler { _, throwable ->
            try {
                val trace = Log.getStackTraceString(throwable)
                appContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_TRACE, trace)
                    .commit()

                val restartIntent = Intent(appContext, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                }
                appContext.startActivity(restartIntent)
            } catch (_: Throwable) {
                // fall through to kill below
            } finally {
                Process.killProcess(Process.myPid())
                exitProcess(1)
            }
        }
    }

    fun getLastCrash(context: Context): String? =
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_TRACE, null)

    fun clearLastCrash(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_TRACE)
            .apply()
    }
}
