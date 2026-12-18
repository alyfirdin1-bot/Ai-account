package com.example.ui.screens.hub

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AiSquadTaskItem
import com.example.data.CustomAiBot
import com.example.ui.theme.MidnightCard
import com.example.ui.theme.MidnightOutline
import com.example.ui.theme.MidnightVoid
import com.example.ui.theme.PriyaAmber
import com.example.ui.theme.PriyaEmerald
import com.example.ui.theme.PriyaRose
import com.example.ui.theme.PriyaSky
import com.example.ui.theme.PriyaTeal
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private val botAccentOptions = listOf(
    0xFF2DD4BFL to "টিল",
    0xFF38BDF8L to "আকাশি",
    0xFFFBBF24L to "সোনালি",
    0xFF34D399L to "সবুজ",
    0xFFFB7185L to "গোলাপি"
)

fun LazyListScope.smartHubCustomBotsSection(
    customBots: List<CustomAiBot>,
    squadTasks: List<AiSquadTaskItem>,
    isCustomBotBusy: Boolean,
    onCreateBot: (String, String, String, String, Long) -> Unit,
    onDeleteBot: (String) -> Unit,
    onRunBotTask: (CustomAiBot, String) -> Unit,
    onDeleteTask: (String) -> Unit
) {
    item {
        var nameBn by remember { mutableStateOf("") }
        var roleTitleBn by remember { mutableStateOf("") }
        var specialtyTag by remember { mutableStateOf("") }
        var systemPrompt by remember { mutableStateOf("") }
        var accentHex by remember { mutableLongStateOf(0xFF2DD4BFL) }

        val fieldColors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = PriyaTeal,
            unfocusedBorderColor = MidnightOutline,
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary
        )

        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MidnightCard,
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .border(1.dp, PriyaAmber.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                .testTag("custom_bot_studio_card")
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Psychology, contentDescription = null, tint = PriyaAmber)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("কাস্টম AI বট স্টুডিও (আনলিমিটেড এজেন্ট)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                }
                Text(
                    "শুধু ৪টি ডিফল্ট বট নয়—নিজের মতো নাম, ভূমিকা ও নিয়ম দিয়ে বিজনেস, টিউটর, ইউটিউব বা কোডিং বট তৈরি করুন।",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                // Quick Preset Templates
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = false,
                        onClick = {
                            nameBn = "ইউটিউব স্ক্রিপ্ট প্রো"
                            roleTitleBn = "ভিডিও কনটেন্ট স্ট্র্যাটেজিস্ট"
                            specialtyTag = "YouTube ও রিলস"
                            systemPrompt = "তুমি একজন অভিজ্ঞ ইউটিউব স্ক্রিপ্ট রাইটার। আকর্ষণীয় হুক, সহজ গল্প বলা এবং দর্শক ধরে রাখার কৌশল দিয়ে বাংলায় পূর্ণাঙ্গ স্ক্রিপ্ট লিখে দেবে।"
                        },
                        label = { Text("টেমপ্লেট: ইউটিউব স্ক্রিপ্টার") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = {
                            nameBn = "বিজনেস গ্রোথ বট"
                            roleTitleBn = "মার্কেটিং ও সেলস উপদেষ্টা"
                            specialtyTag = "ই-কমার্স ও ব্যবসা"
                            systemPrompt = "তুমি একজন বাস্তববাদী বাংলাদেশি বিজনেস কনসালট্যান্ট। বাজেট, ফেসবুক মার্কেটিং, কাস্টমার সার্ভিস এবং লাভ বৃদ্ধির কংক্রিট প্ল্যান দেবে।"
                        },
                        label = { Text("টেমপ্লেট: বিজনেস কনসালট্যান্ট") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = {
                            nameBn = "ইংরেজি ও গণিত টিউটর"
                            roleTitleBn = "পার্সোনাল শিক্ষক"
                            specialtyTag = "পড়াশোনা ও পরীক্ষা"
                            systemPrompt = "তুমি একজন ধৈর্যশীল ও বন্ধুত্বপূর্ণ শিক্ষক। জটিল বিষয়কে সহজ বাংলায় উদাহরণ ও ধাপে ধাপে সমাধান দিয়ে বোঝাবে।"
                        },
                        label = { Text("টেমপ্লেট: পার্সোনাল টিউটর") }
                    )
                }

                OutlinedTextField(
                    value = nameBn,
                    onValueChange = { nameBn = it },
                    label = { Text("বটের নাম (যেমন: কোড মাস্টার সাকিব)") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().testTag("custom_bot_name_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = roleTitleBn,
                        onValueChange = { roleTitleBn = it },
                        label = { Text("পদবি / ভূমিকা") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = specialtyTag,
                        onValueChange = { specialtyTag = it },
                        label = { Text("দক্ষতার ট্যাগ") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = systemPrompt,
                    onValueChange = { systemPrompt = it },
                    label = { Text("বটের কাজের নিয়ম ও চরিত্র (System Prompt)") },
                    minLines = 3,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().testTag("custom_bot_prompt_input")
                )

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("রঙ:", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    botAccentOptions.forEach { (hex, label) ->
                        val c = Color(hex)
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(
                                    width = if (accentHex == hex) 3.dp else 1.dp,
                                    color = if (accentHex == hex) TextPrimary else MidnightOutline,
                                    shape = CircleShape
                                )
                                .clickable { accentHex = hex }
                        )
                    }
                }

                Button(
                    onClick = {
                        onCreateBot(nameBn, roleTitleBn, specialtyTag, systemPrompt, accentHex)
                        nameBn = ""
                        roleTitleBn = ""
                        specialtyTag = ""
                        systemPrompt = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PriyaAmber, contentColor = MidnightVoid),
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("create_custom_bot_btn")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("কাস্টম AI বট তৈরি করুন", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    item {
        Text(
            text = "আপনার তৈরি কাস্টম বট (${customBots.size}টি)",
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()
        )
    }

    if (customBots.isEmpty()) {
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MidnightCard,
                modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth().border(1.dp, MidnightOutline, RoundedCornerShape(16.dp))
            ) {
                Text(
                    "এখনো কোনো কাস্টম বট তৈরি করা হয়নি। উপরের টেমপ্লেট বা ফর্ম থেকে নিজের প্রথম বট বানান!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
    } else {
        items(customBots, key = { it.id }) { bot ->
            var taskPrompt by remember(bot.id) { mutableStateOf("") }
            val accent = Color(bot.accentColorHex)
            val botOutputs = squadTasks.filter { it.agentId == "custom_${bot.id}" }.take(2)

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MidnightCard,
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(bot.nameBn, style = MaterialTheme.typography.titleSmall, color = accent)
                            Text("${bot.roleTitleBn} • ${bot.specialtyTag}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                        IconButton(onClick = { onDeleteBot(bot.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "বট মুছুন", tint = PriyaRose)
                        }
                    }

                    Text(bot.systemPrompt, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 2)

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = taskPrompt,
                            onValueChange = { taskPrompt = it },
                            label = { Text("${bot.nameBn}-কে কাজ দিন...") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = accent,
                                unfocusedBorderColor = MidnightOutline,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                val p = taskPrompt
                                taskPrompt = ""
                                onRunBotTask(bot, p)
                            },
                            enabled = !isCustomBotBusy && taskPrompt.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = MidnightVoid),
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("run_custom_bot_${bot.id}")
                        ) {
                            if (isCustomBotBusy) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MidnightVoid)
                            } else {
                                Icon(Icons.Filled.Send, contentDescription = "কাজ পাঠান")
                            }
                        }
                    }

                    botOutputs.forEach { task ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MidnightVoid,
                            modifier = Modifier.fillMaxWidth().border(1.dp, MidnightOutline, RoundedCornerShape(12.dp))
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("প্রশ্ন: ${task.promptTitle}", style = MaterialTheme.typography.labelMedium, color = PriyaSky, modifier = Modifier.weight(1f))
                                    IconButton(onClick = { onDeleteTask(task.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "আউটপুট মুছুন", tint = TextSecondary, modifier = Modifier.size(18.dp))
                                    }
                                }
                                Text(task.outputContent, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
                            }
                        }
                    }
                }
            }
        }
    }
}
