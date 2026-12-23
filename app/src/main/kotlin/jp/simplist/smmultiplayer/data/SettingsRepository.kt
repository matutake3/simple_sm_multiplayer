package jp.simplist.smmultiplayer.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import jp.simplist.smmultiplayer.diagnostic.DiagnosticLogger
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.retryWhen
import java.io.IOException

// A file left half-written (power cut mid-write) would otherwise throw on every
// read and keep the app from opening until its data is cleared.
private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(
    name = "settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

class SettingsRepository(context: Context) {
    private val diag = DiagnosticLogger.get(context.applicationContext)
    private val store: DataStore<Preferences> = context.applicationContext.dataStore

    /**
     * Reads fall back to defaults on a disk error instead of crashing the collector,
     * then keep re-reading. A plain catch would end the flow there, freezing every
     * stateIn value at its default for the rest of the process; a later savePreset
     * would then write `[] + preset` over the presets still on disk.
     * Defaults are emitted only if nothing was read yet, so one-shot first() callers
     * don't hang and a good value already shown is never replaced by empty.
     */
    private val data: Flow<Preferences> = flow {
        var emitted = false
        store.data
            .onEach { emitted = true }
            .retryWhen { e, attempt ->
                if (e !is IOException) return@retryWhen false
                if (attempt == 0L) diag.logError("settings_read_failed", e)
                if (!emitted) {
                    emitted = true
                    emit(emptyPreferences())
                }
                delay((1_000L shl attempt.coerceAtMost(5L).toInt()))
                true
            }
            .collect { emit(it) }
    }

    /** Writes that fail (disk full) are logged and dropped rather than crashing the app. */
    private suspend fun edit(block: (MutablePreferences) -> Unit) {
        try {
            store.edit { block(it) }
        } catch (e: IOException) {
            diag.logError("settings_write_failed", e)
        }
    }

    private val keyVolumeIndicator = booleanPreferencesKey("show_volume_indicator")
    private val keySeekIndicator = booleanPreferencesKey("show_seek_indicator")
    private val keyControlsAlwaysVisible = booleanPreferencesKey("controls_always_visible")
    private val keyFastSeek = booleanPreferencesKey("fast_seek")
    private val keySyncSpeed = booleanPreferencesKey("sync_speed")
    private val keyAutoLoop = booleanPreferencesKey("auto_loop")
    private val keyVolumeGesture = booleanPreferencesKey("volume_gesture")
    private val keySeekGesture = booleanPreferencesKey("seek_gesture")
    private val keyDisableVolumeKeys = booleanPreferencesKey("disable_volume_keys")
    private val keyLayoutMode = intPreferencesKey("layout_mode")
    private val keyArrangement = intPreferencesKey("layout_arrangement")
    private val keySoloAudio = booleanPreferencesKey("solo_audio")
    private val keySoloIndex = intPreferencesKey("solo_index")
    private val keySyncPlayback = booleanPreferencesKey("sync_playback")
    private val keyPresets = stringPreferencesKey("layout_presets_json")
    private fun keyUri(idx: Int) = stringPreferencesKey("uri_$idx")
    private fun keyResizeMode(idx: Int) = intPreferencesKey("resize_mode_$idx")
    private fun keyPlaybackSpeed(idx: Int) = floatPreferencesKey("playback_speed_$idx")

    val showVolumeIndicator: Flow<Boolean> =
        data.map { it[keyVolumeIndicator] ?: true }
    val showSeekIndicator: Flow<Boolean> =
        data.map { it[keySeekIndicator] ?: true }
    val controlsAlwaysVisible: Flow<Boolean> =
        data.map { it[keyControlsAlwaysVisible] ?: false }
    val fastSeek: Flow<Boolean> =
        data.map { it[keyFastSeek] ?: false }
    val syncSpeed: Flow<Boolean> =
        data.map { it[keySyncSpeed] ?: false }
    val autoLoop: Flow<Boolean> =
        data.map { it[keyAutoLoop] ?: true }
    val volumeGesture: Flow<Boolean> =
        data.map { it[keyVolumeGesture] ?: true }
    val seekGesture: Flow<Boolean> =
        data.map { it[keySeekGesture] ?: true }
    val disableVolumeKeys: Flow<Boolean> =
        data.map { it[keyDisableVolumeKeys] ?: false }
    val layoutMode: Flow<Int> =
        data.map { (it[keyLayoutMode] ?: 1).coerceIn(1, 4) }
    /** See [jp.simplist.smmultiplayer.data.Arrangement]. */
    val arrangement: Flow<Int> =
        data.map { Arrangement.sanitize(it[keyArrangement] ?: Arrangement.AUTO) }
    val soloAudio: Flow<Boolean> =
        data.map { it[keySoloAudio] ?: false }
    val soloIndex: Flow<Int> =
        data.map { (it[keySoloIndex] ?: 0).coerceIn(0, 3) }
    val syncPlayback: Flow<Boolean> =
        data.map { it[keySyncPlayback] ?: false }

    fun savedUri(idx: Int): Flow<String?> =
        data.map { it[keyUri(idx)] }

    fun savedResizeMode(idx: Int): Flow<Int> =
        data.map { it[keyResizeMode(idx)] ?: 0 }

    fun savedPlaybackSpeed(idx: Int): Flow<Float> =
        data.map { it[keyPlaybackSpeed(idx)] ?: 1f }

    val presetsJson: Flow<String> =
        data.map { it[keyPresets] ?: "[]" }

    suspend fun setShowVolumeIndicator(v: Boolean) { edit { it[keyVolumeIndicator] = v } }
    suspend fun setShowSeekIndicator(v: Boolean) { edit { it[keySeekIndicator] = v } }
    suspend fun setControlsAlwaysVisible(v: Boolean) { edit { it[keyControlsAlwaysVisible] = v } }
    suspend fun setFastSeek(v: Boolean) { edit { it[keyFastSeek] = v } }
    suspend fun setSyncSpeed(v: Boolean) { edit { it[keySyncSpeed] = v } }
    suspend fun setAutoLoop(v: Boolean) { edit { it[keyAutoLoop] = v } }
    suspend fun setVolumeGesture(v: Boolean) { edit { it[keyVolumeGesture] = v } }
    suspend fun setSeekGesture(v: Boolean) { edit { it[keySeekGesture] = v } }
    suspend fun setDisableVolumeKeys(v: Boolean) { edit { it[keyDisableVolumeKeys] = v } }
    suspend fun setLayoutMode(n: Int) { edit { it[keyLayoutMode] = n.coerceIn(1, 4) } }
    suspend fun setArrangement(a: Int) { edit { it[keyArrangement] = Arrangement.sanitize(a) } }
    suspend fun setSoloAudio(v: Boolean) { edit { it[keySoloAudio] = v } }
    suspend fun setSoloIndex(idx: Int) { edit { it[keySoloIndex] = idx.coerceIn(0, 3) } }
    suspend fun setSyncPlayback(v: Boolean) { edit { it[keySyncPlayback] = v } }
    suspend fun setUri(idx: Int, uri: String?) {
        edit { prefs ->
            if (uri == null) prefs.remove(keyUri(idx)) else prefs[keyUri(idx)] = uri
        }
    }

    suspend fun setResizeMode(idx: Int, mode: Int) {
        edit { it[keyResizeMode(idx)] = mode }
    }

    suspend fun setPlaybackSpeed(idx: Int, speed: Float) {
        edit { it[keyPlaybackSpeed(idx)] = speed }
    }

    suspend fun setPresetsJson(json: String) {
        edit { it[keyPresets] = json }
    }

    /**
     * Every video URI still referenced by a cell or a preset, or null when it
     * can't be told for sure (read error, unparseable presets) so callers
     * don't release a grant that is still needed.
     */
    suspend fun referencedUris(): Set<String>? {
        val prefs = try { store.data.first() } catch (e: IOException) { return null }
        val out = HashSet<String>()
        for (i in 0 until 4) prefs[keyUri(i)]?.let { out += it }
        val raw = prefs[keyPresets] ?: "[]"
        val list = raw.toPresetList()
        if (list.isEmpty() && raw.trim() != "[]") return null
        list.forEach { p -> p.slots.forEach { ps -> ps.uri?.let { out += it } } }
        return out
    }
}
