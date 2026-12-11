package com.example.ui.screens.hub

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AiSquadAgent
import com.example.data.AiSquadTaskItem
import com.example.ui.theme.MidnightCard
import com.example.ui.theme.MidnightOutline
import com.example.ui.theme.MidnightSurface
import com.example.ui.theme.MidnightSurfaceVariant
import com.example.ui.theme.MidnightVoid
import com.example.ui.theme.PriyaAmber
import com.example.ui.theme.PriyaEmerald
import com.example.ui.theme.PriyaRose
import com.example.ui.theme.PriyaSky
import com.example.ui.theme.PriyaTeal
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun LazyListScope.smartHubAiSquadSection(
    squadTasks: List<AiSquadTaskItem>,
    squadBusyState: Map<String, Boolean>,
    onAssignTask: (AiSquadAgent, String) -> Unit,
    onDeleteTask: (String) -> Unit,
    onClearTasks: () -> Unit
) {
    item {
        SquadHeroHeader()
    }

    item {
        SquadAgentsGrid(
            squadBusyState = squadBusyState,
            onAssignTask = onAssignTask
        )
    }

    item {
        SquadTaskBoxHeader(
            tasksCount = squadTasks.size,
            onClearTasks = onClearTasks
        )
    }

    if (squadTasks.isEmpty()) {
        item {
            EmptyTaskBoxCard()
        }
    } else {
        items(squadTasks, key = { it.id }) { task ->
            SquadTaskItemCard(
                task = task,
                onDelete = { onDeleteTask(task.id) }
            )
        }
    }
}

