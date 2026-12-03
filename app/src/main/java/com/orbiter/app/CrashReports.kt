package com.orbiter.app

import android.content.Context
import java.io.File

/**
 * Reads what [OrbiterApplication]'s handler wrote.
 *
 * A device cannot hand back logcat, so an uncaught exception used to reach the user as "the app
 * closed" with no message. The handler writes the trace to internal storage; this is how it gets
 * out — a banner with a copy action, because asking someone to fetch a file over adb is asking
 * them to have a computer and a cable.
 */
object CrashReports {

    fun lastCrash(context: Context): String? {
        val file = File(File(context.filesDir, "crashes"), "crash-latest.txt")
        if (!file.exists()) return null
        return runCatching { file.readText() }.getOrNull()?.takeIf { it.isNotBlank() }
    }

    fun clear(context: Context) {
        val dir = File(context.filesDir, "crashes")
        dir.listFiles()?.forEach { it.delete() }
    }

    /** The first lines are the header; the interesting part is the exception line and the frame. */
    fun summary(report: String): String = report
        .lineSequence()
        .dropWhile { it.startsWith("ORBITER crash report") || it.startsWith("time:") ||
            it.startsWith("device:") || it.startsWith("android:") || it.isBlank() }
        .take(3)
        .joinToString("\n")
        .ifBlank { report.take(200) }
}
