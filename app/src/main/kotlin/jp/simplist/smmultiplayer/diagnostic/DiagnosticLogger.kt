package jp.simplist.smmultiplayer.diagnostic

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.os.SystemClock
import jp.simplist.smmultiplayer.BuildConfig
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 不具合報告用のオンデバイス・イベントログ (Simple Memo の DiagnosticLogger を移植)。
 *
 * 報告は匿名で 1 通きり。聞き返せないので、ログだけで「どの枠の」「どの段で」
 * 「なぜ」止まったかが分かるように、枠ごとに読み込み → 準備完了 → 再生開始 /
 * エラーを残す。エラーは Media3 のエラーコード名と、デコーダーの失敗なら
 * 映像の形式 (mime・解像度) と、その時に動いていたプレイヤーの数。
 *
 * ## 書かないもの ★
 * ファイル名・フォルダ名・動画のタイトル・URI の内容・プリセット名は一切書かない。
 * URI は「どの提供元か」(authority の種類) と権限の有無だけ。例外の message は
 * パスを含み得るので書かない (クラス名と行番号だけ)。
 *
 * ## 速度
 * 再生中は 200ms ごとの位置更新があるので、ログはメモリ上に持ち、書き出しは
 * 専用スレッドにまとめる。未捕捉例外の直前だけ [flushNow] で同期 commit する。
 *
 * ## 押し出されない
 * 上限を超えたら、まず古い「よく出る行」([isFrequent]) から捨てる。報告文を作る
 * 時も同じ順で残す。再生の切り替えを何百回しても、クラッシュやエラーの行は消えない。
 */
class DiagnosticLogger private constructor(context: Context) {

    private val appCtx = context.applicationContext
    private val prefs: SharedPreferences =
        appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val lock = Any()
    /** Oldest first. Loaded lazily on first use. */
    private var buffer: ArrayDeque<JSONObject>? = null
    private val writer = Executors.newSingleThreadExecutor { r -> Thread(r, "diag-writer").apply { isDaemon = true } }
    private val writePending = AtomicBoolean(false)

    fun log(event: String, vararg details: Pair<String, Any?>) {
        val now = System.currentTimeMillis()
        val entry = JSONObject()
        runCatching {
            entry.put("t", now)
            entry.put("e", event)
            details.forEach { (k, v) -> entry.put(k, v?.toString() ?: "null") }
        }
        synchronized(lock) {
            val buf = loaded()
            buf.addLast(entry)
            while (buf.size > MAX_ENTRIES) {
                // Drop the oldest routine line first; the oldest of any kind
                // only when no routine line is left.
                val i = buf.indexOfFirst { isFrequent(it) }
                if (i >= 0 && i < buf.size - 1) buf.removeAt(i) else buf.removeFirst()
            }
        }
        scheduleWrite()
    }

    /** 例外を 1 行にする。message は書かない (ファイル名などが入り得る)。 */
    fun logError(event: String, t: Throwable, vararg details: Pair<String, Any?>) {
        log(event, *details, "err" to t.javaClass.name, "at" to topFrames(t, 3),
            "cause" to t.cause?.let { "${it.javaClass.simpleName}@${topFrames(it, 1)}" })
    }

    /**
     * Log only when [value] differs from the last one logged under [key].
     * For state that is re-checked often (every resume) but rarely changes.
     */
    fun logIfChanged(key: String, value: String, event: String, vararg details: Pair<String, Any?>) {
        val k = KEY_CHANGED_PREFIX + key
        synchronized(lock) {
            if (prefs.getString(k, null) == value) return
            prefs.edit().putString(k, value).apply()
        }
        log(event, *details)
    }

    /**
     * プロセス起動のマーカー。前回のイベントからの間隔と、OS が記録した前回の終わり方
     * (強制停止 / メモリ不足 / クラッシュ) を残す。
     */
    fun logProcessStart() {
        val lastTs = prefs.getLong(KEY_LAST_TS, 0L)
        val now = System.currentTimeMillis()
        val seenUpTo = prefs.getLong(KEY_EXIT_SEEN, 0L)
        val exits = ExitReasons.exitsSince(appCtx, seenUpTo)
        for (e in exits.asReversed()) {
            log("prev_exit", "at" to stamp(e.timestamp), "reason" to e.reason, "imp" to e.importance,
                "pss_mb" to e.pssMb, "desc" to e.description)
        }
        exits.firstOrNull()?.let { prefs.edit().putLong(KEY_EXIT_SEEN, it.timestamp).apply() }
        log(
            "process_create",
            "gap_ms" to if (lastTs > 0L && now > lastTs) now - lastTs else null,
            "start" to ExitReasons.currentStart(appCtx),
            "ver" to BuildConfig.VERSION_CODE,
            "boot_at" to stamp(now - SystemClock.elapsedRealtime()),
        )
    }