@Composable
private fun SquadHeroHeader() {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MidnightCard,
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxWidth()
            .border(1.dp, PriyaTeal.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
            .testTag("squad_hero_card")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(PriyaTeal.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Psychology,
                        contentDescription = "AI Squad",
                        tint = PriyaTeal,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "৪টি স্পেশালাইজড এআই স্কোয়াড",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = "প্রিয়ার সাথে ৪ জন বিশেষায়িত ফ্রি এআই এজেন্ট",
                        style = MaterialTheme.typography.bodySmall,
                        color = PriyaTeal
                    )
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = PriyaEmerald.copy(alpha = 0.15f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, PriyaEmerald.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = "২৪/৭ প্রস্তুত",
                        style = MaterialTheme.typography.labelSmall,
                        color = PriyaEmerald,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "যেকোনো কাজ দিলে আরিয়ান, মায়া, সিয়াম বা নিলয় নিজের বিশেষায়িত দক্ষতায় সম্পূর্ণ করে এআই টাস্ক বক্সে জমা রাখে। প্রিয়াকে ভয়েসে বা চ্যাটে জিজ্ঞেস করলেও প্রিয়া সাথে সাথে কাজ বের করে দেবে।",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                lineHeight = 20.sp
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SquadAgentsGrid(
    squadBusyState: Map<String, Boolean>,
    onAssignTask: (AiSquadAgent, String) -> Unit
) {
    var selectedAgentForTask by remember { mutableStateOf<AiSquadAgent?>(null) }
    var taskInputText by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "এআই স্কোয়াড সদস্যবৃন্দ",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = TextSecondary,
            modifier = Modifier.padding(start = 4.dp)
        )

        AiSquadAgent.entries.chunked(2).forEach { rowAgents ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowAgents.forEach { agent ->
                    val isBusy = squadBusyState[agent.id] == true
                    AgentCard(
                        agent = agent,
                        isBusy = isBusy,
                        isSelected = selectedAgentForTask == agent,
                        onSelect = {
                            selectedAgentForTask = if (selectedAgentForTask == agent) null else agent
                            taskInputText = ""
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Inline Assignment Panel when an agent is selected
        selectedAgentForTask?.let { agent ->
            val isBusy = squadBusyState[agent.id] == true
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MidnightSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, agentColor(agent), RoundedCornerShape(18.dp))
                    .padding(vertical = 4.dp)
                    .animateContentSize()
                    .testTag("squad_assignment_panel")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(agentColor(agent).copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = agentIcon(agent),
                                contentDescription = null,
                                tint = agentColor(agent),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${agent.nameBn}-কে কাজ দিন",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                            Text(
                                text = agent.roleTitleBn,
                                style = MaterialTheme.typography.bodySmall,
                                color = agentColor(agent)
                            )
                        }
                        IconButton(
                            onClick = { selectedAgentForTask = null },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowUp,
                                contentDescription = "বন্ধ করুন",
                                tint = TextSecondary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Quick Sample Prompt Chips
                    Text(
                        text = "দ্রুত কাজের আইডিয়া:",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        getAgentSamplePrompts(agent).forEach { sample ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MidnightCard,
                                border = androidx.compose.foundation.BorderStroke(1.dp, MidnightOutline),
                                modifier = Modifier.clickable { taskInputText = sample }
                            ) {
                                Text(
                                    text = sample,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextPrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = taskInputText,
                        onValueChange = { taskInputText = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("squad_task_input"),
                        placeholder = {
                            Text(
                                text = getAgentPlaceholder(agent),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextMuted
                            )
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = agentColor(agent),
                            unfocusedBorderColor = MidnightOutline,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            cursorColor = agentColor(agent)
                        ),
                        shape = RoundedCornerShape(14.dp),
                        minLines = 3,
                        maxLines = 6
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Button(
                            onClick = {
                                if (taskInputText.isNotBlank() && !isBusy) {
                                    val prompt = taskInputText
                                    taskInputText = ""
                                    onAssignTask(agent, prompt)
                                }
                            },
                            enabled = taskInputText.isNotBlank() && !isBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = agentColor(agent),
                                contentColor = MidnightVoid
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("squad_submit_task_button")
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MidnightVoid
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("তৈরি হচ্ছে...")
                            } else {
                                Icon(Icons.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("টাস্ক শুরু করুন")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AgentCard(
    agent: AiSquadAgent,
    isBusy: Boolean,
    isSelected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val color = agentColor(agent)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) MidnightSurfaceVariant else MidnightCard,
        modifier = modifier
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) color else MidnightOutline,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable { onSelect() }
            .testTag("squad_agent_card_${agent.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(color.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = agentIcon(agent),
                        contentDescription = null,
                        tint = color,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = agent.nameBn,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary
                    )
                    Text(
                        text = agent.roleTitleBn,
                        style = MaterialTheme.typography.labelSmall,
                        color = color,
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = getAgentSummary(agent),
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                lineHeight = 16.sp,
                maxLines = 2
            )

            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isBusy) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = color
                        )
                        Text(
                            text = "কাজ করছে...",
                            style = MaterialTheme.typography.labelSmall,
                            color = color
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = color.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = if (isSelected) "ইনপুট খোলা" else "কাজ দিন +",
                            style = MaterialTheme.typography.labelSmall,
                            color = color,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SquadTaskBoxHeader(
    tasksCount: Int,
    onClearTasks: () -> Unit
) {
    var showConfirmClear by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.FolderOpen,
                contentDescription = null,
                tint = PriyaTeal,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = "এআই টাস্ক বক্স ও ভল্ট ($tasksCount)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = TextPrimary
            )
        }

        if (tasksCount > 0) {
            TextButton(
                onClick = { showConfirmClear = true },
                modifier = Modifier.testTag("squad_clear_all_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = null,
                    tint = TextMuted,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "সব মুছুন",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
        }
    }

    if (showConfirmClear) {
        AlertDialog(
            onDismissRequest = { showConfirmClear = false },
            title = { Text("টাস্ক বক্স খালি করবেন?") },
            text = { Text("সংরক্ষিত সব এআই কাজের ফলাফল মুছে ফেলা হবে। আপনি কি নিশ্চিত?") },
            confirmButton = {
                Button(
                    onClick = {
                        onClearTasks()
                        showConfirmClear = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PriyaRose, contentColor = MidnightVoid)
                ) {
                    Text("হ্যাঁ, সব মুছুন")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showConfirmClear = false }) {
                    Text("বাতিল")
                }
            }
        )
    }
}

@Composable
private fun EmptyTaskBoxCard() {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MidnightCard,
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxWidth()
            .border(1.dp, MidnightOutline, RoundedCornerShape(18.dp))
            .testTag("squad_empty_task_box")
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Filled.Assignment,
                contentDescription = null,
                tint = TextSecondary,
                modifier = Modifier.size(42.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "এআই টাস্ক বক্স এখন খালি",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = TextPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "উপরে আরিয়ান, মায়া, সিয়াম বা নিলয়কে যেকোনো কাজ দিন অথবা মুখে বলুন:\n\"আরিয়ানকে একটি ক্যালকুলেটর কোড লিখতে বলো\" বা \"মায়াকে একটি প্রেমের কবিতা লিখতে বলো\"।",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                lineHeight = 18.sp
            )
        }
    }
}

@Composable
private fun SquadTaskItemCard(
    task: AiSquadTaskItem,
    onDelete: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val agent = AiSquadAgent.findById(task.agentId) ?: AiSquadAgent.ARYAN
    val color = agentColor(agent)
    val dateStr = remember(task.timestampMillis) {
        val sdf = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
        sdf.format(Date(task.timestampMillis))
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MidnightCard),
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxWidth()
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
            .testTag("squad_task_item_${task.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header Row: Agent Badge + Date + Delete
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(color.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = agentIcon(agent),
                            contentDescription = null,
                            tint = color,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "${task.agentNameBn} • ${agent.roleTitleBn}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = color
                        )
                        Text(
                            text = dateStr,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                    }
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "মুছুন",
                        tint = TextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Task Prompt
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MidnightSurfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = color,
                        modifier = Modifier.size(16.dp).padding(top = 2.dp)
                    )
                    Text(
                        text = task.promptTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = TextPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Output Content
            SelectionContainer {
                Text(
                    text = if (expanded || task.outputContent.length <= 320) task.outputContent else task.outputContent.take(320) + "...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
                    lineHeight = 22.sp
                )
            }

            if (task.outputContent.length > 320) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .clickable { expanded = !expanded }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (expanded) "কম দেখান" else "পুরোটা পড়ুন",
                        style = MaterialTheme.typography.labelMedium,
                        color = color,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(
                        imageVector = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                        contentDescription = null,
                        tint = color,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Action Bar: Copy & Share
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val clip = ClipData.newPlainText("AI Output", task.outputContent)
                        clipboard.setPrimaryClip(clip)
                        Toast.makeText(context, "কপি করা হয়েছে!", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MidnightOutline),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("কপি")
                }

                Spacer(modifier = Modifier.width(8.dp))

                Button(
                    onClick = {
                        val sendIntent = Intent().apply {
                            action = Intent.ACTION_SEND
                            putExtra(Intent.EXTRA_TEXT, "${task.promptTitle}\n\n${task.outputContent}\n\n— প্রস্তুতকারক: ${task.agentNameBn} (প্রিয়া এআই স্কোয়াড)")
                            type = "text/plain"
                        }
                        val shareIntent = Intent.createChooser(sendIntent, "শেয়ার করুন")
                        context.startActivity(shareIntent)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = MidnightVoid),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("শেয়ার")
                }
            }
        }
    }
}

private fun agentColor(agent: AiSquadAgent): Color = when (agent) {
    AiSquadAgent.ARYAN -> PriyaSky
    AiSquadAgent.MAYA -> PriyaRose
    AiSquadAgent.SIYAM -> PriyaAmber
    AiSquadAgent.NILOY -> PriyaEmerald
}

private fun agentIcon(agent: AiSquadAgent) = when (agent) {
    AiSquadAgent.ARYAN -> Icons.Filled.Code
    AiSquadAgent.MAYA -> Icons.Filled.Create
    AiSquadAgent.SIYAM -> Icons.Filled.MenuBook
    AiSquadAgent.NILOY -> Icons.Filled.Assignment
}

private fun getAgentSummary(agent: AiSquadAgent): String = when (agent) {
    AiSquadAgent.ARYAN -> "কোটলিন, পাইথন, অ্যান্ড্রয়েড, ওয়েব, বাগ ফিক্সিং ও সিস্টেম ডিজাইন"
    AiSquadAgent.MAYA -> "কবিতা, আনুষ্ঠানিক আবেদন, গল্প, চিঠি ও সোশ্যাল মিডিয়া কনটেন্ট"
    AiSquadAgent.SIYAM -> "গভীর পড়াশোনা, বিজ্ঞান, ইতিহাস, জটিল বিষয়ের সহজ ব্যাখ্যা ও সারসংক্ষেপ"
    AiSquadAgent.NILOY -> "দৈনন্দিন কাজের রুটিন, বিজনেস প্ল্যান, বাজেট হিসাব ও ট্রাভেল প্ল্যানিং"
}

private fun getAgentPlaceholder(agent: AiSquadAgent): String = when (agent) {
    AiSquadAgent.ARYAN -> "যেমন: একটি অ্যান্ড্রয়েড Jetpack Compose বাটন অ্যানিমেশন কোড লিখে দাও..."
    AiSquadAgent.MAYA -> "যেমন: অসুস্থতার কারণে অফিসে ২ দিনের ছুটির একটি ফর্মাল দরখাস্ত লেখো..."
    AiSquadAgent.SIYAM -> "যেমন: ব্ল্যাকহোল এবং সাধারণ আপেক্ষিকতা তত্ত্বের মূল সূত্র বাংলায় ব্যাখ্যা করো..."
    AiSquadAgent.NILOY -> "যেমন: প্রতিদিন পড়াশোনা ও জিম করার একটি ব্যালান্সড দৈনিক রুটিন তৈরি করো..."
}

private fun getAgentSamplePrompts(agent: AiSquadAgent): List<String> = when (agent) {
    AiSquadAgent.ARYAN -> listOf(
        "পাইথনে একটি ওয়েব স্ক্র্যাপার কোড",
        "কোটলিন স্টেটফ্লো ও কমপোজ উদাহরণ",
        "SQL ডেটাবেস অপ্টিমাইজেশন ট্রিকস"
    )
    AiSquadAgent.MAYA -> listOf(
        "ছুটির জন্য একটি ফর্মাল আবেদনপত্র",
        "বৃষ্টি ও চা নিয়ে একটি মিষ্টি কবিতা",
        "নতুন প্রোডাক্ট লঞ্চের ফেসবুক পোস্ট"
    )
    AiSquadAgent.SIYAM -> listOf(
        "কোয়ান্টাম কম্পিউটিং সহজ ভাষায় ব্যাখ্যা",
        "বাংলাদেশের অর্থনৈতিক অগ্রযাত্রার পয়েন্ট",
        "স্মৃতিশক্তি বাড়ানোর বৈজ্ঞানিক উপায়"
    )
    AiSquadAgent.NILOY -> listOf(
        "সকালের প্রোডাক্টিভ স্টাডি রুটিন",
        "১০,০০০ টাকার মাসিক সেভিংস প্ল্যান",
        "নতুন স্টার্টআপ বিজনেস রোডম্যাপ"
    )
}
