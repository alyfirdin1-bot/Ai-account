package com.example.data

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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private val Context.assistantDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "priya_assistant_prefs"
)

class AssistantSettingsRepository(private val context: Context) {

    private object Keys {
        val VOICE_ID = stringPreferencesKey("voice_id")
        val WAKE_WORD_ENABLED = booleanPreferencesKey("wake_word_enabled")
        val WAKE_WORD_PHRASE = stringPreferencesKey("wake_word_phrase")
        val AUTO_REPLY_WHATSAPP = booleanPreferencesKey("auto_reply_whatsapp")
        val AUTO_REPLY_MESSENGER = booleanPreferencesKey("auto_reply_messenger")
        val AUTO_SPEAK_INCOMING_MESSAGES = booleanPreferencesKey("auto_speak_incoming_messages")
        val AUTO_REPLY_INSTRUCTION = stringPreferencesKey("auto_reply_instruction")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val APP_LOCK_PIN = stringPreferencesKey("app_lock_pin")
        val LOCKED_PACKAGES = stringSetPreferencesKey("locked_packages")
        val APP_LOCK_RELOCK_IMMEDIATELY = booleanPreferencesKey("app_lock_relock_immediately")
        val FLOATING_ORB_ENABLED = booleanPreferencesKey("floating_orb_enabled")
        val CALLER_ID_ANNOUNCE_ENABLED = booleanPreferencesKey("caller_id_announce_enabled")
        val AUTO_ANSWER_CALLS_ENABLED = booleanPreferencesKey("auto_answer_calls_enabled")
        val AUTO_ANSWER_DELAY_SECONDS = intPreferencesKey("auto_answer_delay_seconds")
        val AUTO_ANSWER_SPEAKER_ON = booleanPreferencesKey("auto_answer_speaker_on")

        // New Advanced Systems
        val INTRUDER_SELFIE_ENABLED = booleanPreferencesKey("intruder_selfie_enabled")
        val SOS_ENABLED = booleanPreferencesKey("sos_enabled")
        val SOS_SECRET_PHRASE = stringPreferencesKey("sos_secret_phrase")
        val SOS_CONTACT_NAME = stringPreferencesKey("sos_contact_name")
        val SOS_CONTACT_PHONE = stringPreferencesKey("sos_contact_phone")
        val FOCUS_MODE_ENABLED = booleanPreferencesKey("focus_mode_enabled")
        val FOCUS_END_TIME = longPreferencesKey("focus_end_time")
        val FOCUS_BLOCKED_PACKAGES = stringSetPreferencesKey("focus_blocked_packages")
        val FINANCE_AUTO_TRACK_ENABLED = booleanPreferencesKey("finance_auto_track_enabled")
        val OWNER_VOICE_LOCK_ENABLED = booleanPreferencesKey("owner_voice_lock_enabled")
        val VOICE_MATCH_THRESHOLD = intPreferencesKey("voice_match_threshold")
        val ANTI_NOISE_STRICT_MODE = booleanPreferencesKey("anti_noise_strict_mode")
        val OWNER_VOICEPRINT_JSON = stringPreferencesKey("owner_voiceprint_json")

        val MEMORIES_JSON = stringPreferencesKey("memories_json")
        val NOTES_JSON = stringPreferencesKey("notes_json")
        val REMINDERS_JSON = stringPreferencesKey("reminders_json")
        val FINANCE_JSON = stringPreferencesKey("finance_json")
        val INTRUDERS_JSON = stringPreferencesKey("intruders_json")
        val SMART_RULES_JSON = stringPreferencesKey("smart_rules_json")
        val USAGE_LIMITS_JSON = stringPreferencesKey("usage_limits_json")
        val AI_SQUAD_TASKS_JSON = stringPreferencesKey("ai_squad_tasks_json")
        val BEHAVIOR_MODE = stringPreferencesKey("behavior_mode")
        val CUSTOM_BEHAVIOR_PROMPT = stringPreferencesKey("custom_behavior_prompt")
        val USER_STYLE_SAMPLE_TEXT = stringPreferencesKey("user_style_sample_text")
        val STRICT_REPLY_GUARD = booleanPreferencesKey("strict_reply_guard")
        val CONTACT_PROFILES_JSON = stringPreferencesKey("contact_profiles_json")
        val AUTO_SEND_GALLERY_VIDEO = booleanPreferencesKey("auto_send_gallery_video")
        val AUTO_SEND_GALLERY_PHOTO = booleanPreferencesKey("auto_send_gallery_photo")
        val AUTO_REPLY_MEDIA_POOL_JSON = stringPreferencesKey("auto_reply_media_pool_json")
        val AVATAR_OUTFIT_ID = stringPreferencesKey("avatar_outfit_id")
        val CUSTOM_OUTFIT_1_PATH = stringPreferencesKey("custom_outfit_1_path")
        val CUSTOM_OUTFIT_2_PATH = stringPreferencesKey("custom_outfit_2_path")
        val AVATAR_HOME_ANIM_ENABLED = booleanPreferencesKey("avatar_home_anim_enabled")
        val FLOATING_CHARACTER_ENABLED = booleanPreferencesKey("floating_character_enabled")
        val OMNICHANNEL_MESSAGES_JSON = stringPreferencesKey("omnichannel_messages_json")
        val OMNICHANNEL_CHANNELS_JSON = stringPreferencesKey("omnichannel_channels_json")
        val SAVED_AI_KEYS_JSON = stringPreferencesKey("saved_ai_keys_json")
        val ACTIVE_CUSTOM_AI_KEY_ID = stringPreferencesKey("active_custom_ai_key_id")
        val SELECTED_BUILT_IN_MODEL_ID = stringPreferencesKey("selected_built_in_model_id")
        val ALWAYS_LIVE_WEB_SEARCH = booleanPreferencesKey("always_live_web_search")
        val SCAM_SHIELD_ENABLED = booleanPreferencesKey("scam_shield_enabled")
        val MORNING_BRIEFING_ENABLED = booleanPreferencesKey("morning_briefing_enabled")
        val MORNING_BRIEFING_HOUR = intPreferencesKey("morning_briefing_hour")
        val NIGHT_BRIEFING_ENABLED = booleanPreferencesKey("night_briefing_enabled")
        val NIGHT_BRIEFING_HOUR = intPreferencesKey("night_briefing_hour")
        val LAST_MORNING_BRIEFING_DATE = stringPreferencesKey("last_morning_briefing_date")
        val LAST_NIGHT_BRIEFING_DATE = stringPreferencesKey("last_night_briefing_date")
        val WORKFLOW_PIPELINES_JSON = stringPreferencesKey("workflow_pipelines_json")
        val CUSTOM_AI_BOTS_JSON = stringPreferencesKey("custom_ai_bots_json")
        val SCAM_ALERTS_JSON = stringPreferencesKey("scam_alerts_json")
        val DAILY_BRIEFINGS_JSON = stringPreferencesKey("daily_briefings_json")
        val VIDEO_STUDIO_PROJECTS_JSON = stringPreferencesKey("video_studio_projects_json")
        val ELEVENLABS_API_KEY = stringPreferencesKey("elevenlabs_api_key")
        val ELEVENLABS_VOICE_ID = stringPreferencesKey("elevenlabs_voice_id")
        val ELEVENLABS_ENABLED = booleanPreferencesKey("elevenlabs_enabled")
        val ELEVENLABS_MODEL_ID = stringPreferencesKey("elevenlabs_model_id")
        val LIVE_MONITOR_2D_PROJECTS_JSON = stringPreferencesKey("live_monitor_2d_projects_json")
    }

