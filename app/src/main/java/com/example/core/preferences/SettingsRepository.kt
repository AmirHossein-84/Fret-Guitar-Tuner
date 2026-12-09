package com.example.core.preferences

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.designsystem.FretThemeMode
import com.example.core.model.AccidentalPreference
import com.example.core.model.HeadstockLayout
import com.example.core.model.InstrumentType
import com.example.core.model.ReferenceToneWaveform
import com.example.core.model.StringNote
import com.example.core.model.TimeSignature
import com.example.core.model.TuningAccuracy
import com.example.core.model.TuningDefinition
import com.example.core.music.NoteCalculator
import com.example.data.tunings.TuningCatalog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.fretDataStore: DataStore<Preferences> by preferencesDataStore(name = "fret_settings")

@Immutable
data class FretSettings(
    val a4ReferenceHz: Int = 440,
    val accuracy: TuningAccuracy = TuningAccuracy.STANDARD,
    val autoStringDetection: Boolean = true,
    val accidentalPreference: AccidentalPreference = AccidentalPreference.SHARPS,
    val leftHandedMode: Boolean = false,
    val keepScreenAwake: Boolean = true,
    val hapticFeedback: Boolean = true,
    val inTuneChime: Boolean = true,
    val referenceToneVolume: Float = 0.72f,
    val referenceToneWaveform: ReferenceToneWaveform = ReferenceToneWaveform.PLUCKED_GUITAR,
    val themeMode: FretThemeMode = FretThemeMode.GRAPHITE_DARK,
    val selectedTuningId: String = TuningCatalog.defaultTuning.id,
    val recentTuningIds: List<String> = listOf(
        "acoustic_standard",
        "electric_standard",
        "bass_4_standard",
        "ukulele_standard_high_g",
    ),
    val favoriteTuningIds: Set<String> = setOf("acoustic_standard", "acoustic_drop_d"),
    val customTunings: List<TuningDefinition> = emptyList(),
    val metronomeBpm: Int = 120,
    val metronomeTimeSignature: TimeSignature = TimeSignature.FOUR_FOUR,
    val metronomeAccentFirst: Boolean = true,
    val metronomeHaptics: Boolean = true,
    val metronomeVolume: Float = 0.8f,
)

class SettingsRepository(private val dataStore: DataStore<Preferences>) {

    constructor(context: Context) : this(context.applicationContext.fretDataStore)

    private object Keys {
        val A4_REF_HZ = intPreferencesKey("a4_ref_hz")
        val ACCURACY = stringPreferencesKey("accuracy")
        val AUTO_DETECT = booleanPreferencesKey("auto_detect")
        val ACCIDENTAL = stringPreferencesKey("accidental")
        val LEFT_HANDED = booleanPreferencesKey("left_handed")
        val KEEP_AWAKE = booleanPreferencesKey("keep_awake")
        val HAPTICS = booleanPreferencesKey("haptics")
        val CHIME = booleanPreferencesKey("in_tune_chime")
        val REF_TONE_VOLUME = floatPreferencesKey("ref_tone_volume")
        val REF_TONE_WAVE = stringPreferencesKey("ref_tone_wave")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SELECTED_TUNING_ID = stringPreferencesKey("selected_tuning_id")
        val RECENT_TUNING_IDS = stringPreferencesKey("recent_tuning_ids")
        val FAVORITE_TUNING_IDS = stringPreferencesKey("favorite_tuning_ids")
        val CUSTOM_TUNINGS = stringPreferencesKey("custom_tunings_v1")
        val METRONOME_BPM = intPreferencesKey("metronome_bpm")
        val METRONOME_TIME_SIG = stringPreferencesKey("metronome_time_sig")
        val METRONOME_ACCENT = booleanPreferencesKey("metronome_accent")
        val METRONOME_HAPTICS = booleanPreferencesKey("metronome_haptics")
        val METRONOME_VOLUME = floatPreferencesKey("metronome_volume")
    }

