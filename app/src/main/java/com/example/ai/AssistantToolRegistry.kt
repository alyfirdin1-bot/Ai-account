package com.example.ai

import android.content.Context
import android.util.Log
import com.example.data.AppStateBus
import com.example.data.AssistantSettingsRepository
import com.example.data.MessageRole
import com.example.device.DeviceController
import com.example.device.PriyaCallManager
import com.example.device.ReminderScheduler
import com.example.service.PriyaAccessibilityService
import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.Schema
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "AssistantTools"

class AssistantToolRegistry(
    private val context: Context,
    private val settingsRepository: AssistantSettingsRepository,
    private val deviceController: DeviceController = DeviceController(context),
    private val reminderScheduler: ReminderScheduler = ReminderScheduler(context),
    private val callManager: PriyaCallManager = PriyaCallManager(context, settingsRepository)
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
                    description = "One of: 'exit_home' (leave app to home screen), 'close_recents' (close foreground app via Recents), 'go_back' (navigate back), 'open_recents' (show recent apps)."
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
                "field_hint" to Schema.string(description = "Optional hint or label of the target input box (e.g. 'search', 'message')."),
                "submit" to Schema.boolean(description = "True to press Enter/Search after typing.")
            ),
            optionalParameters = listOf("field_hint", "submit")
        ),
        FunctionDeclaration(
            name = "read_screen_content",
            description = "Reads the visible text, buttons, and currently open app name from the device screen so the assistant knows what is on screen.",
            parameters = emptyMap()
        ),
        FunctionDeclaration(
            name = "translate_screen_to_bengali",
            description = "Reads text currently visible on the device screen so it can be translated into natural Bengali for the user.",
            parameters = emptyMap()
        ),
        FunctionDeclaration(
            name = "send_message",
            description = "Sends a message or reply to a contact on WhatsApp or Messenger.",
            parameters = mapOf(
                "recipient" to Schema.string(description = "Recipient name (e.g. Karim, রহিম)."),
                "message" to Schema.string(description = "The message body to send."),
                "app" to Schema.string(description = "Target messaging app, e.g. whatsapp or messenger.")
            ),
            optionalParameters = listOf("app")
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
            parameters = emptyMap()
        ),
        FunctionDeclaration(
            name = "reject_or_end_call",
            description = "Rejects a ringing call or ends an ongoing phone call hands-free by voice.",
            parameters = emptyMap()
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
            description = "Controls Wi-Fi or Bluetooth settings (on/off or opens the quick toggle panel).",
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
            description = "Runs a multi-step routine macro mode: 'office' (অফিস মোড), 'night' (নাইট মোড), 'driving' (ড্রাইভিং মোড), or 'meeting' (মিটিং মোড).",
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
            parameters = emptyMap()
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
                "title" to Schema.string(description = "Short title of the note (e.g. 'বাজারের তালিকা')."),
                "content" to Schema.string(description = "Full content of the note.")
            )
        ),
        FunctionDeclaration(
            name = "list_voice_notes",
            description = "Reads back the user's saved voice notes.",
            parameters = emptyMap()
        ),
        FunctionDeclaration(
            name = "create_reminder",
            description = "Creates a timed reminder notification after a specified number of minutes.",
            parameters = mapOf(
                "title" to Schema.string(description = "What to remind the user about."),
                "minutes_from_now" to Schema.integer(description = "Delay in minutes from now (e.g., 10, 30, 60).")
            )
        ),
        FunctionDeclaration(
            name = "list_reminders",
            description = "Lists upcoming and saved reminders.",
            parameters = emptyMap()
        ),
        FunctionDeclaration(
            name = "accessibility_action",
            description = "Performs screen automation via AccessibilityService: scroll, swipe, click any button/text on screen, go back/home, open notifications/quick settings, take screenshot, or lock screen.",
            parameters = mapOf(
                "action" to Schema.string(
                    description = "One of: scroll_down, scroll_up, swipe_left, swipe_right, click_text, go_back, go_home, notifications, quick_settings, recents, screenshot, lock_screen"
                ),
                "target_text" to Schema.string(description = "Visible text or button label to click when action is click_text.")
            ),
            optionalParameters = listOf("target_text")
        ),
        FunctionDeclaration(
            name = "lock_app",
            description = "Locks or unlocks an Android app with Smart App Lock (e.g. 'হোয়াটসঅ্যাপ লক করে দাও').",
            parameters = mapOf(
                "app_name" to Schema.string(description = "App name to lock or unlock."),
                "should_lock" to Schema.boolean(description = "True to lock the app, false to unlock it.")
            )
        ),
        FunctionDeclaration(
            name = "read_recent_messages",
            description = "Reads the latest incoming WhatsApp and Messenger notifications captured on the phone.",
            parameters = emptyMap()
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
                        resultPayload(
                            false,
                            "অ্যাপ বন্ধ বা বের হতে Accessibility সার্ভিস চালু থাকা প্রয়োজন।"
                        )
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
                        resultPayload(
                            ok,
                            if (ok) "'$text' লেখা হয়েছে।" else "স্ক্রিনে লেখার মতো কোনো ইনপুট বক্স পাওয়া যায়নি।"
                        )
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
                        resultPayload(
                            true,
                            "স্ক্রিনের টেক্সট নিচে দেওয়া হলো; এগুলো ইউজারকে সহজ ও সুন্দর বাংলায় অনুবাদ করে শোনাও:\n$rawScreen"
                        )
                    }
                }

                "send_message" -> {
                    val recipient = call.argString("recipient")
                    val message = call.argString("message")
                    val app = call.argString("app").ifBlank { null }
                    val res = deviceController.sendMessageToRecipient(recipient, message, app)
                    logToolBadge("মেসেজ -> $recipient")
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
                    logToolBadge(if (type.contains("timer", ignoreCase = true)) "টাইমার সেট" else "অ্যালার্ম সেট")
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
                    if (fact.isEmpty()) {
                        resultPayload(false, "মনে রাখার জন্য কোনো তথ্য পাওয়া যায়নি।")
                    } else {
                        settingsRepository.addMemory(fact)
                        logToolBadge("মেমোরি সেভ")
                        resultPayload(true, "মনে রেখেছি: $fact")
                    }
                }

                "recall_memories" -> {
                    val memories = settingsRepository.getCurrentMemories()
                    if (memories.isEmpty()) {
                        resultPayload(true, "এখনো কোনো স্মার্ট মেমোরি সেভ করা নেই।")
                    } else {
                        val listText = memories.joinToString("\n") { "• ${it.fact}" }
                        logToolBadge("মেমোরি দেখা (${memories.size})")
                        resultPayload(true, "আপনার সংরক্ষিত তথ্য:\n$listText")
                    }
                }

                "delete_memory" -> {
                    val query = call.argString("query").trim().lowercase()
                    val memories = settingsRepository.getCurrentMemories()
                    val match = memories.firstOrNull { it.fact.lowercase().contains(query) }
                    if (match == null) {
                        resultPayload(false, "'$query' এর সাথে মিলে এমন কোনো মেমোরি পাওয়া যায়নি।")
                    } else {
                        settingsRepository.deleteMemory(match.id)
                        logToolBadge("মেমোরি মুছে ফেলা")
                        resultPayload(true, "ভুলে গিয়েছি: ${match.fact}")
                    }
                }

                "save_voice_note" -> {
                    val title = call.argString("title").ifBlank { "ভয়েস নোট" }
                    val content = call.argString("content").trim()
                    if (content.isEmpty()) {
                        resultPayload(false, "নোটের বিষয়বস্তু খালি।")
                    } else {
                        settingsRepository.addVoiceNote(title, content)
                        logToolBadge("নোট সেভ: $title")
                        resultPayload(true, "'$title' নোটটি সেভ করা হয়েছে।")
                    }
                }

                "list_voice_notes" -> {
                    val notes = settingsRepository.getCurrentNotes().take(8)
                    if (notes.isEmpty()) {
                        resultPayload(true, "কোনো ভয়েস নোট সেভ করা নেই।")
                    } else {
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
                    if (reminders.isEmpty()) {
                        resultPayload(true, "কোনো আসন্ন রিমাইন্ডার নেই।")
                    } else {
                        val fmt = SimpleDateFormat("hh:mm a", Locale.getDefault())
                        val text = reminders.joinToString("\n") {
                            "• ${it.title} (${fmt.format(Date(it.triggerAtMillis))})"
                        }
                        logToolBadge("রিমাইন্ডার (${reminders.size})")
                        resultPayload(true, text)
                    }
                }

                "accessibility_action" -> {
                    val action = call.argString("action").lowercase()
                    val targetText = call.argString("target_text")
                    val service = PriyaAccessibilityService.instance
                    if (service == null) {
                        resultPayload(
                            false,
                            "অ্যাক্সেসিবিলিটি সার্ভিস চালু নেই। অনুগ্রহ করে সেটিংস থেকে Priya AI Accessibility অন করুন।"
                        )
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
                            "screenshot" -> {
                                val taken = service.takeScreenshotGlobal()
                                taken to if (taken) "স্ক্রিনশট নেওয়া হয়েছে।" else "এই ডিভাইসে স্ক্রিনশট নেওয়া যায়নি।"
                            }
                            "lock_screen" -> {
                                val locked = service.lockScreenGlobal()
                                locked to if (locked) "ফোন লক করা হয়েছে।" else "স্ক্রিন লক করা যায়নি।"
                            }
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
                    if (target == null) {
                        resultPayload(false, "'$appName' অ্যাপটি খুঁজে পাওয়া যায়নি।")
                    } else {
                        settingsRepository.setPackageLocked(target.packageName, shouldLock)
                        val msg = if (shouldLock) {
                            "${target.appName} স্মার্ট অ্যাপ লক দ্বারা সুরক্ষিত করা হয়েছে।"
                        } else {
                            "${target.appName} থেকে অ্যাপ লক সরানো হয়েছে।"
                        }
                        logToolBadge(if (shouldLock) "লক: ${target.appName}" else "আনলক: ${target.appName}")
                        resultPayload(true, msg)
                    }
                }

                "read_recent_messages" -> {
                    val recent = AppStateBus.capturedMessages.value.take(5)
                    if (recent.isEmpty()) {
                        resultPayload(true, "সাম্প্রতিক কোনো নতুন WhatsApp বা Messenger মেসেজ নেই।")
                    } else {
                        val summary = recent.joinToString("\n") {
                            "${it.appLabel} - ${it.sender}: ${it.text}"
                        }
                        logToolBadge("মেসেজ পড়া হয়েছে (${recent.size})")
                        resultPayload(true, summary)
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
}