    val settingsFlow: Flow<AssistantSettings> = context.assistantDataStore.data.map { prefs ->
        AssistantSettings(
            voice = AssistantVoice.fromId(prefs[Keys.VOICE_ID] ?: AssistantVoice.AOEDE.id),
            wakeWordEnabled = prefs[Keys.WAKE_WORD_ENABLED] ?: true,
            wakeWordPhrase = prefs[Keys.WAKE_WORD_PHRASE] ?: "হ্যালো প্রিয়া",
            autoReplyWhatsApp = prefs[Keys.AUTO_REPLY_WHATSAPP] ?: true,
            autoReplyMessenger = prefs[Keys.AUTO_REPLY_MESSENGER] ?: true,
            autoSpeakIncomingMessages = prefs[Keys.AUTO_SPEAK_INCOMING_MESSAGES] ?: true,
            autoReplyInstruction = prefs[Keys.AUTO_REPLY_INSTRUCTION]
                ?: "ভদ্র, স্বাভাবিক ও সংক্ষিপ্ত বাংলায় উত্তর দাও",
            appLockEnabled = prefs[Keys.APP_LOCK_ENABLED] ?: true,
            appLockPin = prefs[Keys.APP_LOCK_PIN] ?: "1234",
            lockedPackages = prefs[Keys.LOCKED_PACKAGES] ?: emptySet(),
            appLockRelockImmediately = prefs[Keys.APP_LOCK_RELOCK_IMMEDIATELY] ?: true,
            floatingOrbEnabled = prefs[Keys.FLOATING_ORB_ENABLED] ?: false,
            callerIdAnnounceEnabled = prefs[Keys.CALLER_ID_ANNOUNCE_ENABLED] ?: true,
            autoAnswerCallsEnabled = prefs[Keys.AUTO_ANSWER_CALLS_ENABLED] ?: true,
            autoAnswerDelaySeconds = (prefs[Keys.AUTO_ANSWER_DELAY_SECONDS] ?: 3).coerceIn(2, 6),
            autoAnswerSpeakerOn = prefs[Keys.AUTO_ANSWER_SPEAKER_ON] ?: false,
            intruderSelfieEnabled = prefs[Keys.INTRUDER_SELFIE_ENABLED] ?: true,
            sosEnabled = prefs[Keys.SOS_ENABLED] ?: true,
            sosSecretPhrase = prefs[Keys.SOS_SECRET_PHRASE] ?: "বাঁচাও প্রিয়া",
            sosContactName = prefs[Keys.SOS_CONTACT_NAME] ?: "",
            sosContactPhone = prefs[Keys.SOS_CONTACT_PHONE] ?: "",
            focusModeEnabled = prefs[Keys.FOCUS_MODE_ENABLED] ?: false,
            focusEndTimeMillis = prefs[Keys.FOCUS_END_TIME] ?: 0L,
            focusBlockedPackages = prefs[Keys.FOCUS_BLOCKED_PACKAGES] ?: emptySet(),
            financeAutoTrackEnabled = prefs[Keys.FINANCE_AUTO_TRACK_ENABLED] ?: true,
            ownerVoiceLockEnabled = prefs[Keys.OWNER_VOICE_LOCK_ENABLED] ?: (prefs[Keys.OWNER_VOICEPRINT_JSON] != null),
            voiceMatchThresholdPercent = (prefs[Keys.VOICE_MATCH_THRESHOLD] ?: 50).coerceIn(35, 90),
            antiNoiseStrictMode = prefs[Keys.ANTI_NOISE_STRICT_MODE] ?: true,
            ownerVoiceprint = parseVoiceprint(prefs[Keys.OWNER_VOICEPRINT_JSON]),
            behaviorMode = PriyaBehaviorMode.fromId(prefs[Keys.BEHAVIOR_MODE] ?: PriyaBehaviorMode.WIFE.id),
            customBehaviorPrompt = prefs[Keys.CUSTOM_BEHAVIOR_PROMPT] ?: "",
            userStyleSampleText = prefs[Keys.USER_STYLE_SAMPLE_TEXT] ?: "",
            strictNoHallucinationGuard = prefs[Keys.STRICT_REPLY_GUARD] ?: true,
            autoSendGalleryVideoOnRequest = prefs[Keys.AUTO_SEND_GALLERY_VIDEO] ?: true,
            autoSendGalleryPhotoOnRequest = prefs[Keys.AUTO_SEND_GALLERY_PHOTO] ?: true,
            avatarOutfit = PriyaAvatarOutfit.fromId(prefs[Keys.AVATAR_OUTFIT_ID] ?: PriyaAvatarOutfit.CLASSIC.id),
            customOutfit1Path = prefs[Keys.CUSTOM_OUTFIT_1_PATH] ?: "",
            customOutfit2Path = prefs[Keys.CUSTOM_OUTFIT_2_PATH] ?: "",
            avatarHomeAnimEnabled = prefs[Keys.AVATAR_HOME_ANIM_ENABLED] ?: true,
            floatingCharacterEnabled = prefs[Keys.FLOATING_CHARACTER_ENABLED] ?: false,
            activeCustomAiKeyId = prefs[Keys.ACTIVE_CUSTOM_AI_KEY_ID] ?: "",
            selectedBuiltInModelId = prefs[Keys.SELECTED_BUILT_IN_MODEL_ID] ?: BuiltInFreeAiModel.GEMINI_4_LIVE_WEB.id,
            alwaysLiveWebSearch = prefs[Keys.ALWAYS_LIVE_WEB_SEARCH] ?: true,
            scamShieldEnabled = prefs[Keys.SCAM_SHIELD_ENABLED] ?: true,
            morningBriefingEnabled = prefs[Keys.MORNING_BRIEFING_ENABLED] ?: true,
            morningBriefingHour = (prefs[Keys.MORNING_BRIEFING_HOUR] ?: 8).coerceIn(4, 12),
            nightBriefingEnabled = prefs[Keys.NIGHT_BRIEFING_ENABLED] ?: true,
            nightBriefingHour = (prefs[Keys.NIGHT_BRIEFING_HOUR] ?: 21).coerceIn(17, 23),
            lastMorningBriefingDate = prefs[Keys.LAST_MORNING_BRIEFING_DATE] ?: "",
            lastNightBriefingDate = prefs[Keys.LAST_NIGHT_BRIEFING_DATE] ?: "",
            elevenLabsApiKey = prefs[Keys.ELEVENLABS_API_KEY] ?: "",
            elevenLabsVoiceId = prefs[Keys.ELEVENLABS_VOICE_ID] ?: "",
            elevenLabsEnabled = prefs[Keys.ELEVENLABS_ENABLED] ?: true,
            elevenLabsModelId = prefs[Keys.ELEVENLABS_MODEL_ID] ?: "eleven_multilingual_v2"
        )
    }

    val contactProfilesFlow: Flow<List<ContactReplyProfile>> = context.assistantDataStore.data.map { prefs ->
        parseContactProfiles(prefs[Keys.CONTACT_PROFILES_JSON])
    }

    val autoReplyMediaPoolFlow: Flow<List<AutoReplyMediaItem>> = context.assistantDataStore.data.map { prefs ->
        parseAutoReplyMediaPool(prefs[Keys.AUTO_REPLY_MEDIA_POOL_JSON])
    }

    val memoriesFlow: Flow<List<MemoryItem>> = context.assistantDataStore.data.map { prefs ->
        parseMemories(prefs[Keys.MEMORIES_JSON])
    }

    val voiceNotesFlow: Flow<List<VoiceNote>> = context.assistantDataStore.data.map { prefs ->
        parseNotes(prefs[Keys.NOTES_JSON])
    }

    val remindersFlow: Flow<List<SmartReminder>> = context.assistantDataStore.data.map { prefs ->
        parseReminders(prefs[Keys.REMINDERS_JSON])
    }

    val financeFlow: Flow<List<FinanceTransaction>> = context.assistantDataStore.data.map { prefs ->
        parseFinance(prefs[Keys.FINANCE_JSON])
    }

    val intrudersFlow: Flow<List<IntruderLogEntry>> = context.assistantDataStore.data.map { prefs ->
        parseIntruders(prefs[Keys.INTRUDERS_JSON])
    }

    val smartRulesFlow: Flow<List<SmartRule>> = context.assistantDataStore.data.map { prefs ->
        parseSmartRules(prefs[Keys.SMART_RULES_JSON])
    }

    val usageLimitsFlow: Flow<List<AppUsageLimit>> = context.assistantDataStore.data.map { prefs ->
        parseUsageLimits(prefs[Keys.USAGE_LIMITS_JSON])
    }

    val squadTasksFlow: Flow<List<AiSquadTaskItem>> = context.assistantDataStore.data.map { prefs ->
        parseSquadTasks(prefs[Keys.AI_SQUAD_TASKS_JSON])
    }

    suspend fun getCurrentSettings(): AssistantSettings = settingsFlow.first()
    suspend fun getCurrentMemories(): List<MemoryItem> = memoriesFlow.first()
    suspend fun getCurrentNotes(): List<VoiceNote> = voiceNotesFlow.first()
    suspend fun getCurrentReminders(): List<SmartReminder> = remindersFlow.first()
    suspend fun getCurrentFinance(): List<FinanceTransaction> = financeFlow.first()
    suspend fun getCurrentIntruders(): List<IntruderLogEntry> = intrudersFlow.first()
    suspend fun getCurrentSmartRules(): List<SmartRule> = smartRulesFlow.first()
    suspend fun getCurrentUsageLimits(): List<AppUsageLimit> = usageLimitsFlow.first()
    suspend fun getCurrentSquadTasks(): List<AiSquadTaskItem> = squadTasksFlow.first()
    suspend fun getCurrentContactProfiles(): List<ContactReplyProfile> = contactProfilesFlow.first()
    suspend fun getCurrentAutoReplyMediaPool(): List<AutoReplyMediaItem> = autoReplyMediaPoolFlow.first()

    suspend fun addSquadTask(task: AiSquadTaskItem) {
        context.assistantDataStore.edit { prefs ->
            val current = parseSquadTasks(prefs[Keys.AI_SQUAD_TASKS_JSON]).toMutableList()
            current.removeAll { it.id == task.id }
            current.add(0, task)
            prefs[Keys.AI_SQUAD_TASKS_JSON] = serializeSquadTasks(current.take(100))
        }
    }

    suspend fun deleteSquadTask(id: String) {
        context.assistantDataStore.edit { prefs ->
            val current = parseSquadTasks(prefs[Keys.AI_SQUAD_TASKS_JSON]).filterNot { it.id == id }
            prefs[Keys.AI_SQUAD_TASKS_JSON] = serializeSquadTasks(current)
        }
    }

    suspend fun clearSquadTasks() {
        context.assistantDataStore.edit { prefs ->
            prefs.remove(Keys.AI_SQUAD_TASKS_JSON)
        }
    }

    suspend fun setVoice(voice: AssistantVoice) {
        context.assistantDataStore.edit { it[Keys.VOICE_ID] = voice.id }
    }

    suspend fun setBehaviorMode(mode: PriyaBehaviorMode, customPrompt: String? = null) {
        context.assistantDataStore.edit { prefs ->
            prefs[Keys.BEHAVIOR_MODE] = mode.id
            if (customPrompt != null) {
                prefs[Keys.CUSTOM_BEHAVIOR_PROMPT] = customPrompt.trim()
            } else if (mode != PriyaBehaviorMode.CUSTOM) {
                prefs[Keys.CUSTOM_BEHAVIOR_PROMPT] = ""
            }
        }
    }

    suspend fun setWakeWordEnabled(enabled: Boolean) {
        context.assistantDataStore.edit { it[Keys.WAKE_WORD_ENABLED] = enabled }
    }

    suspend fun setWakeWordPhrase(phrase: String) {
        val clean = phrase.trim().ifEmpty { "হ্যালো প্রিয়া" }
        context.assistantDataStore.edit { it[Keys.WAKE_WORD_PHRASE] = clean }
    }

    suspend fun setAutoReplyWhatsApp(enabled: Boolean) {
        context.assistantDataStore.edit { it[Keys.AUTO_REPLY_WHATSAPP] = enabled }
    }

    suspend fun setAutoReplyMessenger(enabled: Boolean) {
        context.assistantDataStore.edit { it[Keys.AUTO_REPLY_MESSENGER] = enabled }
    }

    suspend fun setAutoSpeakIncomingMessages(enabled: Boolean) {
        context.assistantDataStore.edit { it[Keys.AUTO_SPEAK_INCOMING_MESSAGES] = enabled }
    }

    suspend fun setAutoReplyInstruction(instruction: String) {
        context.assistantDataStore.edit { it[Keys.AUTO_REPLY_INSTRUCTION] = instruction.trim() }
    }