    val settingsFlow: Flow<FretSettings> = dataStore.data.map { prefs ->
        val defaults = FretSettings()
        FretSettings(
            a4ReferenceHz = (prefs[Keys.A4_REF_HZ] ?: defaults.a4ReferenceHz)
                .coerceIn(NoteCalculator.MIN_A4_HZ, NoteCalculator.MAX_A4_HZ),
            accuracy = prefs[Keys.ACCURACY]?.let { runCatching { TuningAccuracy.valueOf(it) }.getOrNull() }
                ?: defaults.accuracy,
            autoStringDetection = prefs[Keys.AUTO_DETECT] ?: defaults.autoStringDetection,
            accidentalPreference = prefs[Keys.ACCIDENTAL]?.let {
                runCatching { AccidentalPreference.valueOf(it) }.getOrNull()
            } ?: defaults.accidentalPreference,
            leftHandedMode = prefs[Keys.LEFT_HANDED] ?: defaults.leftHandedMode,
            keepScreenAwake = prefs[Keys.KEEP_AWAKE] ?: defaults.keepScreenAwake,
            hapticFeedback = prefs[Keys.HAPTICS] ?: defaults.hapticFeedback,
            inTuneChime = prefs[Keys.CHIME] ?: defaults.inTuneChime,
            referenceToneVolume = (prefs[Keys.REF_TONE_VOLUME] ?: defaults.referenceToneVolume).coerceIn(0f, 1f),
            referenceToneWaveform = prefs[Keys.REF_TONE_WAVE]?.let {
                runCatching { ReferenceToneWaveform.valueOf(it) }.getOrNull()
            } ?: defaults.referenceToneWaveform,
            themeMode = prefs[Keys.THEME_MODE]?.let {
                runCatching { FretThemeMode.valueOf(it) }.getOrNull()
            } ?: defaults.themeMode,
            selectedTuningId = prefs[Keys.SELECTED_TUNING_ID] ?: defaults.selectedTuningId,
            recentTuningIds = prefs[Keys.RECENT_TUNING_IDS]?.split(",")?.filter { it.isNotBlank() }
                ?: defaults.recentTuningIds,
            favoriteTuningIds = prefs[Keys.FAVORITE_TUNING_IDS]?.split(",")?.filter { it.isNotBlank() }?.toSet()
                ?: defaults.favoriteTuningIds,
            customTunings = prefs[Keys.CUSTOM_TUNINGS]?.let { CustomTuningCodec.decodeList(it) }
                ?: defaults.customTunings,
            metronomeBpm = (prefs[Keys.METRONOME_BPM] ?: defaults.metronomeBpm).coerceIn(20, 300),
            metronomeTimeSignature = prefs[Keys.METRONOME_TIME_SIG]?.let { TimeSignature.fromDisplay(it) }
                ?: defaults.metronomeTimeSignature,
            metronomeAccentFirst = prefs[Keys.METRONOME_ACCENT] ?: defaults.metronomeAccentFirst,
            metronomeHaptics = prefs[Keys.METRONOME_HAPTICS] ?: defaults.metronomeHaptics,
            metronomeVolume = (prefs[Keys.METRONOME_VOLUME] ?: defaults.metronomeVolume).coerceIn(0f, 1f),
        )
    }

    suspend fun setA4ReferenceHz(hz: Int) {
        dataStore.edit { it[Keys.A4_REF_HZ] = hz.coerceIn(NoteCalculator.MIN_A4_HZ, NoteCalculator.MAX_A4_HZ) }
    }

    suspend fun setAccuracy(accuracy: TuningAccuracy) {
        dataStore.edit { it[Keys.ACCURACY] = accuracy.name }
    }

    suspend fun setAutoStringDetection(enabled: Boolean) {
        dataStore.edit { it[Keys.AUTO_DETECT] = enabled }
    }

    suspend fun setAccidentalPreference(pref: AccidentalPreference) {
        dataStore.edit { it[Keys.ACCIDENTAL] = pref.name }
    }

    suspend fun setLeftHandedMode(enabled: Boolean) {
        dataStore.edit { it[Keys.LEFT_HANDED] = enabled }
    }

    suspend fun setKeepScreenAwake(enabled: Boolean) {
        dataStore.edit { it[Keys.KEEP_AWAKE] = enabled }
    }

    suspend fun setHapticFeedback(enabled: Boolean) {
        dataStore.edit { it[Keys.HAPTICS] = enabled }
    }

    suspend fun setInTuneChime(enabled: Boolean) {
        dataStore.edit { it[Keys.CHIME] = enabled }
    }

