package jp.simplist.smmultiplayer.diagnostic

import android.app.ActivityManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import jp.simplist.smmultiplayer.SLOT_COUNT
import jp.simplist.smmultiplayer.data.SettingsRepository
import jp.simplist.smmultiplayer.data.toPresetList
import jp.simplist.smmultiplayer.trial.TrialManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/**
 * 報告を作った瞬間の状態。1 行ずつが「なぜ」の候補を 1 つ潰す:
 *
 *  - trial / can_play: 再生できない理由が無料期間か
 *  - saved_slotN: 次に開いた時に読み込む動画が、まだ開けるか (権限・削除)
 *  - presets: 保存したプリセットの動画のうち、もう開けない数
 *  - mem_*: 4 本同時のデコードでメモリが足りるか
 *  - power_save / standby_bucket: OS が止めにかかっていないか
 *
 * 数値・真偽値・種類だけ。ファイル名・タイトル・プリセット名は載せない。
 * DataStore を読むので主スレッドから呼ばないこと。
 */
object ReportState {

    fun lines(context: Context): List<String> = buildList {
        val ctx = context.applicationContext
        fun put(key: String, value: () -> Any?) {
            add("$key=" + runCatching { value() ?: "-" }.getOrElse { "err:${it.javaClass.simpleName}" })
        }
        val repo = SettingsRepository(ctx)
        put("now") { DiagnosticLogger.stamp(System.currentTimeMillis()) }
        put("uptime_min") { SystemClock.elapsedRealtime() / 60_000L }

        // --- purchase / trial ---
        put("trial") { TrialManager.get().state().name.lowercase() }
        put("can_play") { TrialManager.get().canUsePlayback() }
        put("trial_bypass") { TrialManager.get().isTrialBypass() }
        put("trial_left_h") { TrialManager.get().remainingHours() }

        // --- what the next launch will load ---
        put("layout") { runBlocking { "count=${repo.layoutMode.first()} arrangement=${repo.arrangement.first()}" } }
        for (i in 0 until SLOT_COUNT) {
            put("saved_slot$i") {
                val s = runBlocking { repo.savedUri(i).first() }
                if (s.isNullOrEmpty()) "empty" else uriLine(ctx, Uri.parse(s))
            }
        }
        put("presets") {
            val list = runBlocking { repo.presetsJson.first() }.toPresetList()
            var videos = 0
            val failed = mutableMapOf<String, Int>()
            for (p in list) for (s in p.slots) {
                val u = s.uri ?: continue
                if (u.isEmpty()) continue
                videos++
                val r = UriDiag.openCheck(ctx, Uri.parse(u))
                if (r != "ok") failed[r] = (failed[r] ?: 0) + 1
            }
            "count=${list.size} videos=$videos unopenable=${failed.values.sum()}" +
                if (failed.isEmpty()) "" else " (" + failed.entries.joinToString(",") { "${it.key}:${it.value}" } + ")"
        }
        put("persisted_grants") { UriDiag.persistedCount(ctx) }

        // --- memory: four decoders at once ---
        put("mem") {
            val am = ctx.getSystemService(ActivityManager::class.java)
            val mi = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
            "class_mb=${am.memoryClass} large_mb=${am.largeMemoryClass} low_ram=${am.isLowRamDevice} " +
                "avail_mb=${mi.availMem / (1024 * 1024)} low=${mi.lowMemory}"
        }
        put("heap_used_mb") { Runtime.getRuntime().let { (it.totalMemory() - it.freeMemory()) / (1024 * 1024) } }

        // --- may the OS stop us ---
        put("power_save") { ctx.getSystemService(PowerManager::class.java)?.isPowerSaveMode }
        put("bg_restricted") {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ctx.getSystemService(ActivityManager::class.java)?.isBackgroundRestricted
            } else null
        }
        put("standby_bucket") {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ctx.getSystemService(UsageStatsManager::class.java)?.appStandbyBucket
            } else null
        }
    }

    /** One URI as kind / lasting grant / opens now. No path, no name. */
    fun uriLine(context: Context, uri: Uri): String =
        "kind=${UriDiag.kind(uri)} grant=${if (UriDiag.persisted(context, uri)) "persisted" else "none"} " +
            "open=${UriDiag.openCheck(context, uri)}"
}