    suspend fun setUserReplyStyleProfile(sampleText: String, strictGuard: Boolean) {
        context.assistantDataStore.edit { prefs ->
            prefs[Keys.USER_STYLE_SAMPLE_TEXT] = sampleText.trim()
            prefs[Keys.STRICT_REPLY_GUARD] = strictGuard
        }
    }

    suspend fun upsertContactProfile(profile: ContactReplyProfile) {
        val cleanName = profile.contactNameOrKeyword.trim()
        if (cleanName.isEmpty()) return
        context.assistantDataStore.edit { prefs ->
            val current = parseContactProfiles(prefs[Keys.CONTACT_PROFILES_JSON])
                .filterNot {
                    it.id == profile.id ||
                        it.contactNameOrKeyword.equals(cleanName, ignoreCase = true)
                }
            val updated = (listOf(profile.copy(contactNameOrKeyword = cleanName)) + current).take(50)
            prefs[Keys.CONTACT_PROFILES_JSON] = serializeContactProfiles(updated)
        }
    }

    suspend fun deleteContactProfile(id: String) {
        context.assistantDataStore.edit { prefs ->
            val updated = parseContactProfiles(prefs[Keys.CONTACT_PROFILES_JSON]).filterNot { it.id == id }
            prefs[Keys.CONTACT_PROFILES_JSON] = serializeContactProfiles(updated)
        }
    }

    suspend fun setAutoSendGalleryVideo(enabled: Boolean) {
        context.assistantDataStore.edit { it[Keys.AUTO_SEND_GALLERY_VIDEO] = enabled }
    }

    suspend fun setAutoSendGalleryPhoto(enabled: Boolean) {
        context.assistantDataStore.edit { it[Keys.AUTO_SEND_GALLERY_PHOTO] = enabled }
    }

    suspend fun addAutoReplyMediaItems(items: List<AutoReplyMediaItem>) {
        if (items.isEmpty()) return
        context.assistantDataStore.edit { prefs ->
            val current = parseAutoReplyMediaPool(prefs[Keys.AUTO_REPLY_MEDIA_POOL_JSON])
            val merged = (items + current)
                .distinctBy { it.localPath }
                .take(40)
            prefs[Keys.AUTO_REPLY_MEDIA_POOL_JSON] = serializeAutoReplyMediaPool(merged)
        }
    }

    suspend fun deleteAutoReplyMediaItem(id: String) {
        context.assistantDataStore.edit { prefs ->
            val current = parseAutoReplyMediaPool(prefs[Keys.AUTO_REPLY_MEDIA_POOL_JSON])
            current.firstOrNull { it.id == id }?.let { item ->
                runCatching { java.io.File(item.localPath).delete() }
            }
            val updated = current.filterNot { it.id == id }
            prefs[Keys.AUTO_REPLY_MEDIA_POOL_JSON] = serializeAutoReplyMediaPool(updated)
        }
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        context.assistantDataStore.edit { it[Keys.APP_LOCK_ENABLED] = enabled }
    }

    suspend fun setAppLockPin(pin: String) {
        val normalized = pin.filter { it.isDigit() }.take(6)
        if (normalized.length >= 4) {
            context.assistantDataStore.edit { it[Keys.APP_LOCK_PIN] = normalized }
        }
    }

    suspend fun toggleLockedPackage(packageName: String) {
        context.assistantDataStore.edit { prefs ->
            val current = prefs[Keys.LOCKED_PACKAGES]?.toMutableSet() ?: mutableSetOf()
            if (current.contains(packageName)) current.remove(packageName) else current.add(packageName)
            prefs[Keys.LOCKED_PACKAGES] = current
        }
    }

    suspend fun setPackageLocked(packageName: String, locked: Boolean) {
        context.assistantDataStore.edit { prefs ->
            val current = prefs[Keys.LOCKED_PACKAGES]?.toMutableSet() ?: mutableSetOf()
            if (locked) current.add(packageName) else current.remove(packageName)
            prefs[Keys.LOCKED_PACKAGES] = current
        }
    }

    suspend fun setAppLockRelockImmediately(immediately: Boolean) {
        context.assistantDataStore.edit { it[Keys.APP_LOCK_RELOCK_IMMEDIATELY] = immediately }
    }

    suspend fun setFloatingOrbEnabled(enabled: Boolean) {
        context.assistantDataStore.edit { it[Keys.FLOATING_ORB_ENABLED] = enabled }
    }

    suspend fun setAvatarOutfit(outfit: PriyaAvatarOutfit) {
        context.assistantDataStore.edit { it[Keys.AVATAR_OUTFIT_ID] = outfit.id }
    }

    suspend fun setCustomOutfitPath(slot: Int, localPath: String) {
        context.assistantDataStore.edit { prefs ->
            if (slot == 1) {
                prefs[Keys.CUSTOM_OUTFIT_1_PATH] = localPath
                if (localPath.isNotBlank()) prefs[Keys.AVATAR_OUTFIT_ID] = PriyaAvatarOutfit.CUSTOM_1.id
            } else {
                prefs[Keys.CUSTOM_OUTFIT_2_PATH] = localPath
                if (localPath.isNotBlank()) prefs[Keys.AVATAR_OUTFIT_ID] = PriyaAvatarOutfit.CUSTOM_2.id
            }
        }
    }

    suspend fun setAvatarHomeAnimEnabled(enabled: Boolean) {
        context.assistantDataStore.edit { it[Keys.AVATAR_HOME_ANIM_ENABLED] = enabled }
    }

    suspend fun setFloatingCharacterEnabled(enabled: Boolean) {
        context.assistantDataStore.edit { it[Keys.FLOATING_CHARACTER_ENABLED] = enabled }
    }

    suspend fun setCallerIdAnnounceEnabled(enabled: Boolean) {
        context.assistantDataStore.edit { it[Keys.CALLER_ID_ANNOUNCE_ENABLED] = enabled }
    }

    suspend fun setAutoAnswerCallsEnabled(enabled: Boolean) {
        context.assistantDataStore.edit { it[Keys.AUTO_ANSWER_CALLS_ENABLED] = enabled }
    }

    suspend fun setAutoAnswerDelaySeconds(seconds: Int) {
        context.assistantDataStore.edit { it[Keys.AUTO_ANSWER_DELAY_SECONDS] = seconds.coerceIn(2, 6) }
    }

    suspend fun setAutoAnswerSpeakerOn(enabled: Boolean) {
        context.assistantDataStore.edit { it[Keys.AUTO_ANSWER_SPEAKER_ON] = enabled }
    }

    suspend fun setIntruderSelfieEnabled(enabled: Boolean) {
        context.assistantDataStore.edit { it[Keys.INTRUDER_SELFIE_ENABLED] = enabled }
    }

    suspend fun updateSosConfig(enabled: Boolean, secretPhrase: String, contactName: String, contactPhone: String) {
        context.assistantDataStore.edit { prefs ->
            prefs[Keys.SOS_ENABLED] = enabled
            prefs[Keys.SOS_SECRET_PHRASE] = secretPhrase.trim().ifEmpty { "বাঁচাও প্রিয়া" }
            prefs[Keys.SOS_CONTACT_NAME] = contactName.trim()
            prefs[Keys.SOS_CONTACT_PHONE] = contactPhone.trim()
        }
    }

    suspend fun setFocusSession(enabled: Boolean, endTimeMillis: Long, blockedPackages: Set<String>? = null) {
        context.assistantDataStore.edit { prefs ->
            prefs[Keys.FOCUS_MODE_ENABLED] = enabled
            prefs[Keys.FOCUS_END_TIME] = endTimeMillis
            if (blockedPackages != null) {
                prefs[Keys.FOCUS_BLOCKED_PACKAGES] = blockedPackages
            }
        }
    }

    suspend fun toggleFocusPackage(packageName: String) {
        context.assistantDataStore.edit { prefs ->
            val current = prefs[Keys.FOCUS_BLOCKED_PACKAGES]?.toMutableSet() ?: mutableSetOf()
            if (current.contains(packageName)) current.remove(packageName) else current.add(packageName)
            prefs[Keys.FOCUS_BLOCKED_PACKAGES] = current
        }
    }

    suspend fun setFinanceAutoTrackEnabled(enabled: Boolean) {
        context.assistantDataStore.edit { it[Keys.FINANCE_AUTO_TRACK_ENABLED] = enabled }
    }

    suspend fun setOwnerVoiceLockEnabled(enabled: Boolean) {
        context.assistantDataStore.edit { it[Keys.OWNER_VOICE_LOCK_ENABLED] = enabled }
    }

    suspend fun setVoiceMatchThresholdPercent(percent: Int) {
        context.assistantDataStore.edit {
            it[Keys.VOICE_MATCH_THRESHOLD] = percent.coerceIn(35, 90)
        }
    }

    suspend fun setAntiNoiseStrictMode(enabled: Boolean) {
        context.assistantDataStore.edit { it[Keys.ANTI_NOISE_STRICT_MODE] = enabled }
    }

    suspend fun saveOwnerVoiceprint(profile: OwnerVoiceprintProfile, autoEnableLock: Boolean = true) {
        context.assistantDataStore.edit { prefs ->
            prefs[Keys.OWNER_VOICEPRINT_JSON] = serializeVoiceprint(profile)
            if (autoEnableLock) {
                prefs[Keys.OWNER_VOICE_LOCK_ENABLED] = true
                prefs[Keys.VOICE_MATCH_THRESHOLD] = profile.benchmarkRatingPercent.coerceIn(35, 90)
            }
        }
    }

    suspend fun clearOwnerVoiceprint() {
        context.assistantDataStore.edit { prefs ->
            prefs.remove(Keys.OWNER_VOICEPRINT_JSON)
            prefs[Keys.OWNER_VOICE_LOCK_ENABLED] = false
        }
    }

    suspend fun addMemory(fact: String): MemoryItem {
        val item = MemoryItem(id = UUID.randomUUID().toString(), fact = fact.trim())
        context.assistantDataStore.edit { prefs ->
            val updated = (listOf(item) + parseMemories(prefs[Keys.MEMORIES_JSON])).take(40)
            prefs[Keys.MEMORIES_JSON] = serializeMemories(updated)
        }
        return item
    }

