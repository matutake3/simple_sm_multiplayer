package jp.simplist.smmultiplayer.diagnostic

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import jp.simplist.smmultiplayer.BuildConfig
import jp.simplist.smmultiplayer.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 設定の「不具合を報告」。報告文を作ってクリップボードへ入れ、morphyca.com の
 * 投稿フォームをブラウザで開く (Simple Memo の ReportSender と同じ流れ)。
 * アプリ自身は何も送らない。利用者が貼り付けて送るかを決める。
 *
 * ## 報告は匿名で 1 通きり ★
 * 聞き返せないので、この 1 通で「どの枠が」「なぜ」が決まるように作る:
 *   - state: 無料期間、次に読み込む動画がまだ開けるか、プリセットの開けない数、メモリ
 *   - players: 今の 4 枠の状態 (読み込み済みか、再生中か、最後のエラーコード)
 *   - os exits / starts: OS が記録したプロセスの終わり方 (強制停止・クラッシュ・メモリ不足)
 *   - log: 枠ごとの読み込み・準備完了・エラー、権限、プリセット、課金の行
 * フォームの上限 (50,000 字) に収めるため、ログは「よく出る行」より
 * 「エラー・権限・クラッシュ」の行を先に残す。
 *
 * 動画のファイル名・タイトル・プリセット名はどこにも含まれない (ログに書いていない)。
 */
object ReportSender {

    /** @param live lines for the players as they are now (from the ViewModel). */
    suspend fun share(context: Context, live: List<String>): Boolean {
        val body = withContext(Dispatchers.IO) { build(context, live) }
        DiagnosticLogger.get(context).log("report_copied", "chars" to body.length)
        if (BuildConfig.DEBUG) {
            // デバッグビルドだけ、報告文を logcat に 1 行ずつ出す (テストで取り出すため)。
            android.util.Log.i(LOG_TAG, "payload: ${body.length} chars")
            body.lineSequence().forEach { android.util.Log.i(LOG_TAG, it) }
        }
        // ブラウザがフォーカスを奪う前にクリップボードへ書く。逆だと一部ブラウザで貼り付けが拒否される。
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("Simple Multi Player diagnostic", body))
        Toast.makeText(context, R.string.settings_report_browser_hint, Toast.LENGTH_LONG).show()

        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(context.getString(R.string.feedback_url)))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, R.string.settings_report_no_browser, Toast.LENGTH_LONG).show()
            false
        }
    }

    fun build(context: Context, live: List<String>): String = buildString {
        // 先頭行からサーバー側がアプリ名を拾う (他アプリと同じ形)。
        appendLine("=== ${context.getString(R.string.app_name)} — diagnostic log ===")
        appendLine(DiagnosticLogger.deviceLine())
        appendLine("app: ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE}, ${BuildConfig.APPLICATION_ID})")
        appendLine()

        appendLine("-- state --")
        ReportState.lines(context).forEach { appendLine(it) }
        appendLine()

        if (live.isNotEmpty()) {
            appendLine("-- players --")
            live.forEach { appendLine(it) }
            appendLine()
        }

        val exits = ExitReasons.recentExits(context)
        appendLine("-- os exits ${exits.size} --")
        exits.forEach {
            appendLine("[${DiagnosticLogger.stamp(it.timestamp)}] ${it.reason} imp=${it.importance}" +
                (it.pssMb?.let { p -> " pss_mb=$p" } ?: "") +
                (it.description?.let { d -> " desc=$d" } ?: ""))
        }
        val starts = ExitReasons.recentStarts(context)
        if (starts.isNotEmpty()) {
            appendLine("-- os starts ${starts.size} --")
            starts.forEach { appendLine(it) }
        }
        appendLine()

        appendLogWithinBudget(context)
    }

    /**
     * 1) よく出る行以外 (エラー・権限・読み込み・クラッシュ・起動・課金) を新しい順に、
     * 2) 残りの枠を新しい順に埋める。出力は時刻順のまま、飛ばした所に件数を入れる。
     */
    private fun StringBuilder.appendLogWithinBudget(context: Context) {
        val all = DiagnosticLogger.get(context).entries()
        val target = DiagnosticLogger.REPORT_BUDGET_CHARS - length
        // 「(… N omitted)」の行は選んだ後でないと数が決まらない。よく出る行と
        // 重要な行が交互に並ぶと、この行だけで数千字になる (11_flood で 45,096 字に
        // なった)。組み立てた後の長さで判定し、超えた分だけ枠を縮めてやり直す。
        var budget = target
        var text = renderLog(all, budget)
        repeat(8) {
            if (text.length <= target) return@repeat
            budget -= (text.length - target) + 50
            text = renderLog(all, budget)
        }
        append(text)
    }

    private fun renderLog(all: List<Pair<String, Boolean>>, budget: Int): String {
        val keep = BooleanArray(all.size)
        var used = 0
        for (pass in 0..1) {
            for (i in all.indices.reversed()) {
                if (keep[i]) continue
                if (pass == 0 && all[i].second) continue
                val cost = all[i].first.length + 1
                if (used + cost > budget) break
                keep[i] = true
                used += cost
            }
        }
        val kept = keep.count { it }
        return buildString {
            appendLine("-- log $kept/${all.size} --")
            var skipped = 0
            for (i in all.indices) {
                if (keep[i]) {
                    if (skipped > 0) { appendLine("(… $skipped omitted)"); skipped = 0 }
                    appendLine(all[i].first)
                } else {
                    skipped++
                }
            }
            if (skipped > 0) appendLine("(… $skipped omitted)")
        }
    }

    private const val LOG_TAG = "SmMultiReport"
}
