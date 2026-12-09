package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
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
        val AUTO_REPLY_INSTRUCTION = stringPreferencesKey("auto_reply_instruction")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val APP_LOCK_PIN = stringPreferencesKey("app_lock_pin")
        val LOCKED_PACKAGES = stringSetPreferencesKey("locked_packages")
        val FLOATING_ORB_ENABLED = booleanPreferencesKey("floating_orb_enabled")
        val CALLER_ID_ANNOUNCE_ENABLED = booleanPreferencesKey("caller_id_announce_enabled")
        val MEMORIES_JSON = stringPreferencesKey("memories_json")
        val NOTES_JSON = stringPreferencesKey("notes_json")
        val REMINDERS_JSON = stringPreferencesKey("reminders_json")
    }

    val settingsFlow: Flow<AssistantSettings> = context.assistantDataStore.data.map { prefs ->
        AssistantSettings(
            voice = AssistantVoice.fromId(prefs[Keys.VOICE_ID] ?: AssistantVoice.AOEDE.id),
            wakeWordEnabled = prefs[Keys.WAKE_WORD_ENABLED] ?: true,
            wakeWordPhrase = prefs[Keys.WAKE_WORD_PHRASE] ?: "হ্যালো প্রিয়া",
            autoReplyWhatsApp = prefs[Keys.AUTO_REPLY_WHATSAPP] ?: false,
            autoReplyMessenger = prefs[Keys.AUTO_REPLY_MESSENGER] ?: false,
            autoReplyInstruction = prefs[Keys.AUTO_REPLY_INSTRUCTION]
                ?: "ভদ্র, স্বাভাবিক ও সংক্ষিপ্ত বাংলায় উত্তর দাও",
            appLockEnabled = prefs[Keys.APP_LOCK_ENABLED] ?: true,
            appLockPin = prefs[Keys.APP_LOCK_PIN] ?: "1234",
            lockedPackages = prefs[Keys.LOCKED_PACKAGES] ?: emptySet(),
            floatingOrbEnabled = prefs[Keys.FLOATING_ORB_ENABLED] ?: false,
            callerIdAnnounceEnabled = prefs[Keys.CALLER_ID_ANNOUNCE_ENABLED] ?: true
        )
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

    suspend fun getCurrentSettings(): AssistantSettings = settingsFlow.first()

    suspend fun getCurrentMemories(): List<MemoryItem> = memoriesFlow.first()

    suspend fun getCurrentNotes(): List<VoiceNote> = voiceNotesFlow.first()

    suspend fun getCurrentReminders(): List<SmartReminder> = remindersFlow.first()

    suspend fun setVoice(voice: AssistantVoice) {
        context.assistantDataStore.edit { it[Keys.VOICE_ID] = voice.id }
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

    suspend fun setAutoReplyInstruction(instruction: String) {
        context.assistantDataStore.edit { it[Keys.AUTO_REPLY_INSTRUCTION] = instruction.trim() }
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
            if (current.contains(packageName)) {
                current.remove(packageName)
            } else {
                current.add(packageName)
            }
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

    suspend fun setFloatingOrbEnabled(enabled: Boolean) {
        context.assistantDataStore.edit { it[Keys.FLOATING_ORB_ENABLED] = enabled }
    }

    suspend fun setCallerIdAnnounceEnabled(enabled: Boolean) {
        context.assistantDataStore.edit { it[Keys.CALLER_ID_ANNOUNCE_ENABLED] = enabled }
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
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("fact", item.fact)
                    put("createdAtMillis", item.createdAtMillis)
                }
            )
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
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("content", item.content)
                    put("createdAtMillis", item.createdAtMillis)
                }
            )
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
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("triggerAtMillis", item.triggerAtMillis)
                    put("isCompleted", item.isCompleted)
                }
            )
        }
        return arr.toString()
    }
}
