package com.orbiter.app

import android.app.Application
import android.util.Log
import dagger.hilt.android.HiltAndroidApp
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Adds a crash handler that writes the full stack trace to internal storage.
 *
 * A device cannot hand us logcat, and an exception thrown inside a coroutine reaches the
 * user as "the app closed" with no message. This turns that into a file the user can copy.
 * It also logs every uncaught exception before delegating to the platform handler, so the
 * behaviour of the app is unchanged.
 */
@HiltAndroidApp
class OrbiterApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        installCrashLogger()
    }

    private fun installCrashLogger() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching { writeCrashReport(throwable) }
            Log.e(TAG, "uncaught exception on ${thread.name}", throwable)
            previous?.uncaughtException(thread, throwable)
        }
    }

    private fun writeCrashReport(throwable: Throwable) {
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        val trace = StringWriter().also { writer ->
            PrintWriter(writer).use { throwable.printStackTrace(it) }
        }.toString()

        val report = buildString {
            appendLine("ORBITER crash report")
            appendLine("time:   $stamp")
            appendLine("device: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
            appendLine("android:${android.os.Build.VERSION.SDK_INT}")
            appendLine()
            appendLine(trace)
        }

        // Keep the last five reports so a second crash does not erase the first.
        val dir = File(filesDir, "crashes").apply { mkdirs() }
        File(dir, "crash-latest.txt").writeText(report)
        File(dir, "crash-${System.currentTimeMillis()}.txt").writeText(report)
        dir.listFiles()
            ?.filter { it.name.startsWith("crash-") && it.name != "crash-latest.txt" }
            ?.sortedByDescending { it.lastModified() }
            ?.drop(5)
            ?.forEach { it.delete() }
    }

    private companion object {
        const val TAG = "OrbiterCrash"
    }
}