    /**
     * 未捕捉例外を記録してから元のハンドラへ渡す。apply() ではプロセスと一緒に
     * 消えるので、ここだけ同期 commit。
     */
    fun installCrashHandler() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, e ->
            runCatching {
                val root = generateSequence(e) { it.cause }.last()
                log(
                    "crash",
                    "thread" to thread.name,
                    "err" to e.javaClass.name,
                    "at" to topFrames(e, 6),
                    "cause" to root.takeIf { it !== e }?.let { "${it.javaClass.name}@${topFrames(it, 3)}" },
                )
                flushNow()
            }
            previous?.uncaughtException(thread, e)
        }
    }

    /** Entries oldest first: formatted line and whether it is a routine line. */
    fun entries(): List<Pair<String, Boolean>> {
        val snapshot = synchronized(lock) { loaded().toList() }
        return snapshot.map { format(it) to isFrequent(it) }
    }

    /** 同期書き出し。強制終了の直前用。 */
    fun flushNow() {
        val text = serialize()
        prefs.edit().putString(KEY_LOG, text).putLong(KEY_LAST_TS, System.currentTimeMillis()).commit()
    }

    private fun scheduleWrite() {
        if (!writePending.compareAndSet(false, true)) return
        writer.execute {
            writePending.set(false)
            runCatching {
                prefs.edit().putString(KEY_LOG, serialize()).putLong(KEY_LAST_TS, System.currentTimeMillis()).apply()
            }
        }
    }

    private fun serialize(): String {
        val snapshot = synchronized(lock) { loaded().toList() }
        val arr = JSONArray()
        snapshot.forEach { arr.put(it) }
        return arr.toString()
    }

    private fun loaded(): ArrayDeque<JSONObject> {
        buffer?.let { return it }
        val out = ArrayDeque<JSONObject>()
        val s = prefs.getString(KEY_LOG, null)
        if (s != null) {
            runCatching {
                val arr = JSONArray(s)
                for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { out.addLast(it) }
            }
        }
        buffer = out
        return out
    }

    private fun format(entry: JSONObject): String {
        val ts = synchronized(formatter) { formatter.format(Date(entry.optLong("t", 0L))) }
        val parts = mutableListOf<String>()
        val keys = entry.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            if (k == "t" || k == "e") continue
            val v = entry.optString(k)
            if (v == "null") continue
            parts.add("$k=$v")
        }
        return "[$ts] ${entry.optString("e", "?")}" + if (parts.isEmpty()) "" else " " + parts.joinToString(" ")
    }

    companion object {
        private const val PREFS = "smmultiplayer_diag"
        private const val KEY_LOG = "log"
        private const val KEY_LAST_TS = "last_ts"
        private const val KEY_EXIT_SEEN = "exit_seen_ts"
        private const val KEY_CHANGED_PREFIX = "changed_"

        /** Same size as Simple Alarm / Ad Blocker. */
        private const val MAX_ENTRIES = 1500

        /** morphyca.com の投稿フォームは 50,000 字。利用者が書く分を残す。 */
        const val REPORT_BUDGET_CHARS = 45_000

        private val formatter = SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US)
        private val shortFormatter = SimpleDateFormat("MM-dd HH:mm:ss", Locale.US)

        fun stamp(epochMs: Long): String =
            if (epochMs <= 0L) "-" else synchronized(shortFormatter) { shortFormatter.format(Date(epochMs)) }

        /**
         * よく出て、1 行あたりの情報が少ない行。枠が埋まると先に捨てる。
         * 読み込み・エラー・権限・クラッシュ・終了理由・課金はここに入れない。
         */
        fun isFrequent(entry: JSONObject?): Boolean {
            if (entry == null) return true
            return when (entry.optString("e")) {
                "play_toggle", "play_all", "pause_all", "layout_change", "slot_swap",
                "slot_ready", "play_start", "trim_memory", "activity_resume",
                "activity_pause", "report_copied" -> true
                else -> false
            }
        }

        /** `Class.method:line` を最大 [n] 個。このアプリの行も優先して拾う。 */
        fun topFrames(t: Throwable, n: Int): String {
            val frames = t.stackTrace
            val ours = frames.filter { it.className.startsWith("jp.simplist.smmultiplayer") }
            val picked = (frames.take(n) + ours.take(n)).distinct().take(n + 2)
            return picked.joinToString(">") { "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}" }
        }

        fun deviceLine(): String =
            "device: ${Build.MANUFACTURER} ${Build.MODEL} / Android ${Build.VERSION.RELEASE} (sdk ${Build.VERSION.SDK_INT})"

        @Volatile private var INSTANCE: DiagnosticLogger? = null

        fun get(context: Context): DiagnosticLogger =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: DiagnosticLogger(context).also { INSTANCE = it }
            }
    }
}