    suspend fun setReferenceToneVolume(volume: Float) {
        dataStore.edit { it[Keys.REF_TONE_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setReferenceToneWaveform(waveform: ReferenceToneWaveform) {
        dataStore.edit { it[Keys.REF_TONE_WAVE] = waveform.name }
    }

    suspend fun setThemeMode(mode: FretThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun selectTuning(tuningId: String) {
        dataStore.edit { prefs ->
            prefs[Keys.SELECTED_TUNING_ID] = tuningId
            val currentRecents = prefs[Keys.RECENT_TUNING_IDS]
                ?.split(",")
                ?.filter { it.isNotBlank() }
                ?: FretSettings().recentTuningIds
            val updated = (listOf(tuningId) + currentRecents.filterNot { it == tuningId }).take(8)
            prefs[Keys.RECENT_TUNING_IDS] = updated.joinToString(",")
        }
    }

    suspend fun toggleFavorite(tuningId: String) {
        dataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITE_TUNING_IDS]
                ?.split(",")
                ?.filter { it.isNotBlank() }
                ?.toMutableSet()
                ?: FretSettings().favoriteTuningIds.toMutableSet()
            if (!current.add(tuningId)) {
                current.remove(tuningId)
            }
            prefs[Keys.FAVORITE_TUNING_IDS] = current.joinToString(",")
        }
    }

    suspend fun saveCustomTuning(tuning: TuningDefinition) {
        dataStore.edit { prefs ->
            val existing = prefs[Keys.CUSTOM_TUNINGS]?.let { CustomTuningCodec.decodeList(it) }.orEmpty()
            val updated = existing.filterNot { it.id == tuning.id } + tuning.copy(isCustom = true)
            prefs[Keys.CUSTOM_TUNINGS] = CustomTuningCodec.encodeList(updated)
        }
    }

    suspend fun deleteCustomTuning(tuningId: String) {
        dataStore.edit { prefs ->
            val existing = prefs[Keys.CUSTOM_TUNINGS]?.let { CustomTuningCodec.decodeList(it) }.orEmpty()
            val updated = existing.filterNot { it.id == tuningId }
            prefs[Keys.CUSTOM_TUNINGS] = CustomTuningCodec.encodeList(updated)
            for (key in listOf(Keys.RECENT_TUNING_IDS, Keys.FAVORITE_TUNING_IDS)) {
                prefs[key]?.let { ids ->
                    prefs[key] = ids.split(",").filterNot { it == tuningId }.joinToString(",")
                }
            }
            if (prefs[Keys.SELECTED_TUNING_ID] == tuningId) {
                prefs[Keys.SELECTED_TUNING_ID] = TuningCatalog.defaultTuning.id
            }
        }
    }

    suspend fun setMetronomeBpm(bpm: Int) {
        dataStore.edit { it[Keys.METRONOME_BPM] = bpm.coerceIn(20, 300) }
    }

    suspend fun setMetronomeTimeSignature(timeSignature: TimeSignature) {
        dataStore.edit { it[Keys.METRONOME_TIME_SIG] = timeSignature.displayName }
    }

    suspend fun setMetronomeAccentFirst(accent: Boolean) {
        dataStore.edit { it[Keys.METRONOME_ACCENT] = accent }
    }

    suspend fun setMetronomeHaptics(enabled: Boolean) {
        dataStore.edit { it[Keys.METRONOME_HAPTICS] = enabled }
    }

    suspend fun setMetronomeVolume(volume: Float) {
        dataStore.edit { it[Keys.METRONOME_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun resetAllSettings() {
        dataStore.edit { it.clear() }
    }
}

/**
 * Lightweight, zero-dependency deterministic serializer for custom tunings stored in DataStore.
 */
object CustomTuningCodec {
    private const val RECORD_SEP = "\n"
    private const val FIELD_SEP = "\t"

    fun encodeList(tunings: List<TuningDefinition>): String =
        tunings.joinToString(RECORD_SEP) { t ->
            val safeName = t.name.replace("\t", " ").replace("\n", " ")
            val safeDesc = t.description.replace("\t", " ").replace("\n", " ")
            val midiCsv = t.strings.joinToString(",") { "${it.midiNote}:${it.courseSize}" }
            listOf(
                t.id,
                t.instrumentType.name,
                t.headstockLayout.name,
                safeName,
                safeDesc,
                midiCsv,
            ).joinToString(FIELD_SEP)
        }

    fun decodeList(raw: String): List<TuningDefinition> {
        if (raw.isBlank()) return emptyList()
        return raw.split(RECORD_SEP).mapNotNull { line ->
            val parts = line.split(FIELD_SEP)
            if (parts.size < 6) return@mapNotNull null
            val id = parts[0].ifBlank { return@mapNotNull null }
            val instrument = runCatching { InstrumentType.valueOf(parts[1]) }.getOrNull() ?: return@mapNotNull null
            val layout = runCatching { HeadstockLayout.valueOf(parts[2]) }.getOrNull() ?: instrument.defaultHeadstockLayout
            val name = parts[3].ifBlank { return@mapNotNull null }
            val desc = parts[4]
            val strings = parts[5].split(",").mapIndexedNotNull { idx, token ->
                val sub = token.split(":")
                val midi = sub.getOrNull(0)?.toIntOrNull() ?: return@mapIndexedNotNull null
                val course = sub.getOrNull(1)?.toIntOrNull()?.coerceIn(1, 2) ?: 1
                StringNote(index = idx, midiNote = midi, courseSize = course)
            }
            if (strings.isEmpty()) return@mapNotNull null
            TuningDefinition(
                id = id,
                instrumentType = instrument,
                name = name,
                strings = strings,
                headstockLayout = layout,
                description = desc,
                isCustom = true,
            )
        }
    }
}
