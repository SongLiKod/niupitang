package com.niupitang.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.niupitang.core.common.VoiceWakeContract
import com.niupitang.core.common.VoiceWakePhrase
import com.niupitang.domain.model.AppSettings
import com.niupitang.domain.model.MAX_HOLD_COMPLETE_MILLIS
import com.niupitang.domain.model.MIN_HOLD_COMPLETE_MILLIS
import com.niupitang.domain.model.AlarmVisualStyle
import com.niupitang.domain.model.SettingsRepository
import com.niupitang.domain.model.StrengthLevel
import com.niupitang.domain.model.ThemeId
import com.niupitang.domain.model.ThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
) : SettingsRepository {

    private object Keys {
        val themeId = stringPreferencesKey("theme_id")
        val themeMode = stringPreferencesKey("theme_mode")
        val alarmVisualStyle = stringPreferencesKey("alarm_visual_style")
        val selectedReminderStyleId = stringPreferencesKey("selected_reminder_style_id")
        val disabledBuiltInStyles = stringSetPreferencesKey("disabled_builtin_styles")
        val customSeed = longPreferencesKey("custom_seed")
        val customBg = longPreferencesKey("custom_bg")
        val defaultStrength = stringPreferencesKey("default_strength")
        val defaultRepeat = intPreferencesKey("default_repeat")
        val defaultSnooze = intPreferencesKey("default_snooze")
        val holdComplete = intPreferencesKey("hold_complete_ms")
        val quietEnabled = booleanPreferencesKey("quiet_enabled")
        val quietStart = intPreferencesKey("quiet_start")
        val quietEnd = intPreferencesKey("quiet_end")
        val soundUri = stringPreferencesKey("sound_uri")
        val completionSound = booleanPreferencesKey("completion_sound")
        val dailyDigest = booleanPreferencesKey("daily_digest")
        val dailyDigestHour = intPreferencesKey("daily_digest_hour")
        val dailyDigestMinute = intPreferencesKey("daily_digest_minute")
        val dailyDigestStrength = stringPreferencesKey("daily_digest_strength")
        val autoEscalate = booleanPreferencesKey("auto_escalate")
        val onboarded = booleanPreferencesKey("onboarded")
        val levelIntro = booleanPreferencesKey("level_intro")
        val l4Accepted = booleanPreferencesKey("l4_accepted")
        val mockLocation = booleanPreferencesKey("mock_location")
        val guardService = booleanPreferencesKey("guard_service")
        val crashOptIn = booleanPreferencesKey("crash_opt_in")
        val appLinkUrl = stringPreferencesKey("app_link_url")
        val voiceWake = booleanPreferencesKey("voice_wake")
        val voiceWakePhrase = stringPreferencesKey("voice_wake_phrase")
        val voiceInputWait = intPreferencesKey("voice_input_wait_seconds")
        val voiceConfirmWait = intPreferencesKey("voice_confirm_wait_seconds")
        val calendarLinked = booleanPreferencesKey("calendar_linked")
    }

    override val settings: Flow<AppSettings> = context.settingsDataStore.data
        .catch { error ->
            if (error is IOException) emit(androidx.datastore.preferences.core.emptyPreferences()) else throw error
        }
        .map { it.toSettings() }

    override suspend fun current(): AppSettings = settings.first()

    override suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.settingsDataStore.edit { prefs ->
            val next = transform(prefs.toSettings())
            prefs[Keys.themeId] = next.themeId.name
            prefs[Keys.themeMode] = next.themeMode.name
            prefs[Keys.alarmVisualStyle] = next.alarmVisualStyle.name
            prefs[Keys.selectedReminderStyleId] = next.selectedReminderStyleId ?: ""
            prefs[Keys.disabledBuiltInStyles] = next.disabledBuiltInStyleIds
            prefs[Keys.customSeed] = next.customSeedArgb
            prefs[Keys.customBg] = next.customBgArgb
            prefs[Keys.defaultStrength] = next.defaultStrength.name
            prefs[Keys.defaultRepeat] = next.defaultRepeatIntervalMinutes
            prefs[Keys.defaultSnooze] = next.defaultSnoozeMinutes
            prefs[Keys.holdComplete] = next.holdToCompleteMillis.coerceIn(
                MIN_HOLD_COMPLETE_MILLIS,
                MAX_HOLD_COMPLETE_MILLIS,
            )
            prefs[Keys.quietEnabled] = next.quietHoursEnabled
            prefs[Keys.quietStart] = next.quietStartMinute
            prefs[Keys.quietEnd] = next.quietEndMinute
            prefs[Keys.soundUri] = next.soundUri ?: ""
            prefs[Keys.completionSound] = next.completionSoundEnabled
            prefs[Keys.dailyDigest] = next.dailyDigestEnabled
            prefs[Keys.dailyDigestHour] = next.dailyDigestHour.coerceIn(0, 23)
            prefs[Keys.dailyDigestMinute] = next.dailyDigestMinute.coerceIn(0, 59)
            prefs[Keys.dailyDigestStrength] = next.dailyDigestStrength.name
            prefs[Keys.autoEscalate] = next.autoEscalateDefault
            prefs[Keys.onboarded] = next.onboardingCompleted
            prefs[Keys.levelIntro] = next.levelIntroShown
            prefs[Keys.l4Accepted] = next.l4WarningAccepted
            prefs[Keys.mockLocation] = next.mockLocationEnabled
            prefs[Keys.guardService] = next.guardServiceEnabled
            prefs[Keys.crashOptIn] = next.crashReportOptIn
            prefs[Keys.appLinkUrl] = next.appLinkConfigUrl ?: ""
            prefs[Keys.voiceWake] = next.voiceWakeEnabled
            prefs[Keys.voiceWakePhrase] = next.voiceWakePhrase
            prefs[Keys.voiceInputWait] = next.voiceInputWaitSeconds
            prefs[Keys.voiceConfirmWait] = next.voiceConfirmWaitSeconds
            prefs[Keys.calendarLinked] = next.calendarLinkedEnabled
        }
    }

    private fun Preferences.toSettings(): AppSettings {
        val defaults = AppSettings()
        return AppSettings(
            themeId = this[Keys.themeId]?.let { runCatching { ThemeId.valueOf(it) }.getOrNull() } ?: defaults.themeId,
            themeMode = this[Keys.themeMode]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: defaults.themeMode,
            alarmVisualStyle = this[Keys.alarmVisualStyle]?.let {
                runCatching { AlarmVisualStyle.valueOf(it) }.getOrNull()
            } ?: defaults.alarmVisualStyle,
            selectedReminderStyleId = this[Keys.selectedReminderStyleId]?.takeIf { it.isNotBlank() },
            disabledBuiltInStyleIds = this[Keys.disabledBuiltInStyles]?.toSet() ?: emptySet(),
            customSeedArgb = this[Keys.customSeed] ?: defaults.customSeedArgb,
            customBgArgb = this[Keys.customBg] ?: defaults.customBgArgb,
            defaultStrength = this[Keys.defaultStrength]?.let {
                runCatching { StrengthLevel.valueOf(it) }.getOrNull()
            } ?: defaults.defaultStrength,
            defaultRepeatIntervalMinutes = this[Keys.defaultRepeat] ?: defaults.defaultRepeatIntervalMinutes,
            defaultSnoozeMinutes = this[Keys.defaultSnooze] ?: defaults.defaultSnoozeMinutes,
            holdToCompleteMillis = (this[Keys.holdComplete] ?: defaults.holdToCompleteMillis)
                .coerceIn(MIN_HOLD_COMPLETE_MILLIS, MAX_HOLD_COMPLETE_MILLIS),
            quietHoursEnabled = this[Keys.quietEnabled] ?: defaults.quietHoursEnabled,
            quietStartMinute = this[Keys.quietStart] ?: defaults.quietStartMinute,
            quietEndMinute = this[Keys.quietEnd] ?: defaults.quietEndMinute,
            soundUri = this[Keys.soundUri]?.takeIf { it.isNotBlank() },
            completionSoundEnabled = this[Keys.completionSound] ?: defaults.completionSoundEnabled,
            dailyDigestEnabled = this[Keys.dailyDigest] ?: defaults.dailyDigestEnabled,
            dailyDigestHour = (this[Keys.dailyDigestHour] ?: defaults.dailyDigestHour).coerceIn(0, 23),
            dailyDigestMinute = (this[Keys.dailyDigestMinute] ?: defaults.dailyDigestMinute).coerceIn(0, 59),
            dailyDigestStrength = this[Keys.dailyDigestStrength]?.let {
                runCatching { StrengthLevel.valueOf(it) }.getOrNull()
            } ?: defaults.dailyDigestStrength,
            autoEscalateDefault = this[Keys.autoEscalate] ?: defaults.autoEscalateDefault,
            onboardingCompleted = this[Keys.onboarded] ?: defaults.onboardingCompleted,
            levelIntroShown = this[Keys.levelIntro] ?: defaults.levelIntroShown,
            l4WarningAccepted = this[Keys.l4Accepted] ?: defaults.l4WarningAccepted,
            mockLocationEnabled = this[Keys.mockLocation] ?: defaults.mockLocationEnabled,
            guardServiceEnabled = this[Keys.guardService] ?: defaults.guardServiceEnabled,
            crashReportOptIn = this[Keys.crashOptIn] ?: defaults.crashReportOptIn,
            appLinkConfigUrl = this[Keys.appLinkUrl]?.takeIf { it.isNotBlank() },
            voiceWakeEnabled = this[Keys.voiceWake] ?: defaults.voiceWakeEnabled,
            voiceWakePhrase = this[Keys.voiceWakePhrase]
                ?.let(VoiceWakePhrase::normalizePhrase)
                ?.takeIf { it != VoiceWakeContract.LEGACY_DEFAULT_WAKE_PHRASE }
                ?.takeIf(VoiceWakePhrase::isValidPhrase)
                ?: defaults.voiceWakePhrase,
            voiceInputWaitSeconds = (this[Keys.voiceInputWait] ?: defaults.voiceInputWaitSeconds)
                .coerceIn(5, 60),
            voiceConfirmWaitSeconds = (this[Keys.voiceConfirmWait] ?: defaults.voiceConfirmWaitSeconds)
                .coerceIn(5, 60),
            calendarLinkedEnabled = this[Keys.calendarLinked] ?: defaults.calendarLinkedEnabled,
        )
    }
}
