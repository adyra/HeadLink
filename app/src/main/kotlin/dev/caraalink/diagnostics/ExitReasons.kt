package dev.caraalink.diagnostics

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Writes why the app last stopped into the log, from Android's own record (Android 11+). A log that
 * just ends mid-drive (the phone closed the app) then says why on the next start: swiped away,
 * low memory, battery saver, a crash, and so on. Each exit is logged once.
 */
object ExitReasons {
    private const val PREFS = "exit_reasons"
    private const val KEY_LAST = "last_logged_at"

    fun logSinceLastRun(context: Context, logger: DiagnosticLogger) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val lastLogged = prefs.getLong(KEY_LAST, 0L)
        val exits = runCatching {
            context.getSystemService(ActivityManager::class.java)
                .getHistoricalProcessExitReasons(context.packageName, 0, 10)
        }.getOrElse {
            logger.log("exit reasons unavailable: $it")
            return
        }
        val fresh = exits.filter { it.timestamp > lastLogged }.sortedBy { it.timestamp }
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        for (e in fresh) {
            logger.log(
                "previous run ended ${time.format(Date(e.timestamp))}: ${reasonName(e.reason)}" +
                    (e.description?.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: "") +
                    " importance=${e.importance} pss=${e.pss / 1024}MB rss=${e.rss / 1024}MB",
            )
        }
        exits.maxOfOrNull { it.timestamp }?.let { prefs.edit().putLong(KEY_LAST, maxOf(it, lastLogged)).apply() }
    }

    private fun reasonName(reason: Int): String = when (reason) {
        ApplicationExitInfo.REASON_EXIT_SELF -> "app exited itself"
        ApplicationExitInfo.REASON_SIGNALED -> "killed by a signal"
        ApplicationExitInfo.REASON_LOW_MEMORY -> "LOW MEMORY -- Android killed it"
        ApplicationExitInfo.REASON_CRASH -> "CRASH"
        ApplicationExitInfo.REASON_CRASH_NATIVE -> "CRASH (native)"
        ApplicationExitInfo.REASON_ANR -> "NOT RESPONDING (ANR)"
        ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> "failed to start"
        ApplicationExitInfo.REASON_PERMISSION_CHANGE -> "a permission was changed"
        ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "used too much CPU/battery -- Android killed it"
        ApplicationExitInfo.REASON_USER_REQUESTED -> "USER closed it (swiped away / clear all / force stop)"
        ApplicationExitInfo.REASON_USER_STOPPED -> "user stopped it"
        ApplicationExitInfo.REASON_DEPENDENCY_DIED -> "something it depends on died"
        ApplicationExitInfo.REASON_OTHER -> "OTHER -- usually the phone maker's battery or memory cleaner"
        ApplicationExitInfo.REASON_FREEZER -> "frozen in the background"
        ApplicationExitInfo.REASON_PACKAGE_STATE_CHANGE -> "app was disabled or changed"
        ApplicationExitInfo.REASON_PACKAGE_UPDATED -> "app was updated"
        else -> "reason $reason"
    }
}