    suspend fun deleteMemory(id: String) {
        context.assistantDataStore.edit { prefs ->
            val updated = parseMemories(prefs[Keys.MEMORIES_JSON]).filterNot { it.id == id }
            prefs[Keys.MEMORIES_JSON] = serializeMemories(updated)
        }
    }

    suspend fun addVoiceNote(title: String, content: String): VoiceNote {
        val note = VoiceNote(
            id = UUID.randomUUID().toString(),
            title = title.trim().ifEmpty { "ভয়েস নোট" },
            content = content.trim()
        )
        context.assistantDataStore.edit { prefs ->
            val updated = (listOf(note) + parseNotes(prefs[Keys.NOTES_JSON])).take(50)
            prefs[Keys.NOTES_JSON] = serializeNotes(updated)
        }
        return note
    }

    suspend fun deleteVoiceNote(id: String) {
        context.assistantDataStore.edit { prefs ->
            val updated = parseNotes(prefs[Keys.NOTES_JSON]).filterNot { it.id == id }
            prefs[Keys.NOTES_JSON] = serializeNotes(updated)
        }
    }

    suspend fun addReminder(title: String, triggerAtMillis: Long): SmartReminder {
        val reminder = SmartReminder(
            id = UUID.randomUUID().toString(),
            title = title.trim(),
            triggerAtMillis = triggerAtMillis
        )
        context.assistantDataStore.edit { prefs ->
            val updated = (listOf(reminder) + parseReminders(prefs[Keys.REMINDERS_JSON])).take(40)
            prefs[Keys.REMINDERS_JSON] = serializeReminders(updated)
        }
        return reminder
    }

    suspend fun toggleReminderCompleted(id: String) {
        context.assistantDataStore.edit { prefs ->
            val updated = parseReminders(prefs[Keys.REMINDERS_JSON]).map {
                if (it.id == id) it.copy(isCompleted = !it.isCompleted) else it
            }
            prefs[Keys.REMINDERS_JSON] = serializeReminders(updated)
        }
    }

    suspend fun deleteReminder(id: String) {
        context.assistantDataStore.edit { prefs ->
            val updated = parseReminders(prefs[Keys.REMINDERS_JSON]).filterNot { it.id == id }
            prefs[Keys.REMINDERS_JSON] = serializeReminders(updated)
        }
    }

    suspend fun addFinanceTransaction(tx: FinanceTransaction) {
        context.assistantDataStore.edit { prefs ->
            val existing = parseFinance(prefs[Keys.FINANCE_JSON])
            // Deduplicate identical notifications arriving within 15 seconds
            val duplicate = existing.any {
                it.amountBdt == tx.amountBdt &&
                    it.provider == tx.provider &&
                    it.type == tx.type &&
                    kotlin.math.abs(it.timestampMillis - tx.timestampMillis) < 15_000L
            }
            if (!duplicate) {
                val updated = (listOf(tx) + existing).take(120)
                prefs[Keys.FINANCE_JSON] = serializeFinance(updated)
            }
        }
    }

    suspend fun deleteFinanceTransaction(id: String) {
        context.assistantDataStore.edit { prefs ->
            val updated = parseFinance(prefs[Keys.FINANCE_JSON]).filterNot { it.id == id }
            prefs[Keys.FINANCE_JSON] = serializeFinance(updated)
        }
    }

    suspend fun addIntruderLog(entry: IntruderLogEntry) {
        context.assistantDataStore.edit { prefs ->
            val updated = (listOf(entry) + parseIntruders(prefs[Keys.INTRUDERS_JSON])).take(25)
            prefs[Keys.INTRUDERS_JSON] = serializeIntruders(updated)
        }
    }

    suspend fun deleteIntruderLog(id: String) {
        context.assistantDataStore.edit { prefs ->
            val current = parseIntruders(prefs[Keys.INTRUDERS_JSON])
            current.firstOrNull { it.id == id }?.let { entry ->
                runCatching { java.io.File(entry.imagePath).delete() }
            }
            val updated = current.filterNot { it.id == id }
            prefs[Keys.INTRUDERS_JSON] = serializeIntruders(updated)
        }
    }

    suspend fun clearIntruderLogs() {
        context.assistantDataStore.edit { prefs ->
            parseIntruders(prefs[Keys.INTRUDERS_JSON]).forEach { entry ->
                runCatching { java.io.File(entry.imagePath).delete() }
            }
            prefs[Keys.INTRUDERS_JSON] = "[]"
        }
    }

    suspend fun addSmartRule(rule: SmartRule) {
        context.assistantDataStore.edit { prefs ->
            val updated = (listOf(rule) + parseSmartRules(prefs[Keys.SMART_RULES_JSON])).take(20)
            prefs[Keys.SMART_RULES_JSON] = serializeSmartRules(updated)
        }
    }

    suspend fun toggleSmartRule(id: String) {
        context.assistantDataStore.edit { prefs ->
            val updated = parseSmartRules(prefs[Keys.SMART_RULES_JSON]).map {
                if (it.id == id) it.copy(enabled = !it.enabled) else it
            }
            prefs[Keys.SMART_RULES_JSON] = serializeSmartRules(updated)
        }
    }

    suspend fun deleteSmartRule(id: String) {
        context.assistantDataStore.edit { prefs ->
            val updated = parseSmartRules(prefs[Keys.SMART_RULES_JSON]).filterNot { it.id == id }
            prefs[Keys.SMART_RULES_JSON] = serializeSmartRules(updated)
        }
    }

    suspend fun setAppUsageLimit(limit: AppUsageLimit) {
        context.assistantDataStore.edit { prefs ->
            val current = parseUsageLimits(prefs[Keys.USAGE_LIMITS_JSON])
                .filterNot { it.packageName == limit.packageName }
            val updated = if (limit.dailyLimitMinutes > 0) {
                (listOf(limit) + current).take(30)
            } else {
                current
            }
            prefs[Keys.USAGE_LIMITS_JSON] = serializeUsageLimits(updated)
        }
    }

