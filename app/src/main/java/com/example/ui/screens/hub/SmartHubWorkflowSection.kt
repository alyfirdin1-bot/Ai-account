package com.example.ui.screens.hub

import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AgentWorkflowPipeline
import com.example.data.WorkflowActionType
import com.example.data.WorkflowAiStepType
import com.example.data.WorkflowTriggerType
import com.example.ui.theme.MidnightCard
import com.example.ui.theme.MidnightOutline
import com.example.ui.theme.MidnightSurfaceVariant
import com.example.ui.theme.MidnightVoid
import com.example.ui.theme.PriyaAmber
import com.example.ui.theme.PriyaEmerald
import com.example.ui.theme.PriyaRose
import com.example.ui.theme.PriyaSky
import com.example.ui.theme.PriyaTeal
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun LazyListScope.smartHubWorkflowSection(
    pipelines: List<AgentWorkflowPipeline>,
    isWorkflowBusy: Boolean,
    onSavePipeline: (String, WorkflowTriggerType, String, WorkflowAiStepType, String, WorkflowActionType) -> Unit,
    onTogglePipeline: (String) -> Unit,
    onDeletePipeline: (String) -> Unit,
    onRunPipelineNow: (AgentWorkflowPipeline, String) -> Unit
) {
    item {
        var nameBn by remember { mutableStateOf("") }
        var selectedTrigger by remember { mutableStateOf(WorkflowTriggerType.INCOMING_MESSAGE) }
        var keywordFilter by remember { mutableStateOf("") }
        var selectedAiStep by remember { mutableStateOf(WorkflowAiStepType.SUMMARIZE_BN) }
        var customInstruction by remember { mutableStateOf("") }
        var selectedAction by remember { mutableStateOf(WorkflowActionType.CREATE_REMINDER) }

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
                .border(1.dp, PriyaTeal.copy(alpha = 0.45f), RoundedCornerShape(22.dp))
                .testTag("workflow_builder_card")
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.AccountTree, contentDescription = null, tint = PriyaTeal)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "ভিজ্যুয়াল AI এজেন্ট ওয়ার্কফ্লো (n8n স্টাইল)",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                }
                Text(
                    "ট্রিগার → AI প্রসেসিং → অ্যাকশন: ধাপে ধাপে স্বয়ংক্রিয় পাইপলাইন তৈরি করুন। মেসেজ বা বিল এলেই প্রিয়া নিজে থেকে কাজ করবে।",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                // Visual flow preview bar
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MidnightVoid,
                    modifier = Modifier.fillMaxWidth().border(1.dp, MidnightOutline, RoundedCornerShape(14.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp).horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FlowNodeBadge("১. ${selectedTrigger.labelBn}", PriyaSky)
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                        FlowNodeBadge("২. ${selectedAiStep.labelBn}", PriyaAmber)
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(16.dp))
                        FlowNodeBadge("৩. ${selectedAction.labelBn}", PriyaEmerald)
                    }
                }

                OutlinedTextField(
                    value = nameBn,
                    onValueChange = { nameBn = it },
                    label = { Text("ওয়ার্কফ্লোর নাম (যেমন: অফিস মেসেজ রিমাইন্ডার)") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth().testTag("workflow_name_input")
                )

                Text("ধাপ ১: কখন চালু হবে (Trigger)", style = MaterialTheme.typography.labelLarge, color = PriyaSky)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WorkflowTriggerType.entries.forEach { trigger ->
                        FilterChip(
                            selected = selectedTrigger == trigger,
                            onClick = { selectedTrigger = trigger },
                            label = { Text(trigger.labelBn) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PriyaSky,
                                selectedLabelColor = MidnightVoid,
                                containerColor = MidnightSurfaceVariant,
                                labelColor = TextSecondary
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = keywordFilter,
                    onValueChange = { keywordFilter = it },
                    label = { Text("কীওয়ার্ড ফিল্টার (ঐচ্ছিক, যেমন: মিটিং, বিল, বস)") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("ধাপ ২: AI কী করবে (Processing)", style = MaterialTheme.typography.labelLarge, color = PriyaAmber)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WorkflowAiStepType.entries.forEach { step ->
                        FilterChip(
                            selected = selectedAiStep == step,
                            onClick = { selectedAiStep = step },
                            label = { Text(step.labelBn) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PriyaAmber,
                                selectedLabelColor = MidnightVoid,
                                containerColor = MidnightSurfaceVariant,
                                labelColor = TextSecondary
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = customInstruction,
                    onValueChange = { customInstruction = it },
                    label = { Text("অতিরিক্ত AI নির্দেশনা (ঐচ্ছিক)") },
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("ধাপ ৩: ফলাফল দিয়ে কী করবে (Action)", style = MaterialTheme.typography.labelLarge, color = PriyaEmerald)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WorkflowActionType.entries.forEach { action ->
                        FilterChip(
                            selected = selectedAction == action,
                            onClick = { selectedAction = action },
                            label = { Text(action.labelBn) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PriyaEmerald,
                                selectedLabelColor = MidnightVoid,
                                containerColor = MidnightSurfaceVariant,
                                labelColor = TextSecondary
                            )
                        )
                    }
                }

                Button(
                    onClick = {
                        onSavePipeline(nameBn, selectedTrigger, keywordFilter, selectedAiStep, customInstruction, selectedAction)
                        nameBn = ""
                        keywordFilter = ""
                        customInstruction = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PriyaTeal, contentColor = MidnightVoid),
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("save_workflow_btn")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("নতুন ওয়ার্কফ্লো পাইপলাইন সেভ করুন", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    item {
        Text(
            text = "সক্রিয় ও সংরক্ষিত ওয়ার্কফ্লো (${pipelines.size}টি)",
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()
        )
    }

    items(pipelines, key = { it.id }) { pipeline ->
        var testInput by remember(pipeline.id) { mutableStateOf("") }
        val dateFormat = remember { SimpleDateFormat("hh:mm a, dd MMM", Locale.getDefault()) }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MidnightCard,
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .border(
                    1.dp,
                    if (pipeline.enabled) PriyaTeal.copy(alpha = 0.5f) else MidnightOutline,
                    RoundedCornerShape(18.dp)
                )
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(pipeline.nameBn, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        if (pipeline.triggerKeywordFilter.isNotBlank()) {
                            Text("ফিল্টার: \"${pipeline.triggerKeywordFilter}\"", style = MaterialTheme.typography.labelSmall, color = PriyaAmber)
                        }
                    }
                    Switch(checked = pipeline.enabled, onCheckedChange = { onTogglePipeline(pipeline.id) })
                    IconButton(onClick = { onDeletePipeline(pipeline.id) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "ওয়ার্কফ্লো মুছুন", tint = PriyaRose)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FlowNodeBadge(pipeline.triggerType.labelBn, PriyaSky)
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(14.dp))
                    FlowNodeBadge(pipeline.aiStepType.labelBn, PriyaAmber)
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(14.dp))
                    FlowNodeBadge(pipeline.actionType.labelBn, PriyaEmerald)
                }

                OutlinedTextField(
                    value = testInput,
                    onValueChange = { testInput = it },
                    label = { Text("টেস্ট ইনপুট (যেমন: কাল বিকাল ৪টায় ক্লায়েন্ট মিটিং)") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PriyaTeal,
                        unfocusedBorderColor = MidnightOutline,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (pipeline.runCount > 0) {
                            "চালানো হয়েছে: ${pipeline.runCount} বার (${dateFormat.format(Date(pipeline.lastRunMillis))})"
                        } else {
                            "এখনও চালানো হয়নি"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    OutlinedButton(
                        onClick = { onRunPipelineNow(pipeline, testInput) },
                        enabled = !isWorkflowBusy,
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("run_workflow_${pipeline.id}")
                    ) {
                        if (isWorkflowBusy) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = PriyaTeal)
                        } else {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = PriyaTeal)
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("এখনই টেস্ট রান", color = PriyaTeal)
                    }
                }

                if (pipeline.lastRunSummaryBn.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MidnightVoid,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "শেষ আউটপুট: ${pipeline.lastRunSummaryBn}",
                            style = MaterialTheme.typography.bodySmall,
                            color = PriyaEmerald,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun FlowNodeBadge(text: String, color: androidx.compose.ui.graphics.Color) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = color.copy(alpha = 0.16f),
        modifier = Modifier.border(1.dp, color.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
        )
    }
}
