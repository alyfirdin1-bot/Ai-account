package com.example.ai

import android.content.Context
import android.util.Log
import com.example.automation.SmartAutomationManager
import com.example.data.AppStateBus
import com.example.data.AssistantSettingsRepository
import com.example.data.ContactRelationType
import com.example.data.ContactReplyProfile
import com.example.data.FinanceTransaction
import com.example.data.FinanceType
import com.example.data.ImageGenUiState
import com.example.data.InterpreterLanguage
import com.example.data.MessageRole
import com.example.data.PriyaAvatarOutfit
import com.example.data.PriyaBehaviorMode
import com.example.device.DeviceController
import com.example.device.PriyaCallManager
import com.example.device.ReminderScheduler
import com.example.security.AntiTheftManager
import com.example.security.FocusGuardManager
import com.example.security.SosGuardianManager
import com.example.service.PriyaAccessibilityService
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.text.SimpleDateFormat
import java.util.Date
import com.example.data.AiSquadAgent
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
    private val imageGenerator: PriyaImageGenerator = PriyaImageGenerator(context),
    private val aiSquadManager: AiSquadManager = AiSquadManager(context, settingsRepository, UniversalAiKeyManager(settingsRepository))
) {

    val declarations: List<FunctionDeclaration> = listOf(
        FunctionDeclaration(
            name = "open_app",
            description = "Opens an installed app by Bengali or English name.",
            parameters = mapOf("app_name" to Schema.string("App name."))
        ),
        FunctionDeclaration(
            name = "close_or_exit_app",
            description = "Exits app, goes back, or opens/closes Recents.",
            parameters = mapOf("mode" to Schema.string("'exit_home'|'close_recents'|'go_back'|'open_recents'"))
        ),
        FunctionDeclaration(
            name = "live_web_research",
            description = "Performs real-time Google Search Web Grounding plus live web verification (Google/Bing News, Wikipedia, live weather, live currency rates). ALWAYS call this before answering any factual, news, event, weather, currency, price, sports, or current topic question and state only verified facts.",
            parameters = mapOf(
                "query" to Schema.string("Concise search query in Bengali or English."),
                "max_sources" to Schema.integer("Number of sources to fetch (1-6, default 5).")
            ),
            optionalParameters = listOf("max_sources")
        ),
        FunctionDeclaration(
            name = "search_anywhere",
            description = "Searches inside YouTube, Google, Play Store, Maps, Music, or current screen.",
            parameters = mapOf(
                "query" to Schema.string("Search query."),
                "target_app" to Schema.string("'youtube'|'google'|'play_store'|'maps'|'music'|'current_screen'|app name")
            ),
            optionalParameters = listOf("target_app")
        ),
        FunctionDeclaration(
            name = "type_text_on_screen",
            description = "Types text into a visible input box and optionally submits.",
            parameters = mapOf(
                "text" to Schema.string("Text to type."),
                "field_hint" to Schema.string("Optional input hint."),
                "submit" to Schema.boolean("Press Enter/Search after typing.")
            ),
            optionalParameters = listOf("field_hint", "submit")
        ),
        FunctionDeclaration(
            name = "inspect_interactive_ui",
            description = "Lists visible clickable buttons, inputs, and @(x%,y%) coordinates.",
            parameters = mapOf("wait_ms" to Schema.integer("Delay ms before reading (default 250).")),
            optionalParameters = listOf("wait_ms")
        ),
        FunctionDeclaration(
            name = "tap_screen_coordinates",
            description = "Taps screen at percentage coordinates (x_percent 1-99, y_percent 1-99).",
            parameters = mapOf(
                "x_percent" to Schema.integer("X 1-99."),
                "y_percent" to Schema.integer("Y 1-99.")
            )
        ),
        FunctionDeclaration(
            name = "read_screen_content",
            description = "Reads visible screen text and app name.",
            parameters = mapOf("context" to Schema.string("Optional.")),
            optionalParameters = listOf("context")
        ),
        FunctionDeclaration(
            name = "translate_screen_to_bengali",
            description = "Reads current screen text to translate into Bengali.",
            parameters = mapOf("context" to Schema.string("Optional.")),
            optionalParameters = listOf("context")
        ),
        FunctionDeclaration(
            name = "send_message",
            description = "Sends a message in WhatsApp, Messenger, Telegram, or current chat.",
            parameters = mapOf(
                "message" to Schema.string("Message text."),
                "recipient" to Schema.string("Contact name, number, or 'current'."),
                "app" to Schema.string("whatsapp|messenger|telegram")
            ),
            optionalParameters = listOf("recipient", "app")
        ),
        FunctionDeclaration(
            name = "make_call",
            description = "Calls a contact name or phone number.",
            parameters = mapOf("contact_or_number" to Schema.string("Name or number."))
        ),
        FunctionDeclaration(
            name = "answer_incoming_call",
            description = "Answers a ringing incoming call.",
            parameters = mapOf("context" to Schema.string("Optional.")),
            optionalParameters = listOf("context")
        ),
        FunctionDeclaration(
            name = "reject_or_end_call",
            description = "Rejects or ends a phone call.",
            parameters = mapOf("context" to Schema.string("Optional.")),
            optionalParameters = listOf("context")
        ),
        FunctionDeclaration(
            name = "toggle_flashlight",
            description = "Turns flashlight ON or OFF.",
            parameters = mapOf("turn_on" to Schema.boolean("True=ON, false=OFF."))
        ),
        FunctionDeclaration(
            name = "control_connectivity",
            description = "Toggles Wi-Fi or Bluetooth.",
            parameters = mapOf(
                "target" to Schema.string("'wifi'|'bluetooth'"),
                "turn_on" to Schema.boolean("True=ON, false=OFF.")
            )
        ),
        FunctionDeclaration(
            name = "control_media_or_volume",
            description = "Controls volume or media playback.",
            parameters = mapOf("action" to Schema.string("volume_up|volume_down|mute|unmute|play_pause|next|previous"))
        ),
        FunctionDeclaration(
            name = "set_alarm_or_timer",
            description = "Sets an alarm or countdown timer.",
            parameters = mapOf(
                "type" to Schema.string("'alarm'|'timer'"),
                "hour" to Schema.integer("0-23"),
                "minute" to Schema.integer("0-59"),
                "seconds" to Schema.integer("Timer seconds."),
                "label" to Schema.string("Title.")
            ),
            optionalParameters = listOf("hour", "minute", "seconds", "label")
        ),
        FunctionDeclaration(
            name = "run_routine_macro",
            description = "Runs routine macro: office, night, driving, or meeting.",
            parameters = mapOf("macro" to Schema.string("office|night|driving|meeting"))
        ),
        FunctionDeclaration(
            name = "save_memory",
            description = "Saves a long-term fact about the user.",
            parameters = mapOf("fact" to Schema.string("Fact to save."))
        ),
        FunctionDeclaration(
            name = "recall_memories",
            description = "Lists saved memories.",
            parameters = mapOf("context" to Schema.string("Optional.")),
            optionalParameters = listOf("context")
        ),
        FunctionDeclaration(
            name = "delete_memory",
            description = "Deletes a saved memory matching query.",
            parameters = mapOf("query" to Schema.string("Keyword."))
        ),
        FunctionDeclaration(
            name = "save_voice_note",
            description = "Saves a note or list.",
            parameters = mapOf(
                "title" to Schema.string("Title."),
                "content" to Schema.string("Note body.")
            )
        ),
        FunctionDeclaration(
            name = "list_voice_notes",
            description = "Lists saved notes.",
            parameters = mapOf("context" to Schema.string("Optional.")),
            optionalParameters = listOf("context")
        ),
        FunctionDeclaration(
            name = "create_reminder",
            description = "Sets a reminder after N minutes.",
            parameters = mapOf(
                "title" to Schema.string("Reminder title."),
                "minutes_from_now" to Schema.integer("Delay minutes.")
            )
        ),
        FunctionDeclaration(
            name = "list_reminders",
            description = "Lists upcoming reminders.",
            parameters = mapOf("context" to Schema.string("Optional.")),
            optionalParameters = listOf("context")
        ),
        FunctionDeclaration(
            name = "accessibility_action",
            description = "Runs UI/navigation action on screen.",
            parameters = mapOf(
                "action" to Schema.string("scroll_down|scroll_up|swipe_left|swipe_right|click_text|go_back|go_home|notifications|quick_settings|recents|screenshot|lock_screen"),
                "target_text" to Schema.string("Button label for click_text.")
            ),
            optionalParameters = listOf("target_text")
        ),
        FunctionDeclaration(
            name = "lock_app",
            description = "Locks or unlocks an app.",
            parameters = mapOf(
                "app_name" to Schema.string("App name."),
                "should_lock" to Schema.boolean("True=lock, false=unlock.")
            )
        ),
        FunctionDeclaration(
            name = "read_recent_messages",
            description = "Reads recent WhatsApp and Messenger messages.",
            parameters = mapOf("context" to Schema.string("Optional.")),
            optionalParameters = listOf("context")
        ),
        FunctionDeclaration(
            name = "get_finance_summary",
            description = "Gets income/expense summary (bKash/Nagad/Bank/Manual).",
            parameters = mapOf("context" to Schema.string("Optional.")),
            optionalParameters = listOf("context")
        ),
        FunctionDeclaration(
            name = "add_finance_entry",
            description = "Adds income or expense in BDT.",
            parameters = mapOf(
                "type" to Schema.string("'income'|'expense'"),
                "amount_bdt" to Schema.double("Amount in BDT."),
                "title" to Schema.string("Reason."),
                "provider" to Schema.string("Cash|bKash|Nagad|Bank")
            ),
            optionalParameters = listOf("provider")
        ),
        FunctionDeclaration(
            name = "control_anti_theft",
            description = "Controls Pocket/Charger/Motion anti-theft alarms.",
            parameters = mapOf("mode" to Schema.string("pocket_on|pocket_off|charger_on|charger_off|motion_on|motion_off|stop_all"))
        ),
        FunctionDeclaration(
            name = "trigger_sos_emergency",
            description = "Triggers emergency SOS alerts, GPS SMS, siren, and call.",
            parameters = mapOf("reason" to Schema.string("Context.")),
            optionalParameters = listOf("reason")
        ),
        FunctionDeclaration(
            name = "manage_focus_or_wellbeing",
            description = "Starts/stops Focus Mode or checks today's app screen time.",
            parameters = mapOf(
                "action" to Schema.string("start_focus|stop_focus|check_usage"),
                "minutes" to Schema.integer("Focus minutes (default 25).")
            ),
            optionalParameters = listOf("minutes")
        ),
        FunctionDeclaration(
            name = "translate_interpreter",
            description = "Translates text and speaks aloud.",
            parameters = mapOf(
                "text" to Schema.string("Text to translate."),
                "target_lang" to Schema.string("bn|en|ar|hi|ms")
            )
        ),
        FunctionDeclaration(
            name = "generate_ai_image",
            description = "Generates an AI image from a prompt.",
            parameters = mapOf("prompt" to Schema.string("Image prompt."))
        ),
        FunctionDeclaration(
            name = "assign_task_to_ai_agent",
            description = "Assigns any task to one of the 4 specialized AI squad agents: 'aryan' (Coding & Tech), 'maya' (Creative Writing, Poetry, Letters), 'siyam' (Deep Research, Study & Science), or 'niloy' (Task Planning, Schedules & Business). The agent finishes the work and stores it in the AI Task Box.",
            parameters = mapOf(
                "agent" to Schema.string("Agent id or name: 'aryan'|'maya'|'siyam'|'niloy'"),
                "task_prompt" to Schema.string("The task description to execute.")
            )
        ),
        FunctionDeclaration(
            name = "get_completed_tasks_from_box",
            description = "Retrieves completed work and deliverables stored in the AI Task Box by Aryan, Maya, Siyam, or Niloy.",
            parameters = mapOf(
                "query" to Schema.string("Agent name ('aryan'|'maya'|'siyam'|'niloy') or task topic keyword to retrieve.")
            )
        ),
        FunctionDeclaration(
            name = "switch_live_voice_speaker",
            description = "Switches the active live voice speaker and persona directly to one of the 4 specialized AI squad agents ('aryan' - Coding & Tech, 'maya' - Creative Writing & Poetry, 'siyam' - Deep Research & Study, 'niloy' - Task Planning & Business) or back to 'priya' (Default Master Assistant). Call this whenever the user asks to talk directly to Aryan, Maya, Siyam, Niloy, or Priya.",
            parameters = mapOf(
                "speaker" to Schema.string("'aryan'|'maya'|'siyam'|'niloy'|'priya'"),
                "reason" to Schema.string("Reason or requested task.")
            ),
            optionalParameters = listOf("reason")
        ),
        FunctionDeclaration(
            name = "switch_priya_behavior_mode",
            description = "Switches Priya's sticky relationship/behavior mode and emotional tone (e.g., wife, girlfriend, best_friend, playful, assistant, or custom behavior) and keeps it active persistently until the user explicitly asks to switch again.",
            parameters = mapOf(
                "mode" to Schema.string("'wife'|'girlfriend'|'best_friend'|'playful'|'assistant'|'custom'"),
                "custom_instruction" to Schema.string("Specific behavior, relationship, language, or emotional tone requested by the user.")
            ),
            optionalParameters = listOf("custom_instruction")
        ),
        FunctionDeclaration(
            name = "save_contact_reply_style",
            description = "Saves who a WhatsApp/Messenger contact is (family, partner, friend, work, acquaintance) and exact speaking style/sample phrases the user uses with them for smart human-like auto-replies.",
            parameters = mapOf(
                "contact_name" to Schema.string("Contact name or keyword (e.g., Ma, Karim, Boss)."),
                "relation" to Schema.string("'family'|'partner'|'friend'|'work'|'acquaintance'"),
                "tone_note" to Schema.string("How user speaks to them (e.g., tui kore, Banglish, respectful apni)."),
                "sample_phrases" to Schema.string("Example phrases user normally sends to this person."),
                "auto_reply_allowed" to Schema.boolean("True to auto-send, false for draft-only.")
            ),
            optionalParameters = listOf("tone_note", "sample_phrases", "auto_reply_allowed")
        ),
        FunctionDeclaration(
            name = "switch_priya_outfit",
            description = "Switches Priya's animated outfit in real time and keeps it active persistently ('classic' for original bunny outfit, 'apron' for colored apron outfit, 'cardigan' for colored cozy cardigan outfit, 'sketch_apron' or 'sketch_cardigan' for the user's exact uploaded original pictures, 'custom_1' or 'custom_2' for user custom photos). Always refuse undressing/nudity requests politely and offer outfit switching instead.",
            parameters = mapOf(
                "outfit" to Schema.string("'classic'|'apron'|'cardigan'|'sketch_apron'|'sketch_cardigan'|'custom_1'|'custom_2'"),
                "note" to Schema.string("Optional outfit preference note.")
            ),
            optionalParameters = listOf("note")
        ),
        FunctionDeclaration(
            name = "toggle_floating_character",
            description = "Shows or hides Priya's animated floating character overlay on top of the phone's Home Screen so user can touch and drag her anywhere.",
            parameters = mapOf("show" to Schema.boolean("True to display floating animated Priya on screen, false to hide."))
        ),
        FunctionDeclaration(
            name = "set_priya_wallpaper",
            description = "Sets Priya's currently active outfit photo (or custom photo) directly as the phone's Home Screen wallpaper, Lock Screen wallpaper, or both.",
            parameters = mapOf(
                "target" to Schema.string("'home'|'lock'|'both'")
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

                "live_web_research" -> {
                    val query = call.argString("query")
                    val maxSources = (call.argInt("max_sources") ?: 5).coerceIn(1, 6)
                    val todayLabel = SimpleDateFormat("dd MMM yyyy, EEEE", Locale.US).format(Date())
                    val googleGroundedResult = try {
                        withTimeout(10_000L) {
                            val groundingModel = Firebase.ai.generativeModel(
                                modelName = "gemini-3.5-flash-lite",
                                generationConfig = generationConfig {
                                    thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
                                    maxOutputTokens = 900
                                },
                                tools = listOf(Tool.googleSearch())
                            )
                            val resp = groundingModel.generateContent(
                                "আজকের প্রকৃত তারিখ: $todayLabel। নিচের প্রশ্নের জন্য Google Search দিয়ে সাম্প্রতিক লাইভ তথ্য যাচাই করে ২-৪ বাক্যে স্পষ্ট উত্তর দাও (বানোয়াট কিছু লিখবে না): $query"
                            )
                            val text = resp.text?.trim().orEmpty()
                            val groundedSources = resp.candidates.firstOrNull()?.groundingMetadata?.groundingChunks
                                ?.mapNotNull { chunk ->
                                    chunk.web?.domain?.takeIf { it.isNotBlank() }
                                        ?: chunk.web?.title?.takeIf { it.isNotBlank() }
                                }
                                ?.distinct()
                                ?.take(maxSources)
                                .orEmpty()
                            if (text.isNotBlank()) text to groundedSources else null
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "Google Search Web Grounding tool fallback to LiveWebResearchService: ${e.message}")
                        null
                    }

                    if (googleGroundedResult != null) {
                        val (answer, sources) = googleGroundedResult
                        val sourceSuffix = if (sources.isNotEmpty()) "\nসূত্র: ${sources.joinToString(", ")}" else ""
                        logToolBadge("Google Web Grounding: $query (${sources.size} সূত্র)")
                        resultPayload(true, "$answer$sourceSuffix")
                    } else {
                        val report = LiveWebResearchService.research(query, maxSources)
                        logToolBadge("লাইভ রিসার্চ: $query (${report.sources.size} সূত্র)")
                        resultPayload(report.hasResults, report.toToolMessageBn())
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
                    val waitMs = (call.argInt("wait_ms") ?: 250).coerceIn(0, 2000)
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

                "assign_task_to_ai_agent" -> {
                    val agentQuery = call.argString("agent")
                    val taskPrompt = call.argString("task_prompt")
                    val agent = AiSquadAgent.findByName(agentQuery) ?: AiSquadAgent.ARYAN
                    logToolBadge("${agent.nameBn}-কে কাজ দেওয়া হচ্ছে")
                    val execResult = aiSquadManager.executeTask(agent, taskPrompt)
                    if (execResult.isSuccess) {
                        val task = execResult.getOrThrow()
                        resultPayload(
                            true,
                            "এআই সদস্য ${task.agentNameBn} (${agent.roleTitleBn}) সফলভাবে কাজটি সম্পন্ন করেছে এবং এআই টাস্ক বক্সে সংরক্ষিত রাখা হয়েছে। কাজের আউটপুট:\n${task.outputContent.take(500)}"
                        )
                    } else {
                        resultPayload(
                            false,
                            "${agent.nameBn}-এর কাজটি সম্পন্ন করতে সমস্যা হয়েছে: ${execResult.exceptionOrNull()?.message}"
                        )
                    }
                }

                "get_completed_tasks_from_box" -> {
                    val query = call.argString("query")
                    logToolBadge("টাস্ক বক্স অনুসন্ধান")
                    val matchedTask = aiSquadManager.findTaskByQuery(query)
                    if (matchedTask != null) {
                        resultPayload(
                            true,
                            "টাস্ক বক্স থেকে ${matchedTask.agentNameBn}-এর করা কাজ পাওয়া গেছে:\n\nটাস্ক: ${matchedTask.promptTitle}\n\nফলাফল:\n${matchedTask.outputContent}"
                        )
                    } else {
                        resultPayload(
                            false,
                            "টাস্ক বক্সে '$query' সংক্রান্ত কোনো কাজ পাওয়া যায়নি।"
                        )
                    }
                }

                "switch_live_voice_speaker" -> {
                    val speakerQuery = call.argString("speaker").lowercase()
                    val targetAgent = when {
                        speakerQuery.contains("aryan") || speakerQuery.contains("আরিয়ান") || speakerQuery.contains("code") -> AiSquadAgent.ARYAN
                        speakerQuery.contains("maya") || speakerQuery.contains("মায়া") || speakerQuery.contains("write") -> AiSquadAgent.MAYA
                        speakerQuery.contains("siyam") || speakerQuery.contains("সিয়াম") || speakerQuery.contains("study") -> AiSquadAgent.SIYAM
                        speakerQuery.contains("niloy") || speakerQuery.contains("নিলয়") || speakerQuery.contains("plan") -> AiSquadAgent.NILOY
                        else -> null
                    }
                    AppStateBus.setActiveSquadSpeaker(targetAgent)
                    val label = targetAgent?.let { "লাইভ স্পিকার: ${it.nameBn} (${it.roleTitleBn})" } ?: "লাইভ স্পিকার: প্রিয়া"
                    logToolBadge(label)
                    val greeting = when (targetAgent) {
                        AiSquadAgent.ARYAN -> "হ্যাঁ, আমি আরিয়ান বলছি! আপনার কোড, অ্যাপ তৈরি, বাগ ফিক্স বা যেকোনো টেক সমস্যার দায়িত্ব আমাকে দিন। বলুন কী কাজ করতে হবে?"
                        AiSquadAgent.MAYA -> "নমস্কার/সালাম! আমি মায়া চলে এসেছি। বলুন কী সুন্দর কবিতা, চিঠি, দরখাস্ত বা কনটেন্ট লিখতে হবে?"
                        AiSquadAgent.SIYAM -> "হ্যালো! আমি সিয়াম আপনার সাথে লাইভ আছি। বিজ্ঞান, পড়াশোনা বা রিসার্চের কোন বিষয়ে জানতে চান বলুন।"
                        AiSquadAgent.NILOY -> "হ্যালো! আমি নিলয়। আপনার দৈনন্দিন রুটিন, বাজেট বা বিজনেস প্ল্যান সাজিয়ে দিতে আমি তৈরি। বলুন কী প্ল্যান করব?"
                        null -> "হ্যাঁ, আমি প্রিয়া আছি আপনার সাথে। বলুন কী সাহায্য করতে পারি?"
                    }
                    resultPayload(true, greeting)
                }

                "switch_priya_behavior_mode" -> {
                    val modeRaw = call.argString("mode").lowercase()
                    val customInstruction = call.argString("custom_instruction").trim()
                    val mode = when {
                        modeRaw.contains("friend") || modeRaw.contains("বন্ধু") -> PriyaBehaviorMode.BEST_FRIEND
                        modeRaw.contains("girl") || modeRaw.contains("প্রেমিকা") -> PriyaBehaviorMode.GIRLFRIEND
                        modeRaw.contains("play") || modeRaw.contains("fun") || modeRaw.contains("খুনসুটি") -> PriyaBehaviorMode.PLAYFUL
                        modeRaw.contains("assist") || modeRaw.contains("prof") || modeRaw.contains("সহকারী") -> PriyaBehaviorMode.CARING_ASSISTANT
                        modeRaw.contains("wife") || modeRaw.contains("স্ত্রী") -> PriyaBehaviorMode.WIFE
                        customInstruction.isNotBlank() || modeRaw.contains("custom") -> PriyaBehaviorMode.CUSTOM
                        else -> PriyaBehaviorMode.fromId(modeRaw)
                    }
                    settingsRepository.setBehaviorMode(mode, customInstruction.ifBlank { null })
                    logToolBadge("আচরণ সুইচ: ${mode.labelBn}")
                    val detail = if (customInstruction.isNotBlank()) " ($customInstruction)" else ""
                    resultPayload(
                        true,
                        "প্রিয়ার আচরণ মোড এখন স্থায়ীভাবে '${mode.labelBn}'$detail করা হয়েছে। পরবর্তী সুইচ না করা পর্যন্ত সব কথা, ভাষা ও আবেগ এই মোডেই থাকবে।"
                    )
                }

                "save_contact_reply_style" -> {
                    val contactName = call.argString("contact_name").trim()
                    val relRaw = call.argString("relation").lowercase()
                    val toneNote = call.argString("tone_note").trim()
                    val samplePhrases = call.argString("sample_phrases").trim()
                    val autoAllow = call.argBoolean("auto_reply_allowed", true)
                    if (contactName.isEmpty()) {
                        resultPayload(false, "কন্টাক্টের নাম পাওয়া যায়নি।")
                    } else {
                        val relation = when {
                            relRaw.contains("fam") || relRaw.contains("মা") || relRaw.contains("বাবা") || relRaw.contains("পরিবার") -> ContactRelationType.FAMILY
                            relRaw.contains("part") || relRaw.contains("wife") || relRaw.contains("সঙ্গী") || relRaw.contains("প্রেমিকা") -> ContactRelationType.SPOUSE_PARTNER
                            relRaw.contains("friend") || relRaw.contains("বন্ধু") || relRaw.contains("দোস্ত") -> ContactRelationType.CLOSE_FRIEND
                            relRaw.contains("work") || relRaw.contains("boss") || relRaw.contains("বস") || relRaw.contains("অফিস") -> ContactRelationType.BOSS_WORK
                            else -> ContactRelationType.fromId(relRaw)
                        }
                        settingsRepository.upsertContactProfile(
                            ContactReplyProfile(
                                id = UUID.randomUUID().toString(),
                                contactNameOrKeyword = contactName,
                                relation = relation,
                                customToneNote = toneNote,
                                sampleUserPhrases = samplePhrases,
                                autoReplyAllowed = autoAllow
                            )
                        )
                        logToolBadge("রিপ্লাই প্রোফাইল: $contactName")
                        resultPayload(
                            true,
                            "$contactName-এর সাথে আপনার '${relation.labelBn}' সম্পর্ক এবং কথা বলার ধরন সেভ করা হয়েছে। এখন থেকে মেসেজ এলে ঠিক আপনার মতো করেই রিপ্লাই দেবে।"
                        )
                    }
                }

                "switch_priya_outfit" -> {
                    val raw = call.argString("outfit").lowercase()
                    val current = settingsRepository.getCurrentSettings()
                    val target = when {
                        raw.contains("sketch_cardigan") || raw.contains("আসল ছবি ২") || raw.contains("রঙিন ছবি ২") || (raw.contains("আসল") && raw.contains("কার্ডিগান")) -> PriyaAvatarOutfit.SKETCH_CARDIGAN
                        raw.contains("sketch_apron") || raw.contains("আসল ছবি ১") || raw.contains("রঙিন ছবি ১") || raw.contains("আসল") || raw.contains("স্কেচ") -> PriyaAvatarOutfit.SKETCH_APRON
                        raw.contains("apron") || raw.contains("অ্যাপ্রন") || raw.contains("রান্না") || raw.contains("দ্বিতীয়") || raw.contains("২") -> PriyaAvatarOutfit.KITCHEN_APRON
                        raw.contains("cardigan") || raw.contains("কার্ডিগান") || raw.contains("হুডি") || raw.contains("শার্ট") || raw.contains("তৃতীয়") || raw.contains("৩") -> PriyaAvatarOutfit.COZY_CARDIGAN
                        raw.contains("custom_2") -> PriyaAvatarOutfit.CUSTOM_2
                        raw.contains("custom") -> PriyaAvatarOutfit.CUSTOM_1
                        raw.contains("next") || raw.contains("পরিবর্তন") || raw.contains("অন্য") || raw.contains("আরেক") -> {
                            when (current.avatarOutfit) {
                                PriyaAvatarOutfit.CLASSIC -> PriyaAvatarOutfit.KITCHEN_APRON
                                PriyaAvatarOutfit.KITCHEN_APRON -> PriyaAvatarOutfit.COZY_CARDIGAN
                                PriyaAvatarOutfit.COZY_CARDIGAN -> PriyaAvatarOutfit.SKETCH_APRON
                                PriyaAvatarOutfit.SKETCH_APRON -> PriyaAvatarOutfit.SKETCH_CARDIGAN
                                else -> PriyaAvatarOutfit.CLASSIC
                            }
                        }
                        else -> PriyaAvatarOutfit.CLASSIC
                    }
                    if ((target == PriyaAvatarOutfit.CUSTOM_1 && current.customOutfit1Path.isBlank()) ||
                        (target == PriyaAvatarOutfit.CUSTOM_2 && current.customOutfit2Path.isBlank())
                    ) {
                        resultPayload(
                            false,
                            "এই কাস্টম পোশাকের স্লটে কোনো ছবি যোগ করা নেই। স্মার্ট হাব -> 'পোশাক ও হোম স্টুডিও' থেকে ছবি যোগ করুন।"
                        )
                    } else {
                        settingsRepository.setAvatarOutfit(target)
                        context.sendBroadcast(
                            android.content.Intent("com.example.ACTION_PRIYA_WIDGET_UPDATE")
                                .setPackage(context.packageName)
                        )
                        logToolBadge("পোশাক পরিবর্তন: ${target.labelBn}")
                        resultPayload(
                            true,
                            "প্রিয়ার পোশাক এখন রিয়েল-টাইমে '${target.labelBn}' করা হয়েছে এবং পরবর্তীতে না বদলানো পর্যন্ত এই পোশাকেই থাকবে।"
                        )
                    }
                }

                "toggle_floating_character" -> {
                    val show = call.argBoolean("show", true)
                    if (show && !android.provider.Settings.canDrawOverlays(context)) {
                        resultPayload(
                            false,
                            "ফোনের হোম স্ক্রিনের উপরে ফ্লোটিং প্রিয়াকে দেখাতে 'Display over other apps' অনুমতি প্রয়োজন। স্টুডিও থেকে অনুমতি অন করুন।"
                        )
                    } else {
                        settingsRepository.setFloatingCharacterEnabled(show)
                        context.sendBroadcast(
                            android.content.Intent("com.example.ACTION_PRIYA_FLOATING_CHARACTER_SYNC")
                                .putExtra("show", show)
                                .setPackage(context.packageName)
                        )
                        logToolBadge(if (show) "ফ্লোটিং প্রিয়া চালু" else "ফ্লোটিং প্রিয়া বন্ধ")
                        resultPayload(
                            true,
                            if (show) "ফোনের স্ক্রিনের উপরে এনিমেটেড ফ্লোটিং প্রিয়াকে চালু করা হয়েছে—এখন যেকোনো জায়গায় ছুঁয়ে সরাতে পারবেন।" else "ফ্লোটিং প্রিয়াকে লুকানো হয়েছে।"
                        )
                    }
                }

                "set_priya_wallpaper" -> {
                    val rawTarget = call.argString("target").lowercase()
                    val wpTarget = when {
                        rawTarget.contains("lock") || rawTarget.contains("লক") -> com.example.device.PriyaWallpaperTarget.LOCK
                        rawTarget.contains("home") || rawTarget.contains("হোম") -> com.example.device.PriyaWallpaperTarget.HOME
                        else -> com.example.device.PriyaWallpaperTarget.BOTH
                    }
                    val current = settingsRepository.getCurrentSettings()
                    val wpRes = com.example.device.PriyaWallpaperHelper.setPriyaAsWallpaper(context, current, wpTarget)
                    if (wpRes.isSuccess) {
                        logToolBadge("ওয়ালপেপার: ${wpTarget.labelBn}")
                    }
                    resultPayload(
                        wpRes.isSuccess,
                        wpRes.getOrElse { it.localizedMessage ?: "ওয়ালপেপার সেট করা যায়নি।" }
                    )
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