    private fun parseMemories(raw: String?): List<MemoryItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                MemoryItem(
                    id = obj.getString("id"),
                    fact = obj.getString("fact"),
                    createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis())
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeMemories(items: List<MemoryItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(JSONObject().apply {
                put("id", item.id)
                put("fact", item.fact)
                put("createdAtMillis", item.createdAtMillis)
            })
        }
        return arr.toString()
    }

    private fun parseNotes(raw: String?): List<VoiceNote> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                VoiceNote(
                    id = obj.getString("id"),
                    title = obj.getString("title"),
                    content = obj.getString("content"),
                    createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis())
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeNotes(items: List<VoiceNote>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(JSONObject().apply {
                put("id", item.id)
                put("title", item.title)
                put("content", item.content)
                put("createdAtMillis", item.createdAtMillis)
            })
        }
        return arr.toString()
    }

    private fun parseReminders(raw: String?): List<SmartReminder> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                SmartReminder(
                    id = obj.getString("id"),
                    title = obj.getString("title"),
                    triggerAtMillis = obj.getLong("triggerAtMillis"),
                    isCompleted = obj.optBoolean("isCompleted", false)
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeReminders(items: List<SmartReminder>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(JSONObject().apply {
                put("id", item.id)
                put("title", item.title)
                put("triggerAtMillis", item.triggerAtMillis)
                put("isCompleted", item.isCompleted)
            })
        }
        return arr.toString()
    }

    private fun parseFinance(raw: String?): List<FinanceTransaction> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                FinanceTransaction(
                    id = obj.getString("id"),
                    type = if (obj.optString("type") == FinanceType.INCOME.name) FinanceType.INCOME else FinanceType.EXPENSE,
                    amountBdt = obj.optDouble("amountBdt", 0.0),
                    provider = obj.optString("provider", "Manual"),
                    title = obj.optString("title", ""),
                    note = obj.optString("note", ""),
                    timestampMillis = obj.optLong("timestampMillis", System.currentTimeMillis())
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeFinance(items: List<FinanceTransaction>): String {
        val arr = JSONArray()
        items.forEach { tx ->
            arr.put(JSONObject().apply {
                put("id", tx.id)
                put("type", tx.type.name)
                put("amountBdt", tx.amountBdt)
                put("provider", tx.provider)
                put("title", tx.title)
                put("note", tx.note)
                put("timestampMillis", tx.timestampMillis)
            })
        }
        return arr.toString()
    }

    private fun parseIntruders(raw: String?): List<IntruderLogEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                IntruderLogEntry(
                    id = obj.getString("id"),
                    packageName = obj.optString("packageName", ""),
                    appLabel = obj.optString("appLabel", "Locked App"),
                    imagePath = obj.optString("imagePath", ""),
                    timestampMillis = obj.optLong("timestampMillis", System.currentTimeMillis())
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeIntruders(items: List<IntruderLogEntry>): String {
        val arr = JSONArray()
        items.forEach { entry ->
            arr.put(JSONObject().apply {
                put("id", entry.id)
                put("packageName", entry.packageName)
                put("appLabel", entry.appLabel)
                put("imagePath", entry.imagePath)
                put("timestampMillis", entry.timestampMillis)
            })
        }
        return arr.toString()
    }

    private fun parseSmartRules(raw: String?): List<SmartRule> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                SmartRule(
                    id = obj.getString("id"),
                    nameBn = obj.getString("nameBn"),
                    triggerType = obj.optString("triggerType", "WIFI"),
                    wifiSsid = obj.optString("wifiSsid", ""),
                    latitude = obj.optDouble("latitude", 0.0),
                    longitude = obj.optDouble("longitude", 0.0),
                    radiusMeters = obj.optInt("radiusMeters", 150),
                    routineKey = obj.optString("routineKey", "office"),
                    enabled = obj.optBoolean("enabled", true)
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeSmartRules(items: List<SmartRule>): String {
        val arr = JSONArray()
        items.forEach { r ->
            arr.put(JSONObject().apply {
                put("id", r.id)
                put("nameBn", r.nameBn)
                put("triggerType", r.triggerType)
                put("wifiSsid", r.wifiSsid)
                put("latitude", r.latitude)
                put("longitude", r.longitude)
                put("radiusMeters", r.radiusMeters)
                put("routineKey", r.routineKey)
                put("enabled", r.enabled)
            })
        }
        return arr.toString()
    }

    private fun parseUsageLimits(raw: String?): List<AppUsageLimit> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                AppUsageLimit(
                    packageName = obj.getString("packageName"),
                    appName = obj.optString("appName", obj.getString("packageName")),
                    dailyLimitMinutes = obj.optInt("dailyLimitMinutes", 30)
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeUsageLimits(items: List<AppUsageLimit>): String {
        val arr = JSONArray()
        items.forEach { limit ->
            arr.put(JSONObject().apply {
                put("packageName", limit.packageName)
                put("appName", limit.appName)
                put("dailyLimitMinutes", limit.dailyLimitMinutes)
            })
        }
        return arr.toString()
    }

    private fun parseVoiceprint(raw: String?): OwnerVoiceprintProfile? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
            val obj = JSONObject(raw)
            val vecArr = obj.getJSONArray("featureVector")
            val vec = (0 until vecArr.length()).map { vecArr.getDouble(it).toFloat() }
            if (vec.isEmpty()) return null
            OwnerVoiceprintProfile(
                featureVector = vec,
                baselinePitchHz = obj.optDouble("baselinePitchHz", 155.0).toFloat(),
                sampleCount = obj.optInt("sampleCount", 1),
                updatedAtMillis = obj.optLong("updatedAtMillis", System.currentTimeMillis()),
                benchmarkRatingPercent = obj.optInt("benchmarkRatingPercent", 50)
            )
        }.getOrNull()
    }

    private fun serializeVoiceprint(profile: OwnerVoiceprintProfile): String {
        val vecArr = JSONArray()
        profile.featureVector.forEach { vecArr.put(it.toDouble()) }
        return JSONObject().apply {
            put("featureVector", vecArr)
            put("baselinePitchHz", profile.baselinePitchHz.toDouble())
            put("sampleCount", profile.sampleCount)
            put("updatedAtMillis", profile.updatedAtMillis)
            put("benchmarkRatingPercent", profile.benchmarkRatingPercent)
        }.toString()
    }

    private fun parseSquadTasks(raw: String?): List<AiSquadTaskItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { idx ->
                val obj = arr.getJSONObject(idx)
                AiSquadTaskItem(
                    id = obj.optString("id", UUID.randomUUID().toString()),
                    agentId = obj.optString("agentId", "aryan"),
                    agentNameBn = obj.optString("agentNameBn", "আরিয়ান"),
                    promptTitle = obj.optString("promptTitle", ""),
                    outputContent = obj.optString("outputContent", ""),
                    timestampMillis = obj.optLong("timestampMillis", System.currentTimeMillis()),
                    isDelivered = obj.optBoolean("isDelivered", false),
                    category = obj.optString("category", "টাস্ক")
                )
            }
        }.getOrElse { emptyList() }
    }

    private fun serializeSquadTasks(tasks: List<AiSquadTaskItem>): String {
        val arr = JSONArray()
        for (t in tasks) {
            arr.put(JSONObject().apply {
                put("id", t.id)
                put("agentId", t.agentId)
                put("agentNameBn", t.agentNameBn)
                put("promptTitle", t.promptTitle)
                put("outputContent", t.outputContent)
                put("timestampMillis", t.timestampMillis)
                put("isDelivered", t.isDelivered)
                put("category", t.category)
            })
        }
        return arr.toString()
    }

    private fun parseContactProfiles(raw: String?): List<ContactReplyProfile> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                ContactReplyProfile(
                    id = obj.optString("id", UUID.randomUUID().toString()),
                    contactNameOrKeyword = obj.getString("contactNameOrKeyword"),
                    relation = ContactRelationType.fromId(obj.optString("relation", "acquaintance")),
                    customToneNote = obj.optString("customToneNote", ""),
                    sampleUserPhrases = obj.optString("sampleUserPhrases", ""),
                    autoReplyAllowed = obj.optBoolean("autoReplyAllowed", true)
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeContactProfiles(items: List<ContactReplyProfile>): String {
        val arr = JSONArray()
        items.forEach { p ->
            arr.put(JSONObject().apply {
                put("id", p.id)
                put("contactNameOrKeyword", p.contactNameOrKeyword)
                put("relation", p.relation.id)
                put("customToneNote", p.customToneNote)
                put("sampleUserPhrases", p.sampleUserPhrases)
                put("autoReplyAllowed", p.autoReplyAllowed)
            })
        }
        return arr.toString()
    }

    private fun parseAutoReplyMediaPool(raw: String?): List<AutoReplyMediaItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.getJSONObject(i)
                val path = obj.optString("localPath", "")
                if (path.isBlank() || !java.io.File(path).exists()) {
                    null
                } else {
                    val type = if (obj.optString("type") == AutoReplyMediaType.VIDEO.id) {
                        AutoReplyMediaType.VIDEO
                    } else {
                        AutoReplyMediaType.PHOTO
                    }
                    AutoReplyMediaItem(
                        id = obj.optString("id", UUID.randomUUID().toString()),
                        type = type,
                        fileName = obj.optString("fileName", "media"),
                        localPath = path,
                        addedAtMillis = obj.optLong("addedAtMillis", System.currentTimeMillis())
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeAutoReplyMediaPool(items: List<AutoReplyMediaItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(JSONObject().apply {
                put("id", item.id)
                put("type", item.type.id)
                put("fileName", item.fileName)
                put("localPath", item.localPath)
                put("addedAtMillis", item.addedAtMillis)
            })
        }
        return arr.toString()
    }

    val omnichannelMessagesFlow: Flow<List<OmnichannelMessage>> = context.assistantDataStore.data.map { prefs ->
        parseOmnichannelMessages(prefs[Keys.OMNICHANNEL_MESSAGES_JSON])
    }

    suspend fun getCurrentOmnichannelMessages(): List<OmnichannelMessage> = omnichannelMessagesFlow.first()

    suspend fun addOmnichannelMessage(msg: OmnichannelMessage) {
        context.assistantDataStore.edit { prefs ->
            val current = parseOmnichannelMessages(prefs[Keys.OMNICHANNEL_MESSAGES_JSON]).toMutableList()
            current.add(0, msg)
            prefs[Keys.OMNICHANNEL_MESSAGES_JSON] = serializeOmnichannelMessages(current.take(50))
        }
    }

    private fun parseOmnichannelMessages(raw: String?): List<OmnichannelMessage> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                val platformId = obj.optString("platform", "whatsapp")
                val platform = OmnichannelPlatform.entries.firstOrNull { it.id == platformId } ?: OmnichannelPlatform.WHATSAPP
                OmnichannelMessage(
                    id = obj.optString("id", UUID.randomUUID().toString()),
                    platform = platform,
                    senderName = obj.optString("senderName", "অজানা"),
                    messageText = obj.optString("messageText", ""),
                    timestampMillis = obj.optLong("timestampMillis", System.currentTimeMillis()),
                    isIncoming = obj.optBoolean("isIncoming", true),
                    status = obj.optString("status", "সক্রিয়")
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeOmnichannelMessages(items: List<OmnichannelMessage>): String {
        val arr = JSONArray()
        items.forEach { m ->
            arr.put(JSONObject().apply {
                put("id", m.id)
                put("platform", m.platform.id)
                put("senderName", m.senderName)
                put("messageText", m.messageText)
                put("timestampMillis", m.timestampMillis)
                put("isIncoming", m.isIncoming)
                put("status", m.status)
            })
        }
        return arr.toString()
    }

    val savedAiKeysFlow: Flow<List<SavedAiApiKey>> = context.assistantDataStore.data.map { prefs ->
        parseSavedAiKeys(prefs[Keys.SAVED_AI_KEYS_JSON])
    }

    suspend fun getCurrentSavedAiKeys(): List<SavedAiApiKey> = savedAiKeysFlow.first()

    suspend fun getActiveCustomAiKey(): SavedAiApiKey? {
        val activeId = getCurrentSettings().activeCustomAiKeyId
        if (activeId.isBlank()) return null
        return getCurrentSavedAiKeys().firstOrNull {
            it.id == activeId && it.status == ApiKeyStatus.ACTIVE
        }
    }

    suspend fun setActiveCustomAiKeyId(keyId: String) {
        context.assistantDataStore.edit { prefs ->
            prefs[Keys.ACTIVE_CUSTOM_AI_KEY_ID] = keyId
        }
    }

    suspend fun setSelectedBuiltInModelId(modelId: String) {
        context.assistantDataStore.edit { prefs ->
            prefs[Keys.SELECTED_BUILT_IN_MODEL_ID] = modelId
            // Switching to a built-in free model makes it immediately active in chat
            prefs[Keys.ACTIVE_CUSTOM_AI_KEY_ID] = ""
        }
    }

    suspend fun setAlwaysLiveWebSearch(enabled: Boolean) {
        context.assistantDataStore.edit { prefs ->
            prefs[Keys.ALWAYS_LIVE_WEB_SEARCH] = enabled
        }
    }

    suspend fun upsertSavedAiKey(item: SavedAiApiKey) {
        context.assistantDataStore.edit { prefs ->
            val current = parseSavedAiKeys(prefs[Keys.SAVED_AI_KEYS_JSON]).toMutableList()
            val idxByKey = current.indexOfFirst {
                it.id == item.id || (it.apiKey == item.apiKey && it.provider == item.provider)
            }
            if (idxByKey >= 0) {
                val preservedId = current[idxByKey].id
                current[idxByKey] = item.copy(
                    id = preservedId,
                    addedAtMillis = current[idxByKey].addedAtMillis
                )
            } else {
                current.add(0, item)
            }
            prefs[Keys.SAVED_AI_KEYS_JSON] = serializeSavedAiKeys(current)
        }
    }

    suspend fun updateSavedAiKeyModel(keyId: String, selectedModel: String) {
        context.assistantDataStore.edit { prefs ->
            val updated = parseSavedAiKeys(prefs[Keys.SAVED_AI_KEYS_JSON]).map {
                if (it.id == keyId) it.copy(selectedModel = selectedModel.trim()) else it
            }
            prefs[Keys.SAVED_AI_KEYS_JSON] = serializeSavedAiKeys(updated)
        }
    }

    suspend fun deleteSavedAiKey(keyId: String) {
        context.assistantDataStore.edit { prefs ->
            val updated = parseSavedAiKeys(prefs[Keys.SAVED_AI_KEYS_JSON]).filterNot { it.id == keyId }
            prefs[Keys.SAVED_AI_KEYS_JSON] = serializeSavedAiKeys(updated)
            if (prefs[Keys.ACTIVE_CUSTOM_AI_KEY_ID] == keyId) {
                prefs[Keys.ACTIVE_CUSTOM_AI_KEY_ID] = ""
            }
        }
    }

    private fun parseSavedAiKeys(raw: String?): List<SavedAiApiKey> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                val modelsArr = obj.optJSONArray("discoveredModels")
                val models = if (modelsArr != null) {
                    (0 until modelsArr.length()).map { mIdx -> modelsArr.optString(mIdx) }.filter { it.isNotBlank() }
                } else emptyList()
                val provider = AiKeyProvider.fromId(obj.optString("provider", "unknown"))
                SavedAiApiKey(
                    id = obj.optString("id", UUID.randomUUID().toString()),
                    label = obj.optString("label", provider.displayNameBn),
                    provider = provider,
                    apiKey = obj.optString("apiKey", ""),
                    customBaseUrl = obj.optString("customBaseUrl", ""),
                    selectedModel = obj.optString("selectedModel", provider.defaultModel),
                    discoveredModels = models,
                    status = ApiKeyStatus.fromName(obj.optString("status", ApiKeyStatus.REJECTED.name)),
                    statusMessageBn = obj.optString("statusMessageBn", ""),
                    httpCode = obj.optInt("httpCode", 0),
                    latencyMs = obj.optLong("latencyMs", 0L),
                    lastCheckedMillis = obj.optLong("lastCheckedMillis", System.currentTimeMillis()),
                    addedAtMillis = obj.optLong("addedAtMillis", System.currentTimeMillis())
                )
            }.filter { it.apiKey.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    private fun serializeSavedAiKeys(items: List<SavedAiApiKey>): String {
        val arr = JSONArray()
        items.forEach { k ->
            val modelsArr = JSONArray()
            k.discoveredModels.forEach { modelsArr.put(it) }
            arr.put(JSONObject().apply {
                put("id", k.id)
                put("label", k.label)
                put("provider", k.provider.id)
                put("apiKey", k.apiKey)
                put("customBaseUrl", k.customBaseUrl)
                put("selectedModel", k.selectedModel)
                put("discoveredModels", modelsArr)
                put("status", k.status.name)
                put("statusMessageBn", k.statusMessageBn)
                put("httpCode", k.httpCode)
                put("latencyMs", k.latencyMs)
                put("lastCheckedMillis", k.lastCheckedMillis)
                put("addedAtMillis", k.addedAtMillis)
            })
        }
        return arr.toString()
    }

    // ==================== 4 Advanced Systems Storage ====================

    val workflowPipelinesFlow: Flow<List<AgentWorkflowPipeline>> = context.assistantDataStore.data.map { prefs ->
        parseWorkflowPipelines(prefs[Keys.WORKFLOW_PIPELINES_JSON])
    }

    val customAiBotsFlow: Flow<List<CustomAiBot>> = context.assistantDataStore.data.map { prefs ->
        parseCustomAiBots(prefs[Keys.CUSTOM_AI_BOTS_JSON])
    }

    val scamAlertsFlow: Flow<List<ScamAlertEntry>> = context.assistantDataStore.data.map { prefs ->
        parseScamAlerts(prefs[Keys.SCAM_ALERTS_JSON])
    }

    val dailyBriefingsFlow: Flow<List<DailyBriefingItem>> = context.assistantDataStore.data.map { prefs ->
        parseDailyBriefings(prefs[Keys.DAILY_BRIEFINGS_JSON])
    }

    suspend fun getCurrentWorkflowPipelines(): List<AgentWorkflowPipeline> = workflowPipelinesFlow.first()
    suspend fun getCurrentCustomAiBots(): List<CustomAiBot> = customAiBotsFlow.first()
    suspend fun getCurrentScamAlerts(): List<ScamAlertEntry> = scamAlertsFlow.first()
    suspend fun getCurrentDailyBriefings(): List<DailyBriefingItem> = dailyBriefingsFlow.first()

    suspend fun setScamShieldEnabled(enabled: Boolean) {
        context.assistantDataStore.edit { it[Keys.SCAM_SHIELD_ENABLED] = enabled }
    }

    suspend fun updateBriefingSchedule(
        morningEnabled: Boolean,
        morningHour: Int,
        nightEnabled: Boolean,
        nightHour: Int
    ) {
        context.assistantDataStore.edit { prefs ->
            prefs[Keys.MORNING_BRIEFING_ENABLED] = morningEnabled
            prefs[Keys.MORNING_BRIEFING_HOUR] = morningHour.coerceIn(4, 12)
            prefs[Keys.NIGHT_BRIEFING_ENABLED] = nightEnabled
            prefs[Keys.NIGHT_BRIEFING_HOUR] = nightHour.coerceIn(17, 23)
        }
    }

    suspend fun markBriefingDateDelivered(period: BriefingPeriod, dateKey: String) {
        context.assistantDataStore.edit { prefs ->
            when (period) {
                BriefingPeriod.MORNING -> prefs[Keys.LAST_MORNING_BRIEFING_DATE] = dateKey
                BriefingPeriod.NIGHT -> prefs[Keys.LAST_NIGHT_BRIEFING_DATE] = dateKey
                BriefingPeriod.ON_DEMAND -> Unit
            }
        }
    }

    suspend fun upsertWorkflowPipeline(pipeline: AgentWorkflowPipeline) {
        context.assistantDataStore.edit { prefs ->
            val current = parseWorkflowPipelines(prefs[Keys.WORKFLOW_PIPELINES_JSON]).toMutableList()
            val idx = current.indexOfFirst { it.id == pipeline.id }
            if (idx >= 0) {
                current[idx] = pipeline
            } else {
                current.add(0, pipeline)
            }
            prefs[Keys.WORKFLOW_PIPELINES_JSON] = serializeWorkflowPipelines(current.take(30))
        }
    }

    suspend fun toggleWorkflowPipeline(id: String) {
        context.assistantDataStore.edit { prefs ->
            val updated = parseWorkflowPipelines(prefs[Keys.WORKFLOW_PIPELINES_JSON]).map {
                if (it.id == id) it.copy(enabled = !it.enabled) else it
            }
            prefs[Keys.WORKFLOW_PIPELINES_JSON] = serializeWorkflowPipelines(updated)
        }
    }

    suspend fun deleteWorkflowPipeline(id: String) {
        context.assistantDataStore.edit { prefs ->
            val updated = parseWorkflowPipelines(prefs[Keys.WORKFLOW_PIPELINES_JSON]).filterNot { it.id == id }
            prefs[Keys.WORKFLOW_PIPELINES_JSON] = serializeWorkflowPipelines(updated)
        }
    }

    suspend fun recordWorkflowExecution(id: String, summaryBn: String) {
        context.assistantDataStore.edit { prefs ->
            val updated = parseWorkflowPipelines(prefs[Keys.WORKFLOW_PIPELINES_JSON]).map {
                if (it.id == id) {
                    it.copy(
                        runCount = it.runCount + 1,
                        lastRunMillis = System.currentTimeMillis(),
                        lastRunSummaryBn = summaryBn.take(280)
                    )
                } else it
            }
            prefs[Keys.WORKFLOW_PIPELINES_JSON] = serializeWorkflowPipelines(updated)
        }
    }

    suspend fun upsertCustomAiBot(bot: CustomAiBot) {
        context.assistantDataStore.edit { prefs ->
            val current = parseCustomAiBots(prefs[Keys.CUSTOM_AI_BOTS_JSON]).toMutableList()
            val idx = current.indexOfFirst { it.id == bot.id }
            if (idx >= 0) {
                current[idx] = bot
            } else {
                current.add(0, bot)
            }
            prefs[Keys.CUSTOM_AI_BOTS_JSON] = serializeCustomAiBots(current.take(50))
        }
    }

    suspend fun deleteCustomAiBot(id: String) {
        context.assistantDataStore.edit { prefs ->
            val updated = parseCustomAiBots(prefs[Keys.CUSTOM_AI_BOTS_JSON]).filterNot { it.id == id }
            prefs[Keys.CUSTOM_AI_BOTS_JSON] = serializeCustomAiBots(updated)
        }
    }

    suspend fun addScamAlert(entry: ScamAlertEntry) {
        context.assistantDataStore.edit { prefs ->
            val current = parseScamAlerts(prefs[Keys.SCAM_ALERTS_JSON]).toMutableList()
            val dup = current.any {
                it.originalText == entry.originalText &&
                    kotlin.math.abs(it.timestampMillis - entry.timestampMillis) < 20_000L
            }
            if (!dup) {
                current.add(0, entry)
                prefs[Keys.SCAM_ALERTS_JSON] = serializeScamAlerts(current.take(60))
            }
        }
    }

    suspend fun deleteScamAlert(id: String) {
        context.assistantDataStore.edit { prefs ->
            val updated = parseScamAlerts(prefs[Keys.SCAM_ALERTS_JSON]).filterNot { it.id == id }
            prefs[Keys.SCAM_ALERTS_JSON] = serializeScamAlerts(updated)
        }
    }

    suspend fun clearScamAlerts() {
        context.assistantDataStore.edit { it[Keys.SCAM_ALERTS_JSON] = "[]" }
    }

    suspend fun addDailyBriefing(item: DailyBriefingItem) {
        context.assistantDataStore.edit { prefs ->
            val current = parseDailyBriefings(prefs[Keys.DAILY_BRIEFINGS_JSON]).toMutableList()
            current.add(0, item)
            prefs[Keys.DAILY_BRIEFINGS_JSON] = serializeDailyBriefings(current.take(25))
        }
    }

    suspend fun deleteDailyBriefing(id: String) {
        context.assistantDataStore.edit { prefs ->
            val updated = parseDailyBriefings(prefs[Keys.DAILY_BRIEFINGS_JSON]).filterNot { it.id == id }
            prefs[Keys.DAILY_BRIEFINGS_JSON] = serializeDailyBriefings(updated)
        }
    }

    private fun defaultStarterWorkflows(): List<AgentWorkflowPipeline> = listOf(
        AgentWorkflowPipeline(
            id = "wf_default_msg_summary",
            nameBn = "মেসেজ এলে সারসংক্ষেপ ও রিমাইন্ডার",
            triggerType = WorkflowTriggerType.INCOMING_MESSAGE,
            triggerKeywordFilter = "",
            aiStepType = WorkflowAiStepType.EXTRACT_TASKS,
            customAiInstruction = "",
            actionType = WorkflowActionType.CREATE_REMINDER,
            enabled = false
        ),
        AgentWorkflowPipeline(
            id = "wf_default_finance_note",
            nameBn = "টাকা নোটিফিকেশন → নোট সেভ",
            triggerType = WorkflowTriggerType.FINANCE_ALERT,
            triggerKeywordFilter = "",
            aiStepType = WorkflowAiStepType.SUMMARIZE_BN,
            customAiInstruction = "",
            actionType = WorkflowActionType.SAVE_VOICE_NOTE,
            enabled = true
        )
    )

    private fun parseWorkflowPipelines(raw: String?): List<AgentWorkflowPipeline> {
        if (raw == null) return defaultStarterWorkflows()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                AgentWorkflowPipeline(
                    id = obj.optString("id", UUID.randomUUID().toString()),
                    nameBn = obj.optString("nameBn", "কাস্টম ওয়ার্কফ্লো"),
                    triggerType = WorkflowTriggerType.fromId(obj.optString("triggerType", "manual_run")),
                    triggerKeywordFilter = obj.optString("triggerKeywordFilter", ""),
                    aiStepType = WorkflowAiStepType.fromId(obj.optString("aiStepType", "summarize_bn")),
                    customAiInstruction = obj.optString("customAiInstruction", ""),
                    actionType = WorkflowActionType.fromId(obj.optString("actionType", "save_note")),
                    enabled = obj.optBoolean("enabled", true),
                    runCount = obj.optInt("runCount", 0),
                    lastRunMillis = obj.optLong("lastRunMillis", 0L),
                    lastRunSummaryBn = obj.optString("lastRunSummaryBn", "")
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeWorkflowPipelines(items: List<AgentWorkflowPipeline>): String {
        val arr = JSONArray()
        items.forEach { w ->
            arr.put(JSONObject().apply {
                put("id", w.id)
                put("nameBn", w.nameBn)
                put("triggerType", w.triggerType.id)
                put("triggerKeywordFilter", w.triggerKeywordFilter)
                put("aiStepType", w.aiStepType.id)
                put("customAiInstruction", w.customAiInstruction)
                put("actionType", w.actionType.id)
                put("enabled", w.enabled)
                put("runCount", w.runCount)
                put("lastRunMillis", w.lastRunMillis)
                put("lastRunSummaryBn", w.lastRunSummaryBn)
            })
        }
        return arr.toString()
    }

    private fun parseCustomAiBots(raw: String?): List<CustomAiBot> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                CustomAiBot(
                    id = obj.optString("id", UUID.randomUUID().toString()),
                    nameBn = obj.optString("nameBn", "কাস্টম বট"),
                    roleTitleBn = obj.optString("roleTitleBn", "স্পেশালিস্ট"),
                    specialtyTag = obj.optString("specialtyTag", "কাস্টম"),
                    systemPrompt = obj.optString("systemPrompt", ""),
                    accentColorHex = obj.optLong("accentColorHex", 0xFF2DD4BFL),
                    createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis())
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeCustomAiBots(items: List<CustomAiBot>): String {
        val arr = JSONArray()
        items.forEach { b ->
            arr.put(JSONObject().apply {
                put("id", b.id)
                put("nameBn", b.nameBn)
                put("roleTitleBn", b.roleTitleBn)
                put("specialtyTag", b.specialtyTag)
                put("systemPrompt", b.systemPrompt)
                put("accentColorHex", b.accentColorHex)
                put("createdAtMillis", b.createdAtMillis)
            })
        }
        return arr.toString()
    }

    private fun parseScamAlerts(raw: String?): List<ScamAlertEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                val urlsArr = obj.optJSONArray("detectedUrls")
                val urls = if (urlsArr != null) {
                    (0 until urlsArr.length()).mapNotNull { uIdx -> urlsArr.optString(uIdx).takeIf { it.isNotBlank() } }
                } else emptyList()
                ScamAlertEntry(
                    id = obj.optString("id", UUID.randomUUID().toString()),
                    sourceApp = obj.optString("sourceApp", "Notification"),
                    senderLabel = obj.optString("senderLabel", "অজানা"),
                    originalText = obj.optString("originalText", ""),
                    riskLevel = ThreatRiskLevel.fromId(obj.optString("riskLevel", "suspicious")),
                    scamCategoryBn = obj.optString("scamCategoryBn", "সন্দেহজনক বার্তা"),
                    explanationBn = obj.optString("explanationBn", ""),
                    detectedUrls = urls,
                    timestampMillis = obj.optLong("timestampMillis", System.currentTimeMillis())
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeScamAlerts(items: List<ScamAlertEntry>): String {
        val arr = JSONArray()
        items.forEach { s ->
            val urlsArr = JSONArray()
            s.detectedUrls.forEach { urlsArr.put(it) }
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("sourceApp", s.sourceApp)
                put("senderLabel", s.senderLabel)
                put("originalText", s.originalText)
                put("riskLevel", s.riskLevel.id)
                put("scamCategoryBn", s.scamCategoryBn)
                put("explanationBn", s.explanationBn)
                put("detectedUrls", urlsArr)
                put("timestampMillis", s.timestampMillis)
            })
        }
        return arr.toString()
    }

    private fun parseDailyBriefings(raw: String?): List<DailyBriefingItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                DailyBriefingItem(
                    id = obj.optString("id", UUID.randomUUID().toString()),
                    period = BriefingPeriod.fromId(obj.optString("period", "on_demand")),
                    headlineBn = obj.optString("headlineBn", "স্মার্ট ব্রিফিং"),
                    summaryBodyBn = obj.optString("summaryBodyBn", ""),
                    pendingRemindersCount = obj.optInt("pendingRemindersCount", 0),
                    todayExpenseBdt = obj.optDouble("todayExpenseBdt", 0.0),
                    alertsCount = obj.optInt("alertsCount", 0),
                    createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis())
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeDailyBriefings(items: List<DailyBriefingItem>): String {
        val arr = JSONArray()
        items.forEach { d ->
            arr.put(JSONObject().apply {
                put("id", d.id)
                put("period", d.period.id)
                put("headlineBn", d.headlineBn)
                put("summaryBodyBn", d.summaryBodyBn)
                put("pendingRemindersCount", d.pendingRemindersCount)
                put("todayExpenseBdt", d.todayExpenseBdt)
                put("alertsCount", d.alertsCount)
                put("createdAtMillis", d.createdAtMillis)
            })
        }
        return arr.toString()
    }

    // ==================== Auto-Editor & Video Script Director Storage ====================

    val videoStudioProjectsFlow: Flow<List<VideoStudioProject>> = context.assistantDataStore.data.map { prefs ->
        parseVideoStudioProjects(prefs[Keys.VIDEO_STUDIO_PROJECTS_JSON])
    }

    suspend fun getCurrentVideoStudioProjects(): List<VideoStudioProject> = videoStudioProjectsFlow.first()

    suspend fun upsertVideoStudioProject(project: VideoStudioProject) {
        context.assistantDataStore.edit { prefs ->
            val current = parseVideoStudioProjects(prefs[Keys.VIDEO_STUDIO_PROJECTS_JSON]).toMutableList()
            val idx = current.indexOfFirst { it.id == project.id }
            val updatedProject = project.copy(updatedAtMillis = System.currentTimeMillis())
            if (idx >= 0) {
                current[idx] = updatedProject
            } else {
                current.add(0, updatedProject)
            }
            prefs[Keys.VIDEO_STUDIO_PROJECTS_JSON] = serializeVideoStudioProjects(current.take(12))
        }
    }

    suspend fun deleteVideoStudioProject(projectId: String) {
        context.assistantDataStore.edit { prefs ->
            val current = parseVideoStudioProjects(prefs[Keys.VIDEO_STUDIO_PROJECTS_JSON])
                .filterNot { it.id == projectId }
            prefs[Keys.VIDEO_STUDIO_PROJECTS_JSON] = serializeVideoStudioProjects(current)
        }
    }

    suspend fun saveElevenLabsConfig(apiKey: String, voiceId: String, enabled: Boolean = true, modelId: String = "eleven_multilingual_v2") {
        context.assistantDataStore.edit { prefs ->
            prefs[Keys.ELEVENLABS_API_KEY] = apiKey.trim()
            if (voiceId.isNotBlank()) prefs[Keys.ELEVENLABS_VOICE_ID] = voiceId.trim()
            prefs[Keys.ELEVENLABS_ENABLED] = enabled
            prefs[Keys.ELEVENLABS_MODEL_ID] = modelId.ifBlank { "eleven_multilingual_v2" }
        }
    }

    suspend fun setElevenLabsVoiceId(voiceId: String) {
        context.assistantDataStore.edit { prefs ->
            prefs[Keys.ELEVENLABS_VOICE_ID] = voiceId.trim()
        }
    }

    suspend fun setElevenLabsEnabled(enabled: Boolean) {
        context.assistantDataStore.edit { prefs ->
            prefs[Keys.ELEVENLABS_ENABLED] = enabled
        }
    }

    suspend fun setElevenLabsModelId(modelId: String) {
        context.assistantDataStore.edit { prefs ->
            prefs[Keys.ELEVENLABS_MODEL_ID] = modelId.ifBlank { "eleven_multilingual_v2" }
        }
    }

    suspend fun clearElevenLabsConfig() {
        context.assistantDataStore.edit { prefs ->
            prefs.remove(Keys.ELEVENLABS_API_KEY)
            prefs.remove(Keys.ELEVENLABS_VOICE_ID)
            prefs[Keys.ELEVENLABS_ENABLED] = false
        }
    }

    private fun parseVideoStudioProjects(raw: String?): List<VideoStudioProject> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                val deliverablesObj = obj.optJSONObject("deliverables")
                val deliverablesMap = mutableMapOf<String, VideoCrewDeliverable>()
                if (deliverablesObj != null) {
                    val keys = deliverablesObj.keys()
                    while (keys.hasNext()) {
                        val roleId = keys.next()
                        val dObj = deliverablesObj.optJSONObject(roleId) ?: continue
                        deliverablesMap[roleId] = VideoCrewDeliverable(
                            roleId = roleId,
                            status = VideoCrewAgentStatus.fromId(dObj.optString("status", "idle")),
                            outputText = dObj.optString("outputText", ""),
                            errorText = dObj.optString("errorText", ""),
                            revisionCount = dObj.optInt("revisionCount", 0),
                            lastFeedbackNote = dObj.optString("lastFeedbackNote", ""),
                            updatedAtMillis = dObj.optLong("updatedAtMillis", 0L)
                        )
                    }
                }
                VideoStudioProject(
                    id = obj.optString("id", UUID.randomUUID().toString()),
                    title = obj.optString("title", "ভিডিও প্রজেক্ট"),
                    topic = obj.optString("topic", ""),
                    platform = VideoPlatform.fromId(obj.optString("platform", "youtube")),
                    durationSeconds = obj.optInt("durationSeconds", 60),
                    styleMoodBn = obj.optString("styleMoodBn", "সিনেমাটিক ও প্রাণবন্ত"),
                    characterCount = obj.optInt("characterCount", 2).coerceIn(1, 6),
                    deliverables = deliverablesMap,
                    thumbnailPath = obj.optString("thumbnailPath", ""),
                    exportedVideoPath = obj.optString("exportedVideoPath", ""),
                    referenceVideoUrl = obj.optString("referenceVideoUrl", ""),
                    referenceVideoTitle = obj.optString("referenceVideoTitle", ""),
                    referenceThumbPath = obj.optString("referenceThumbPath", ""),
                    referenceBlueprintBn = obj.optString("referenceBlueprintBn", ""),
                    referenceRoleBriefs = buildMap {
                        val refObj = obj.optJSONObject("referenceRoleBriefs")
                        if (refObj != null) {
                            val rKeys = refObj.keys()
                            while (rKeys.hasNext()) {
                                val k = rKeys.next()
                                val v = refObj.optString(k, "")
                                if (v.isNotBlank()) put(k, v)
                            }
                        }
                    },
                    createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis()),
                    updatedAtMillis = obj.optLong("updatedAtMillis", System.currentTimeMillis())
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeVideoStudioProjects(items: List<VideoStudioProject>): String {
        val arr = JSONArray()
        items.forEach { p ->
            val dObj = JSONObject()
            p.deliverables.forEach { (roleId, d) ->
                dObj.put(roleId, JSONObject().apply {
                    put("status", d.status.id)
                    put("outputText", d.outputText.take(4500))
                    put("errorText", d.errorText.take(400))
                    put("revisionCount", d.revisionCount)
                    put("lastFeedbackNote", d.lastFeedbackNote.take(300))
                    put("updatedAtMillis", d.updatedAtMillis)
                })
            }
            arr.put(JSONObject().apply {
                put("id", p.id)
                put("title", p.title)
                put("topic", p.topic)
                put("platform", p.platform.id)
                put("durationSeconds", p.durationSeconds)
                put("styleMoodBn", p.styleMoodBn)
                put("characterCount", p.characterCount)
                put("deliverables", dObj)
                put("thumbnailPath", p.thumbnailPath)
                put("exportedVideoPath", p.exportedVideoPath)
                put("referenceVideoUrl", p.referenceVideoUrl)
                put("referenceVideoTitle", p.referenceVideoTitle)
                put("referenceThumbPath", p.referenceThumbPath)
                put("referenceBlueprintBn", p.referenceBlueprintBn.take(2500))
                put("referenceRoleBriefs", JSONObject().apply {
                    p.referenceRoleBriefs.forEach { (k, v) -> put(k, v.take(300)) }
                })
                put("createdAtMillis", p.createdAtMillis)
                put("updatedAtMillis", p.updatedAtMillis)
            })
        }
        return arr.toString()
    }

    // ==================== Live Screen Monitor & 2D Explainer Storage ====================

    val liveMonitor2DProjectsFlow: Flow<List<Monitor2DExplainerProject>> = context.assistantDataStore.data.map { prefs ->
        parseLiveMonitor2DProjects(prefs[Keys.LIVE_MONITOR_2D_PROJECTS_JSON])
    }

    suspend fun getCurrentLiveMonitor2DProjects(): List<Monitor2DExplainerProject> =
        liveMonitor2DProjectsFlow.first()

    suspend fun upsertLiveMonitor2DProject(project: Monitor2DExplainerProject) {
        context.assistantDataStore.edit { prefs ->
            val current = parseLiveMonitor2DProjects(prefs[Keys.LIVE_MONITOR_2D_PROJECTS_JSON]).toMutableList()
            val idx = current.indexOfFirst { it.id == project.id }
            val updated = project.copy(updatedAtMillis = System.currentTimeMillis())
            if (idx >= 0) {
                current[idx] = updated
            } else {
                current.add(0, updated)
            }
            prefs[Keys.LIVE_MONITOR_2D_PROJECTS_JSON] = serializeLiveMonitor2DProjects(current.take(10))
        }
    }

    suspend fun deleteLiveMonitor2DProject(projectId: String) {
        context.assistantDataStore.edit { prefs ->
            val filtered = parseLiveMonitor2DProjects(prefs[Keys.LIVE_MONITOR_2D_PROJECTS_JSON])
                .filterNot { it.id == projectId }
            prefs[Keys.LIVE_MONITOR_2D_PROJECTS_JSON] = serializeLiveMonitor2DProjects(filtered)
        }
    }

    private fun parseLiveMonitor2DProjects(raw: String?): List<Monitor2DExplainerProject> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val obj = arr.getJSONObject(i)
                val sourcesArr = obj.optJSONArray("webSources")
                val sources = if (sourcesArr != null) {
                    (0 until sourcesArr.length()).mapNotNull { idx ->
                        sourcesArr.optString(idx).takeIf { it.isNotBlank() }
                    }
                } else emptyList()

                val scenesArr = obj.optJSONArray("scenes")
                val scenes = if (scenesArr != null) {
                    (0 until scenesArr.length()).mapNotNull { sIdx ->
                        val sObj = scenesArr.optJSONObject(sIdx) ?: return@mapNotNull null
                        val nodesArr = sObj.optJSONArray("nodeLabels")
                        val nodes = if (nodesArr != null) {
                            (0 until nodesArr.length()).mapNotNull { nIdx ->
                                nodesArr.optString(nIdx).takeIf { it.isNotBlank() }
                            }
                        } else emptyList()
                        Monitor2DScene(
                            stepNumber = sObj.optInt("stepNumber", sIdx + 1),
                            titleBn = sObj.optString("titleBn", "ধাপ ${sIdx + 1}"),
                            narrationBn = sObj.optString("narrationBn", ""),
                            diagramType = Monitor2DDiagramType.fromId(sObj.optString("diagramType", "PROCESS_FLOW")),
                            characterMood = Monitor2DCharacterMood.fromId(sObj.optString("characterMood", "EXPLAIN")),
                            nodeLabels = nodes,
                            visualCueBn = sObj.optString("visualCueBn", ""),
                            accentHex = sObj.optLong("accentHex", 0xFF2DD4BFL),
                            audioPath = sObj.optString("audioPath", ""),
                            audioDurationMs = sObj.optLong("audioDurationMs", 0L),
                            voiceSourceLabel = sObj.optString("voiceSourceLabel", "")
                        )
                    }
                } else emptyList()

                Monitor2DExplainerProject(
                    id = obj.optString("id", UUID.randomUUID().toString()),
                    question = obj.optString("question", ""),
                    sourceUrl = obj.optString("sourceUrl", ""),
                    screenSummarySnippet = obj.optString("screenSummarySnippet", ""),
                    webAnswerSummaryBn = obj.optString("webAnswerSummaryBn", ""),
                    webSources = sources,
                    scenes = scenes,
                    exportedVideoPath = obj.optString("exportedVideoPath", ""),
                    usedVoiceLabelBn = obj.optString("usedVoiceLabelBn", ""),
                    createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis()),
                    updatedAtMillis = obj.optLong("updatedAtMillis", System.currentTimeMillis())
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun serializeLiveMonitor2DProjects(items: List<Monitor2DExplainerProject>): String {
        val arr = JSONArray()
        items.forEach { p ->
            val srcArr = JSONArray()
            p.webSources.forEach { srcArr.put(it) }
            val scenesArr = JSONArray()
            p.scenes.forEach { sc ->
                val nodesArr = JSONArray()
                sc.nodeLabels.forEach { nodesArr.put(it) }
                scenesArr.put(JSONObject().apply {
                    put("stepNumber", sc.stepNumber)
                    put("titleBn", sc.titleBn.take(120))
                    put("narrationBn", sc.narrationBn.take(600))
                    put("diagramType", sc.diagramType.id)
                    put("characterMood", sc.characterMood.id)
                    put("nodeLabels", nodesArr)
                    put("visualCueBn", sc.visualCueBn.take(180))
                    put("accentHex", sc.accentHex)
                    put("audioPath", sc.audioPath)
                    put("audioDurationMs", sc.audioDurationMs)
                    put("voiceSourceLabel", sc.voiceSourceLabel.take(64))
                })
            }
            arr.put(JSONObject().apply {
                put("id", p.id)
                put("question", p.question.take(400))
                put("sourceUrl", p.sourceUrl.take(400))
                put("screenSummarySnippet", p.screenSummarySnippet.take(1200))
                put("webAnswerSummaryBn", p.webAnswerSummaryBn.take(3500))
                put("webSources", srcArr)
                put("scenes", scenesArr)
                put("exportedVideoPath", p.exportedVideoPath)
                put("usedVoiceLabelBn", p.usedVoiceLabelBn.take(120))
                put("createdAtMillis", p.createdAtMillis)
                put("updatedAtMillis", p.updatedAtMillis)
            })
        }
        return arr.toString()
    }
}


