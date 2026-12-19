package jp.simplist.smmultiplayer.diagnostic

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.SystemClock

/**
 * What the OS itself recorded about how this app's processes ended and
 * started (ported from Simple Ad Blocker). The only first-hand evidence for
 * "the app closed by itself" when the process is no longer running to tell:
 * four decoders at once can push a phone into killing the app for memory,
 * which looks like a crash to the user but leaves no crash line.
 *
 *  - Exit reasons (Android 11+): `user_requested` is a force-stop (by the
 *    user or by an OEM "cleaner" acting as one), `low_memory` / `signaled` /
 *    `other` are kills, `freezer` is the cached-app freezer.
 *  - Start reasons (Android 15+): `forceStopped=true` means this start is the
 *    first since a force-stop.
 *
 * Everything is read at the moment it is needed and wrapped in runCatching:
 * a diagnostic must never be the reason a real path crashes.
 */
object ExitReasons {

    data class Exit(
        val timestamp: Long,
        val reason: String,
        val importance: Int,
        val description: String?,
        /** Memory use at exit (MB), to tell "killed for memory" with four videos open. */
        val pssMb: Long? = null,
    )

    /** Exits newer than [afterTs], newest first. Empty below Android 11. */
    fun exitsSince(context: Context, afterTs: Long, max: Int = 16): List<Exit> =
        recentExits(context, max).filter { it.timestamp > afterTs }

    fun recentExits(context: Context, max: Int = 16): List<Exit> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return emptyList()
        return runCatching {
            val am = context.getSystemService(ActivityManager::class.java) ?: return emptyList()
            am.getHistoricalProcessExitReasons(context.packageName, 0, max).map {
                Exit(
                    timestamp = it.timestamp,
                    reason = exitReasonName(it.reason),
                    importance = it.importance,
                    description = it.description?.take(120),
                    pssMb = it.pss.takeIf { kb -> kb > 0 }?.div(1024),
                )
            }
        }.getOrDefault(emptyList())
    }

    /** One line on how the current process was started, or "-" below Android 15. */
    fun currentStart(context: Context): String {
        if (Build.VERSION.SDK_INT < 35) return "-"
        return runCatching {
            val am = context.getSystemService(ActivityManager::class.java) ?: return "-"
            val info = am.getHistoricalProcessStartReasons(1).firstOrNull() ?: return "-"
            "${startReasonName(info.reason)}/forceStopped=${info.wasForceStopped()}"
        }.getOrDefault("-")
    }

    /** Whether this process is the first since a force-stop. Null below Android 15. */
    fun currentStartForceStopped(context: Context): Boolean? {
        if (Build.VERSION.SDK_INT < 35) return null
        return runCatching {
            context.getSystemService(ActivityManager::class.java)
                ?.getHistoricalProcessStartReasons(1)?.firstOrNull()?.wasForceStopped()
        }.getOrNull()
    }

    /** Recent starts for the report, newest first. Empty below Android 15. */
    fun recentStarts(context: Context, max: Int = 12): List<String> {
        if (Build.VERSION.SDK_INT < 35) return emptyList()
        return runCatching {
            val am = context.getSystemService(ActivityManager::class.java) ?: return emptyList()
            val nowWall = System.currentTimeMillis()
            val nowElapsedNs = SystemClock.elapsedRealtimeNanos()
            // Startup timestamps are elapsed-realtime nanoseconds of the boot
            // they happened in, so they only convert to wall time for this
            // boot. The list is newest first; once a timestamp is not older
            // than the one before it (or lies in the future), that entry and
            // everything after it is from an earlier boot. Printing those as
            // times produced impossible "future" starts in a report taken
            // after a reboot.
            var prevBoot = false
            var newerNs = nowElapsedNs
            am.getHistoricalProcessStartReasons(max).map { info ->
                val launchNs = info.startupTimestamps[android.app.ApplicationStartInfo.START_TIMESTAMP_LAUNCH]
                if (launchNs != null && !prevBoot) {
                    if (launchNs > newerNs) prevBoot = true else newerNs = launchNs
                }
                val at = when {
                    launchNs == null -> "-"
                    prevBoot -> "earlier_boot"
                    else -> DiagnosticLogger.stamp(nowWall - (nowElapsedNs - launchNs) / 1_000_000L)
                }
                // cold = new process; warm/hot = an activity start in a
                // process that was already running.
                val type = when (info.startType) { 1 -> "cold"; 2 -> "warm"; 3 -> "hot"; else -> "t${info.startType}" }
                "[$at] start reason=${startReasonName(info.reason)} type=$type forceStopped=${info.wasForceStopped()}"
            }
        }.getOrDefault(emptyList())
    }

    /** Was the most recent exit a force-stop? Null when unknown (below Android 11). */
    fun lastExitWasForceStop(context: Context): Boolean? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        return recentExits(context, 1).firstOrNull()?.reason == "user_requested"
    }

    // Integer values rather than the constants, so the names stay available
    // on every compile level and an unknown future value still prints.
    private fun exitReasonName(r: Int): String = when (r) {
        0 -> "unknown"
        1 -> "exit_self"
        2 -> "signaled"
        3 -> "low_memory"
        4 -> "crash"
        5 -> "crash_native"
        6 -> "anr"
        7 -> "init_failure"
        8 -> "permission_change"
        9 -> "excessive_resource"
        10 -> "user_requested"
        11 -> "user_stopped"
        12 -> "dependency_died"
        13 -> "other"
        14 -> "freezer"
        15 -> "package_state_change"
        16 -> "package_updated"
        else -> "r$r"
    }

    private fun startReasonName(r: Int): String = when (r) {
        0 -> "alarm"
        1 -> "backup"
        2 -> "boot_complete"
        3 -> "broadcast"
        4 -> "content_provider"
        5 -> "job"
        6 -> "launcher"
        7 -> "launcher_recents"
        8 -> "other"
        9 -> "push"
        10 -> "service"
        11 -> "start_activity"
        else -> "r$r"
    }
}
