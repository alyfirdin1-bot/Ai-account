package com.example.ai

import android.content.Context
import android.util.Log
import com.example.automation.SmartAutomationManager
import com.example.data.AppStateBus
import com.example.data.AssistantSettingsRepository
import com.example.data.FinanceTransaction
import com.example.data.FinanceType
import com.example.data.ImageGenUiState
import com.example.data.InterpreterLanguage
import com.example.data.MessageRole
import com.example.device.DeviceController
import com.example.device.PriyaCallManager
import com.example.device.ReminderScheduler
import com.example.security.AntiTheftManager
import com.example.security.FocusGuardManager
import com.example.security.SosGuardianManager
import com.example.service.PriyaAccessibilityService
import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.Schema
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private const val TAG = "AssistantTools"

class AssistantToolRegistry(
    private val context: Context,
    private val settingsRepository: AssistantSettingsRepository,
    private val deviceController: DeviceController = DeviceController(context),
    private val reminderScheduler: ReminderScheduler = ReminderScheduler(context),
    private val callManager: PriyaCallManager = PriyaCallManager(context, settingsRepository),
    private val antiTheftManager: AntiTheftManager = AntiTheftManager(context),
    private val sosGuardianManager: SosGuardianManager = SosGuardianManager(
        context, settingsRepository, deviceController, antiTheftManager
    ),
    private val focusGuardManager: FocusGuardManager = FocusGuardManager(
        context, settingsRepository, deviceController
    ),
    private val smartAutomationManager: SmartAutomationManager = SmartAutomationManager(
        context, settingsRepository, deviceController, sosGuardianManager
    ),
    private val advancedAiService: PriyaAdvancedAiService = PriyaAdvancedAiService(context),
    private val imageGenerator: PriyaImageGenerator = PriyaImageGenerator(context)
) {

    val declarations: List<FunctionDeclaration> = listOf(
        FunctionDeclaration(
            name = "open_app",
            description = "Opens or enters any installed Android application by its Bengali or English name (e.g., YouTube, WhatsApp, Camera, Messenger, Settings).",
            parameters = mapOf(
                "app_name" to Schema.string(description = "Name of the app to open, in Bengali or English.")
            )
        ),
        FunctionDeclaration(
            name = "close_or_exit_app",
            description = "Exits the currently open app, goes back, opens recent apps switcher, or closes the foreground app from Recents.",
            parameters = mapOf(
                "mode" to Schema.string(
                    description = "One of: 'exit_home', 'close_recents', 'go_back', 'open_recents'."
                )
            )
        ),
        FunctionDeclaration(
            name = "search_anywhere",
            description = "Searches for any query inside YouTube, Google/Chrome, Play Store, Google Maps, Music, any named app, or inside the currently open app's search box.",
            parameters = mapOf(
                "query" to Schema.string(description = "What to search for."),
                "target_app" to Schema.string(
                    description = "Where to search: 'youtube', 'google', 'play_store', 'maps', 'music', 'current_screen', or an app name."
                )
            ),
            optionalParameters = listOf("target_app")
        ),
        FunctionDeclaration(
            name = "type_text_on_screen",
            description = "Types text into an input/search box on the currently visible screen and optionally submits/searches.",
            parameters = mapOf(
                "text" to Schema.string(description = "The text to type."),
                "field_hint" to Schema.string(description = "Optional hint or label of the target input box."),
                "submit" to Schema.boolean(description = "True to press Enter/Search after typing.")
            ),
            optionalParameters = listOf("field_hint", "submit")
        ),
        FunctionDeclaration(
            name = "inspect_interactive_ui",
            description = "Autonomous UI Agent inspector: waits briefly and lists all visible clickable buttons, input boxes, and their screen percentage coordinates @(x%,y%) so you can decide what to tap or type next.",
            parameters = mapOf(
                "wait_ms" to Schema.integer(description = "Optional delay in ms before reading screen (default 500ms after opening an app).")
            ),
            optionalParameters = listOf("wait_ms")
        ),
        FunctionDeclaration(
            name = "tap_screen_coordinates",
            description = "Autonomous UI Agent tapper: taps any exact screen location by percentage coordinates (x_percent 1-99, y_percent 1-99) obtained from inspect_interactive_ui.",
            parameters = mapOf(
                "x_percent" to Schema.integer(description = "Horizontal screen percentage 1-99."),
                "y_percent" to Schema.integer(description = "Vertical screen percentage 1-99.")
            )
        ),
        FunctionDeclaration(
            name = "read_screen_content",
            description = "Reads the visible text, buttons, and currently open app name from the device screen.",
            parameters = mapOf("context" to Schema.string(description = "Optional brief context.")),
            optionalParameters = listOf("context")
        ),
        FunctionDeclaration(
            name = "translate_screen_to_bengali",
            description = "Reads text currently visible on the device screen so it can be translated into natural Bengali.",
            parameters = mapOf("context" to Schema.string(description = "Optional brief context.")),
            optionalParameters = listOf("context")
        ),
        FunctionDeclaration(
            name = "send_message",
            description = "Types and automatically sends a message in WhatsApp, Messenger, Telegram, or the currently open chat screen.",
            parameters = mapOf(
                "message" to Schema.string(description = "The message body to type and send."),
                "recipient" to Schema.string(description = "Recipient contact name or phone number, or 'current' if already inside chat."),
                "app" to Schema.string(description = "Target messaging app, e.g. whatsapp, messenger, telegram.")
            ),
            optionalParameters = listOf("recipient", "app")
        ),
        FunctionDeclaration(
            name = "make_call",
            description = "Places a phone call to a contact name or phone number.",
            parameters = mapOf(
                "contact_or_number" to Schema.string(description = "Contact name or phone number to call.")
            )
        ),
        FunctionDeclaration(
            name = "answer_incoming_call",
            description = "Answers a currently ringing incoming phone call hands-free by voice.",
            parameters = mapOf("context" to Schema.string(description = "Optional brief context.")),
            optionalParameters = listOf("context")
        ),
        FunctionDeclaration(
            name = "reject_or_end_call",
            description = "Rejects a ringing call or ends an ongoing phone call hands-free by voice.",
            parameters = mapOf("context" to Schema.string(description = "Optional brief context.")),
            optionalParameters = listOf("context")
        ),
        FunctionDeclaration(
            name = "toggle_flashlight",
            description = "Turns the device camera flashlight torch ON or OFF.",
            parameters = mapOf(
                "turn_on" to Schema.boolean(description = "True to turn flashlight on, false to turn off.")
            )
        ),
        FunctionDeclaration(
            name = "control_connectivity",
            description = "Controls Wi-Fi or Bluetooth settings.",
            parameters = mapOf(
                "target" to Schema.string(description = "Either 'wifi' or 'bluetooth'."),
                "turn_on" to Schema.boolean(description = "True to turn on, false to turn off.")
            )
        ),
        FunctionDeclaration(
            name = "control_media_or_volume",
            description = "Adjusts media volume or controls music/video playback.",
            parameters = mapOf(
                "action" to Schema.string(
                    description = "One of: volume_up, volume_down, mute, unmute, play_pause, next, previous"
                )
            )
        ),
        FunctionDeclaration(
            name = "set_alarm_or_timer",
            description = "Sets an alarm for a specific time or starts a countdown timer.",
            parameters = mapOf(
                "type" to Schema.string(description = "Either 'alarm' or 'timer'."),
                "hour" to Schema.integer(description = "Hour (0-23) for alarm."),
                "minute" to Schema.integer(description = "Minute (0-59) for alarm."),
                "seconds" to Schema.integer(description = "Duration in seconds for timer."),
                "label" to Schema.string(description = "Optional label/title.")
            ),
            optionalParameters = listOf("hour", "minute", "seconds", "label")
        ),
        FunctionDeclaration(
            name = "run_routine_macro",
            description = "Runs a multi-step routine macro mode: 'office', 'night', 'driving', or 'meeting'.",
            parameters = mapOf(
                "macro" to Schema.string(description = "Routine mode key: 'office', 'night', 'driving', or 'meeting'.")
            )
        ),
        FunctionDeclaration(
            name = "save_memory",
            description = "Remembers an important personal fact or preference about the user long-term.",
            parameters = mapOf(
                "fact" to Schema.string(description = "The personal preference or fact to remember.")
            )
        ),
        FunctionDeclaration(
            name = "recall_memories",
            description = "Lists all facts and preferences currently saved in Priya's Smart Memory.",
            parameters = mapOf("context" to Schema.string(description = "Optional brief context.")),
            optionalParameters = listOf("context")
        ),
        FunctionDeclaration(
            name = "delete_memory",
            description = "Deletes a saved memory matching the provided text query.",
            parameters = mapOf(
                "query" to Schema.string(description = "Keyword or phrase of the memory to forget.")
            )
        ),
        FunctionDeclaration(
            name = "save_voice_note",
            description = "Saves a voice note, shopping list, or quick memo dictated by the user.",
            parameters = mapOf(
                "title" to Schema.string(description = "Short title of the note."),
                "content" to Schema.string(description = "Full content of the note.")
            )
        ),
        FunctionDeclaration(
            name = "list_voice_notes",
            description = "Reads back the user's saved voice notes.",
            parameters = mapOf("context" to Schema.string(description = "Optional brief context.")),
            optionalParameters = listOf("context")
        ),
        FunctionDeclaration(
            name = "create_reminder",
            description = "Creates a timed reminder notification after a specified number of minutes.",
            parameters = mapOf(
                "title" to Schema.string(description = "What to remind the user about."),
                "minutes_from_now" to Schema.integer(description = "Delay in minutes from now.")
            )
        ),
        FunctionDeclaration(
            name = "list_reminders",
            description = "Lists upcoming and saved reminders.",
            parameters = mapOf("context" to Schema.string(description = "Optional brief context.")),
            optionalParameters = listOf("context")
        ),
        FunctionDeclaration(
            name = "accessibility_action",
            description = "Performs screen automation: scroll_down, scroll_up, swipe_left, swipe_right, click_text, go_back, go_home, notifications, quick_settings, recents, screenshot, lock_screen.",
            parameters = mapOf(
                "action" to Schema.string(description = "Action name."),
                "target_text" to Schema.string(description = "Visible text or button label to click when action is click_text.")
            ),
            optionalParameters = listOf("target_text")
        ),
        FunctionDeclaration(
            name = "lock_app",
            description = "Locks or unlocks an Android app with Smart App Lock.",
            parameters = mapOf(
                "app_name" to Schema.string(description = "App name to lock or unlock."),
                "should_lock" to Schema.boolean(description = "True to lock, false to unlock.")
            )
        ),
        FunctionDeclaration(
            name = "read_recent_messages",
            description = "Reads the latest incoming WhatsApp and Messenger notifications captured on the phone.",
            parameters = mapOf("context" to Schema.string(description = "Optional brief context.")),
            optionalParameters = listOf("context")
        ),
        FunctionDeclaration(
            name = "get_finance_summary",
            description = "Summarizes user's today and total income/expense (including auto-tracked bKash, Nagad, Rocket, Bank notifications).",
            parameters = mapOf("context" to Schema.string(description = "Optional brief context.")),
            optionalParameters = listOf("context")
        ),
        FunctionDeclaration(
            name = "add_finance_entry",
            description = "Adds a manual income or expense transaction in BDT.",
            parameters = mapOf(
                "type" to Schema.string(description = "Either 'income' or 'expense'."),
                "amount_bdt" to Schema.double(description = "Amount in BDT Taka."),
                "title" to Schema.string(description = "Short title/reason (e.g. 'বাজার', 'বেতন')."),
                "provider" to Schema.string(description = "Optional provider: 'Cash', 'bKash', 'Nagad', 'Bank'.")
            ),
            optionalParameters = listOf("provider")
        ),
        FunctionDeclaration(
            name = "control_anti_theft",
            description = "Arms, disarms, or silences Anti-Theft Pocket Guard, Charger Unplug Alarm, or Motion Pickup Guard.",
            parameters = mapOf(
                "mode" to Schema.string(description = "One of: 'pocket_on', 'pocket_off', 'charger_on', 'charger_off', 'motion_on', 'motion_off', 'stop_all'."),
            )
        ),
        FunctionDeclaration(
            name = "trigger_sos_emergency",
            description = "Triggers Voice SOS Emergency Guardian: sends live GPS location message, turns on torch/siren, and calls emergency contact.",
            parameters = mapOf(
                "reason" to Schema.string(description = "Reason or emergency context.")
            ),
            optionalParameters = listOf("reason")
        ),
        FunctionDeclaration(
            name = "manage_focus_or_wellbeing",
            description = "Starts a Focus Pomodoro session for N minutes, stops focus mode, or returns today's app screen-time summary.",
            parameters = mapOf(
                "action" to Schema.string(description = "One of: 'start_focus', 'stop_focus', 'check_usage'."),
                "minutes" to Schema.integer(description = "Duration in minutes for start_focus (default 25).")
            ),
            optionalParameters = listOf("minutes")
        ),
        FunctionDeclaration(
            name = "translate_interpreter",
            description = "Translates text into a target language ('bn', 'en', 'ar', 'hi', 'ms') and speaks it aloud.",
            parameters = mapOf(
                "text" to Schema.string(description = "Phrase or sentence to translate."),
                "target_lang" to Schema.string(description = "Target language code: 'bn', 'en', 'ar', 'hi', or 'ms'.")
            )
        ),
        FunctionDeclaration(
            name = "generate_ai_image",
            description = "Generates an AI image using Gemini Nano Banana 2.1 from the user's description and saves/shows it in Smart Hub.",
            parameters = mapOf(
                "prompt" to Schema.string(description = "Detailed English/Bengali visual description of the image to generate.")
            )
        )
    )

    fun executeSync(call: FunctionCallPart): FunctionResponsePart {
        return runBlocking { execute(call) }
    }

    suspend fun execute(call: FunctionCallPart): FunctionResponsePart {
        Log.d(TAG, "Executing tool: ${call.name} args=${call.args}")
        val resultJson: JsonObject = try {
            when (call.name) {
                "open_app" -> {
                    val appName = call.argString("app_name")
                    val res = deviceController.openApp(appName)
                    logToolBadge("অ্যাপ খোলা: $appName")
                    resultPayload(res.isSuccess, res.getOrElse { it.message ?: "ব্যর্থ হয়েছে" })
                }

                "close_or_exit_app" -> {
                    val mode = call.argString("mode").lowercase()
                    val service = PriyaAccessibilityService.instance
                    if (service == null) {
                        resultPayload(false, "অ্যাপ বন্ধ বা বের হতে Accessibility সার্ভিস চালু থাকা প্রয়োজন।")
                    } else {
                        val (ok, msg) = when (mode) {
                            "close_recents" -> service.closeCurrentAppFromRecents() to "বর্তমান অ্যাপটি ক্লোজ করা হয়েছে।"
                            "go_back" -> service.performBack() to "পেছনে ফিরে আসা হয়েছে।"
                            "open_recents" -> service.openRecents() to "রিসেন্ট অ্যাপ তালিকা খোলা হয়েছে।"
                            else -> service.performHome() to "অ্যাপ থেকে বের হয়ে হোম স্ক্রিনে আসা হয়েছে।"
                        }
                        logToolBadge("অ্যাপ নিয়ন্ত্রণ: $mode")
                        resultPayload(ok, msg)
                    }
                }

                "search_anywhere" -> {
                    val query = call.argString("query")
                    val targetApp = call.argString("target_app").ifBlank { null }
                    val res = deviceController.searchAnywhere(query, targetApp)
                    logToolBadge("সার্চ: $query")
                    resultPayload(res.isSuccess, res.getOrElse { it.message ?: "সার্চ করা যায়নি" })
                }

                "type_text_on_screen" -> {
                    val text = call.argString("text")
                    val hint = call.argString("field_hint").ifBlank { null }
                    val submit = call.argBoolean("submit", true)
                    val service = PriyaAccessibilityService.instance
                    if (service == null) {
                        resultPayload(false, "স্ক্রিনে লিখতে Accessibility সার্ভিস চালু করুন।")
                    } else {
                        val ok = service.typeTextIntoScreen(text, hint, submit)
                        logToolBadge("স্ক্রিনে লেখা: $text")
                        resultPayload(ok, if (ok) "'$text' লেখা হয়েছে।" else "স্ক্রিনে লেখার মতো ইনপুট বক্স পাওয়া যায়নি।")
                    }
                }

                "inspect_interactive_ui" -> {
                    val waitMs = (call.argInt("wait_ms") ?: 500).coerceIn(0, 3000)
                    if (waitMs > 0) delay(waitMs.toLong())
                    val service = PriyaAccessibilityService.instance
                    if (service == null) {
                        resultPayload(false, "UI এজেন্ট চালাতে Accessibility সার্ভিস চালু করুন।")
                    } else {
                        val uiTree = service.inspectInteractiveUiElements()
                        logToolBadge("UI ইন্সপেক্ট")
                        resultPayload(true, uiTree)
                    }
                }

                "tap_screen_coordinates" -> {
                    val x = call.argInt("x_percent") ?: 50
                    val y = call.argInt("y_percent") ?: 50
                    val service = PriyaAccessibilityService.instance
                    if (service == null) {
                        resultPayload(false, "ট্যাপ করতে Accessibility সার্ভিস চালু করুন।")
                    } else {
                        val ok = service.tapCoordinatesPercent(x, y)
                        logToolBadge("স্ক্রিন ট্যাপ ($x%, $y%)")
                        resultPayload(ok, if (ok) "স্ক্রিনের ($x%, $y%) পজিশনে ট্যাপ করা হয়েছে।" else "ট্যাপ করা যায়নি।")
                    }
                }

                "read_screen_content" -> {
                    val service = PriyaAccessibilityService.instance
                    if (service == null) {
                        resultPayload(false, "স্ক্রিন পড়তে Accessibility সার্ভিস চালু করুন।")
                    } else {
                        val summary = service.readScreenSummary()
                        logToolBadge("স্ক্রিন পড়া হয়েছে")
                        resultPayload(true, summary)
                    }
                }

                "translate_screen_to_bengali" -> {
                    val service = PriyaAccessibilityService.instance
                    if (service == null) {
                        resultPayload(false, "স্ক্রিন অনুবাদ করতে Accessibility সার্ভিস চালু করুন।")
                    } else {
                        val rawScreen = service.readScreenSummary(maxItems = 45)
                        AppStateBus.setLastVisionResult(rawScreen)
                        logToolBadge("স্ক্রিন অনুবাদ")
                        resultPayload(true, "স্ক্রিনের টেক্সট বাংলায় অনুবাদ করে শোনাও:\n$rawScreen")
                    }
                }

                "send_message" -> {
                    val recipient = call.argString("recipient")
                    val message = call.argString("message")
                    val app = call.argString("app").ifBlank { null }
                    val res = deviceController.sendMessageToRecipient(recipient, message, app)
                    logToolBadge("মেসেজ -> ${recipient.ifBlank { "বর্তমান চ্যাট" }}")
                    resultPayload(res.isSuccess, res.getOrElse { it.message ?: "মেসেজ পাঠানো যায়নি" })
                }

                "make_call" -> {
                    val target = call.argString("contact_or_number")
                    val res = deviceController.makePhoneCall(target)
                    logToolBadge("কল: $target")
                    resultPayload(res.isSuccess, res.getOrElse { it.message ?: "কল করা যায়নি" })
                }

                "answer_incoming_call" -> {
                    val res = callManager.answerIncomingCall()
                    logToolBadge("কল রিসিভ")
                    resultPayload(res.isSuccess, res.getOrElse { it.message ?: "কল রিসিভ করা যায়নি" })
                }

                "reject_or_end_call" -> {
                    val res = callManager.rejectOrEndCall()
                    logToolBadge("কল কাটা হয়েছে")
                    resultPayload(res.isSuccess, res.getOrElse { it.message ?: "কল কাটা যায়নি" })
                }

                "toggle_flashlight" -> {
                    val turnOn = call.argBoolean("turn_on", true)
                    val res = deviceController.toggleFlashlight(turnOn)
                    logToolBadge(if (turnOn) "ফ্ল্যাশলাইট অন" else "ফ্ল্যাশলাইট অফ")
                    resultPayload(res.isSuccess, res.getOrElse { it.message ?: "ফ্ল্যাশলাইট ত্রুটি" })
                }

                "control_connectivity" -> {
                    val target = call.argString("target")
                    val turnOn = call.argBoolean("turn_on", true)
                    val res = deviceController.controlConnectivity(target, turnOn)
                    logToolBadge("কানেক্টিভিটি: $target")
                    resultPayload(res.isSuccess, res.getOrElse { it.message ?: "কানেক্টিভিটি নিয়ন্ত্রণ ব্যর্থ" })
                }

                "control_media_or_volume" -> {
                    val action = call.argString("action")
                    val res = deviceController.controlMediaOrVolume(action)
                    logToolBadge("মিডিয়া/ভলিউম: $action")
                    resultPayload(res.isSuccess, res.getOrElse { it.message ?: "নিয়ন্ত্রণ করা যায়নি" })
                }

                "set_alarm_or_timer" -> {
                    val type = call.argString("type")
                    val hour = call.argInt("hour")
                    val minute = call.argInt("minute")
                    val seconds = call.argInt("seconds")
                    val label = call.argString("label").ifBlank { null }
                    val res = deviceController.setAlarmOrTimer(type, hour, minute, seconds, label)
                    logToolBadge(if (type.contains("timer", true)) "টাইমার সেট" else "অ্যালার্ম সেট")
                    resultPayload(res.isSuccess, res.getOrElse { it.message ?: "অ্যালার্ম/টাইমার সেট করা যায়নি" })
                }

                "run_routine_macro" -> {
                    val macro = call.argString("macro")
                    val res = deviceController.runRoutineMacro(macro, settingsRepository)
                    logToolBadge("রুটিন: $macro")
                    resultPayload(res.isSuccess, res.getOrElse { it.message ?: "রুটিন চালানো যায়নি" })
                }

                "save_memory" -> {
                    val fact = call.argString("fact").trim()
                    if (fact.isEmpty()) resultPayload(false, "মনে রাখার তথ্য খালি।")
                    else {
                        settingsRepository.addMemory(fact)
                        logToolBadge("মেমোরি সেভ")
                        resultPayload(true, "মনে রেখেছি: $fact")
                    }
                }

                "recall_memories" -> {
                    val memories = settingsRepository.getCurrentMemories()
                    if (memories.isEmpty()) resultPayload(true, "এখনো কোনো স্মার্ট মেমোরি সেভ করা নেই।")
                    else {
                        val listText = memories.joinToString("\n") { "• ${it.fact}" }
                        logToolBadge("মেমোরি দেখা (${memories.size})")
                        resultPayload(true, "আপনার সংরক্ষিত তথ্য:\n$listText")
                    }
                }

                "delete_memory" -> {
                    val query = call.argString("query").trim().lowercase()
                    val match = settingsRepository.getCurrentMemories().firstOrNull { it.fact.lowercase().contains(query) }
                    if (match == null) resultPayload(false, "'$query' এর সাথে মিলে এমন মেমোরি পাওয়া যায়নি।")
                    else {
                        settingsRepository.deleteMemory(match.id)
                        logToolBadge("মেমোরি মুছে ফেলা")
                        resultPayload(true, "ভুলে গিয়েছি: ${match.fact}")
                    }
                }

                "save_voice_note" -> {
                    val title = call.argString("title").ifBlank { "ভয়েস নোট" }
                    val content = call.argString("content").trim()
                    if (content.isEmpty()) resultPayload(false, "নোটের বিষয়বস্তু খালি।")
                    else {
                        settingsRepository.addVoiceNote(title, content)
                        logToolBadge("নোট সেভ: $title")
                        resultPayload(true, "'$title' নোটটি সেভ করা হয়েছে।")
                    }
                }

                "list_voice_notes" -> {
                    val notes = settingsRepository.getCurrentNotes().take(8)
                    if (notes.isEmpty()) resultPayload(true, "কোনো ভয়েস নোট সেভ করা নেই।")
                    else {
                        val summary = notes.joinToString("\n") { "• ${it.title}: ${it.content}" }
                        logToolBadge("নোটস (${notes.size})")
                        resultPayload(true, summary)
                    }
                }

                "create_reminder" -> {
                    val title = call.argString("title").ifBlank { "গুরুত্বপূর্ণ কাজ" }
                    val mins = (call.argInt("minutes_from_now") ?: 5).coerceAtLeast(1)
                    val triggerAt = System.currentTimeMillis() + mins * 60_000L
                    val reminder = settingsRepository.addReminder(title, triggerAt)
                    reminderScheduler.schedule(reminder)
                    logToolBadge("রিমাইন্ডার ($mins মি.)")
                    resultPayload(true, "$mins মিনিট পর '$title' রিমাইন্ডার সেট করা হয়েছে।")
                }

                "list_reminders" -> {
                    val reminders = settingsRepository.getCurrentReminders().filterNot { it.isCompleted }.take(8)
                    if (reminders.isEmpty()) resultPayload(true, "কোনো আসন্ন রিমাইন্ডার নেই।")
                    else {
                        val fmt = SimpleDateFormat("hh:mm a", Locale.getDefault())
                        val text = reminders.joinToString("\n") { "• ${it.title} (${fmt.format(Date(it.triggerAtMillis))})" }
                        logToolBadge("রিমাইন্ডার (${reminders.size})")
                        resultPayload(true, text)
                    }
                }

                "accessibility_action" -> {
                    val action = call.argString("action").lowercase()
                    val targetText = call.argString("target_text")
                    val service = PriyaAccessibilityService.instance
                    if (service == null) {
                        resultPayload(false, "অ্যাক্সেসিবিলিটি সার্ভিস চালু নেই।")
                    } else {
                        val (ok, msg) = when (action) {
                            "scroll_down" -> service.performScroll(down = true) to "নিচে স্ক্রল করা হয়েছে।"
                            "scroll_up" -> service.performScroll(down = false) to "উপরে স্ক্রল করা হয়েছে।"
                            "swipe_left" -> service.performHorizontalSwipe(swipeLeft = true) to "বামে সোয়াইপ করা হয়েছে।"
                            "swipe_right" -> service.performHorizontalSwipe(swipeLeft = false) to "ডানে সোয়াইপ করা হয়েছে।"
                            "click_text" -> {
                                val clicked = service.clickNodeByText(targetText)
                                clicked to if (clicked) "'$targetText' বাটনে ক্লিক করা হয়েছে।" else "'$targetText' স্ক্রিনে পাওয়া যায়নি।"
                            }
                            "go_back" -> service.performBack() to "পেছনে যাওয়া হয়েছে।"
                            "go_home" -> service.performHome() to "হোম স্ক্রিনে যাওয়া হয়েছে।"
                            "notifications" -> service.openNotificationsPanel() to "নোটিফিকেশন প্যানেল খোলা হয়েছে।"
                            "quick_settings" -> service.openQuickSettings() to "কুইক সেটিংস খোলা হয়েছে।"
                            "recents" -> service.openRecents() to "রিসেন্ট অ্যাপস খোলা হয়েছে।"
                            "screenshot" -> service.takeScreenshotGlobal() to "স্ক্রিনশট নেওয়া হয়েছে।"
                            "lock_screen" -> service.lockScreenGlobal() to "ফোন লক করা হয়েছে।"
                            else -> false to "অজানা অ্যাকশন: $action"
                        }
                        logToolBadge("স্ক্রিন অ্যাকশন: $action")
                        resultPayload(ok, msg)
                    }
                }

                "lock_app" -> {
                    val appName = call.argString("app_name")
                    val shouldLock = call.argBoolean("should_lock", true)
                    val target = deviceController.resolveAppByQuery(appName)
                    if (target == null) resultPayload(false, "'$appName' অ্যাপটি পাওয়া যায়নি।")
                    else {
                        settingsRepository.setPackageLocked(target.packageName, shouldLock)
                        val msg = if (shouldLock) "${target.appName} লক করা হয়েছে।" else "${target.appName} আনলক করা হয়েছে।"
                        logToolBadge(if (shouldLock) "লক: ${target.appName}" else "আনলক: ${target.appName}")
                        resultPayload(true, msg)
                    }
                }

                "read_recent_messages" -> {
                    val recent = AppStateBus.capturedMessages.value.take(5)
                    if (recent.isEmpty()) resultPayload(true, "সাম্প্রতিক কোনো নতুন WhatsApp বা Messenger মেসেজ নেই।")
                    else {
                        val summary = recent.joinToString("\n") { "${it.appLabel} - ${it.sender}: ${it.text}" }
                        logToolBadge("মেসেজ পড়া হয়েছে (${recent.size})")
                        resultPayload(true, summary)
                    }
                }

                "get_finance_summary" -> {
                    val txs = settingsRepository.getCurrentFinance()
                    val income = txs.filter { it.type == FinanceType.INCOME }.sumOf { it.amountBdt }
                    val expense = txs.filter { it.type == FinanceType.EXPENSE }.sumOf { it.amountBdt }
                    val recent = txs.take(5).joinToString("\n") {
                        val sign = if (it.type == FinanceType.INCOME) "+" else "-"
                        "• ${it.provider}: $sign${it.amountBdt.toInt()} টাকা (${it.title})"
                    }
                    logToolBadge("ফিন্যান্স রিপোর্ট")
                    resultPayload(
                        true,
                        "মোট আয়: ${income.toInt()} টাকা, মোট খরচ: ${expense.toInt()} টাকা।\nসাম্প্রতিক:\n${recent.ifBlank { "কোনো লেনদেন নেই" }}"
                    )
                }

                "add_finance_entry" -> {
                    val typeStr = call.argString("type").lowercase()
                    val amount = call.argDouble("amount_bdt") ?: 0.0
                    val title = call.argString("title").ifBlank { "হিসাব" }
                    val provider = call.argString("provider").ifBlank { "Manual" }
                    if (amount <= 0.0) {
                        resultPayload(false, "সঠিক টাকার পরিমাণ পাওয়া যায়নি।")
                    } else {
                        val type = if (typeStr.contains("income") || typeStr.contains("আয়")) FinanceType.INCOME else FinanceType.EXPENSE
                        settingsRepository.addFinanceTransaction(
                            FinanceTransaction(
                                id = UUID.randomUUID().toString(),
                                type = type,
                                amountBdt = amount,
                                provider = provider,
                                title = title,
                                note = "ভয়েস এন্ট্রি"
                            )
                        )
                        logToolBadge("হিসাব সেভ: ${amount.toInt()}৳")
                        resultPayload(true, "${title}-এর জন্য ${amount.toInt()} টাকা (${if (type == FinanceType.INCOME) "আয়" else "খরচ"}) সেভ হয়েছে।")
                    }
                }

                "control_anti_theft" -> {
                    val mode = call.argString("mode").lowercase()
                    val msg = when (mode) {
                        "pocket_on" -> antiTheftManager.setPocketGuard(true)
                        "pocket_off" -> antiTheftManager.setPocketGuard(false)
                        "charger_on" -> antiTheftManager.setChargerGuard(true)
                        "charger_off" -> antiTheftManager.setChargerGuard(false)
                        "motion_on" -> antiTheftManager.setMotionGuard(true)
                        "motion_off" -> antiTheftManager.setMotionGuard(false)
                        else -> {
                            antiTheftManager.stopAlarmAndDisarmAll()
                            "সব অ্যান্টি-থেফট অ্যালার্ম বন্ধ করা হয়েছে।"
                        }
                    }
                    logToolBadge("অ্যান্টি-থেফট: $mode")
                    resultPayload(true, msg)
                }

                "trigger_sos_emergency" -> {
                    val reason = call.argString("reason").ifBlank { "ভয়েস SOS কমান্ড" }
                    sosGuardianManager.triggerEmergencySos(reason)
                    logToolBadge("SOS ইমার্জেন্সি!")
                    resultPayload(true, "জরুরি SOS সক্রিয় করা হয়েছে! আপনার লোকেশনসহ বার্তা ও অ্যালার্ট পাঠানো হচ্ছে।")
                }

                "manage_focus_or_wellbeing" -> {
                    val action = call.argString("action").lowercase()
                    when (action) {
                        "start_focus" -> {
                            val mins = (call.argInt("minutes") ?: 25).coerceIn(5, 240)
                            val curSettings = settingsRepository.getCurrentSettings()
                            val blocked = curSettings.focusBlockedPackages.ifEmpty {
                                deviceController.getInstalledLaunchableApps()
                                    .filter { app ->
                                        val p = app.packageName.lowercase()
                                        p.contains("facebook") || p.contains("youtube") || p.contains("instagram") || p.contains("tiktok")
                                    }.map { it.packageName }.toSet()
                            }
                            settingsRepository.setFocusSession(true, System.currentTimeMillis() + mins * 60_000L, blocked)
                            logToolBadge("ফোকাস মোড ($mins মি.)")
                            resultPayload(true, "$mins মিনিটের ফোকাস মোড চালু হয়েছে। বিনোদন অ্যাপ এখন নিয়ন্ত্রিত থাকবে।")
                        }
                        "stop_focus" -> {
                            settingsRepository.setFocusSession(false, 0L)
                            logToolBadge("ফোকাস মোড বন্ধ")
                            resultPayload(true, "ফোকাস মোড বন্ধ করা হয়েছে।")
                        }
                        else -> {
                            val stats = focusGuardManager.getTopSocialAndLimitedAppStats().take(6)
                            val summary = if (stats.isEmpty()) "আজকের স্ক্রিন টাইম ডাটা পাওয়া যায়নি।"
                            else stats.joinToString("\n") { "• ${it.appName}: ${it.usedMinutesToday} মিনিট" }
                            logToolBadge("স্ক্রিন টাইম")
                            resultPayload(true, "আজকের অ্যাপ ব্যবহারের হিসাব:\n$summary")
                        }
                    }
                }

                "translate_interpreter" -> {
                    val text = call.argString("text")
                    val targetCode = call.argString("target_lang").lowercase()
                    val targetLang = InterpreterLanguage.entries.firstOrNull { it.code == targetCode }
                        ?: InterpreterLanguage.ENGLISH
                    val translated = advancedAiService.translateForInterpreter(text, InterpreterLanguage.BENGALI, targetLang)
                    logToolBadge("দোভাষী -> ${targetLang.labelBn}")
                    resultPayload(true, translated)
                }

                "generate_ai_image" -> {
                    val prompt = call.argString("prompt")
                    val state = imageGenerator.generateImage(prompt)
                    logToolBadge("AI ছবি তৈরি")
                    when (state) {
                        is ImageGenUiState.Success -> resultPayload(true, "ছবি তৈরি সম্পন্ন হয়েছে এবং স্মার্ট হাবে দেখানো হচ্ছে। ক্যাপশন: ${state.captionBn}")
                        is ImageGenUiState.Error -> resultPayload(false, state.message)
                        else -> resultPayload(false, "ছবি তৈরি করা যায়নি।")
                    }
                }

                else -> resultPayload(false, "অজানা ফাংশন: ${call.name}")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Tool execution error for ${call.name}", e)
            resultPayload(false, e.localizedMessage ?: "কমান্ডটি সম্পন্ন করা যায়নি।")
        }

        return FunctionResponsePart(
            name = call.name,
            response = resultJson,
            id = call.id
        )
    }

    private fun logToolBadge(label: String) {
        AppStateBus.appendConversation(MessageRole.TOOL, label)
    }

    private fun resultPayload(success: Boolean, message: String): JsonObject = buildJsonObject {
        put("success", success)
        put("message", message)
    }

    private fun FunctionCallPart.argString(key: String): String =
        args[key]?.jsonPrimitive?.content.orEmpty()

    private fun FunctionCallPart.argBoolean(key: String, defaultValue: Boolean): Boolean =
        args[key]?.jsonPrimitive?.booleanOrNull ?: defaultValue

    private fun FunctionCallPart.argInt(key: String): Int? =
        args[key]?.jsonPrimitive?.intOrNull

    private fun FunctionCallPart.argDouble(key: String): Double? =
        args[key]?.jsonPrimitive?.doubleOrNull
}
