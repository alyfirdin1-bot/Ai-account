package com.example.ui.screens.hub

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.material3.Text
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.AiKeyProvider
import com.example.data.ApiKeyStatus
import com.example.data.AssistantSettings
import com.example.data.BuiltInFreeAiModel
import com.example.data.FreeTierExternalModelCatalog
import com.example.data.FreeTierExternalModelPreset
import com.example.data.KeyInspectionResult
import com.example.data.SavedAiApiKey
import com.example.ui.theme.MidnightCard
import com.example.ui.theme.MidnightOutline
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

@OptIn(ExperimentalLayoutApi::class)
fun LazyListScope.smartHubAiApiVaultSection(
    settings: AssistantSettings,
    savedAiKeys: List<SavedAiApiKey>,
    isCheckingAiKey: Boolean,
    lastKeyInspection: KeyInspectionResult?,
    isSandboxTestingKey: Boolean,
    sandboxTestReply: String?,
    onDetectKeyHint: (String, String) -> AiKeyProvider,
    onInspectAndAddKey: (String, String, String, AiKeyProvider?) -> Unit,
    onReverifyKey: (SavedAiApiKey) -> Unit,
    onSetActiveCustomAiKey: (String) -> Unit,
    onUpdateKeyModel: (String, String) -> Unit,
    onDeleteKey: (String) -> Unit,
    onTestSandboxWithKey: (SavedAiApiKey, String) -> Unit,
    onClearInspection: () -> Unit,
    onSelectBuiltInFreeModel: (BuiltInFreeAiModel) -> Unit = {},
    onToggleAlwaysLiveWebSearch: (Boolean) -> Unit = {},
    onActivateExternalPreset: (FreeTierExternalModelPreset) -> Boolean = { false }
) {
    item {
        BuiltInFreeModelsSwitcherCard(
            settings = settings,
            savedAiKeys = savedAiKeys,
            onSelectBuiltInFreeModel = onSelectBuiltInFreeModel,
            onSetActiveCustomAiKey = onSetActiveCustomAiKey,
            onToggleAlwaysLiveWebSearch = onToggleAlwaysLiveWebSearch
        )
    }

    item {
        var preselectedProviderFromPreset by remember { mutableStateOf<AiKeyProvider?>(null) }
        var presetPromptNotice by remember { mutableStateOf<String?>(null) }

        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            FreeTierOpenCatalogCard(
                settings = settings,
                savedAiKeys = savedAiKeys,
                onActivatePreset = { preset ->
                    val switched = onActivateExternalPreset(preset)
                    if (!switched) {
                        preselectedProviderFromPreset = preset.provider
                        presetPromptNotice = "${preset.displayNameBn} ব্যবহার করতে নিচে ${preset.provider.displayNameBn}-এর ফ্রি API Key পেস্ট করুন—ভল্টে থাকলে সাথে সাথেই সুইচ হবে!"
                    } else {
                        presetPromptNotice = null
                    }
                },
                noticeMessage = presetPromptNotice
            )

            VaultHeroAndInputCard(
                isCheckingAiKey = isCheckingAiKey,
                lastKeyInspection = lastKeyInspection,
                suggestedProvider = preselectedProviderFromPreset,
                onDetectKeyHint = onDetectKeyHint,
                onInspectAndAddKey = onInspectAndAddKey,
                onClearInspection = onClearInspection
            )
        }
    }

    item {
        ActiveEngineSelectorCard(
            settings = settings,
            savedAiKeys = savedAiKeys,
            onSetActiveCustomAiKey = onSetActiveCustomAiKey
        )
    }

    if (savedAiKeys.isEmpty()) {
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MidnightCard,
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .border(1.dp, MidnightOutline, RoundedCornerShape(22.dp))
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Filled.Key,
                        contentDescription = null,
                        tint = PriyaTeal,
                        modifier = Modifier.size(34.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "ভল্টে এখনো কোনো কাস্টম AI Key নেই",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "উপরে OpenAI, Gemini, Claude, Groq, OpenRouter, Grok, DeepSeek বা যেকোনো AI Key দিলে যাচাই হয়ে অ্যাক্টিভ হলেই স্বয়ংক্রিয়ভাবে এখানে যুক্ত হবে।",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }
    } else {
        item {
            Row(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "সঞ্চিত এআই ভল্ট (${savedAiKeys.size}টি Key)",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                val activeCount = savedAiKeys.count { it.status == ApiKeyStatus.ACTIVE }
                Text(
                    text = "$activeCount টি সক্রিয়",
                    style = MaterialTheme.typography.labelMedium,
                    color = PriyaEmerald
                )
            }
        }

        items(savedAiKeys, key = { it.id }) { item ->
            SavedAiKeyCard(
                item = item,
                isActiveInChat = settings.activeCustomAiKeyId == item.id && item.status == ApiKeyStatus.ACTIVE,
                isCheckingAiKey = isCheckingAiKey,
                isSandboxTestingKey = isSandboxTestingKey,
                onActivateForChat = { onSetActiveCustomAiKey(item.id) },
                onDeactivateToDefault = { onSetActiveCustomAiKey("") },
                onReverify = { onReverifyKey(item) },
                onUpdateModel = { newModel -> onUpdateKeyModel(item.id, newModel) },
                onDelete = { onDeleteKey(item.id) },
                onRunSandbox = { prompt -> onTestSandboxWithKey(item, prompt) }
            )
        }
    }

    if (!sandboxTestReply.isNullOrBlank()) {
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MidnightCard,
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .border(1.dp, PriyaSky.copy(alpha = 0.6f), RoundedCornerShape(22.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = PriyaSky)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "লাইভ এআই টেস্ট উত্তর",
                                style = MaterialTheme.typography.titleSmall,
                                color = PriyaSky
                            )
                        }
                        IconButton(onClick = onClearInspection) {
                            Icon(Icons.Filled.Close, contentDescription = "বন্ধ করুন", tint = TextSecondary)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = sandboxTestReply,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BuiltInFreeModelsSwitcherCard(
    settings: AssistantSettings,
    savedAiKeys: List<SavedAiApiKey>,
    onSelectBuiltInFreeModel: (BuiltInFreeAiModel) -> Unit,
    onSetActiveCustomAiKey: (String) -> Unit,
    onToggleAlwaysLiveWebSearch: (Boolean) -> Unit
) {
    val activeCustom = savedAiKeys.firstOrNull {
        it.id == settings.activeCustomAiKeyId && it.status == ApiKeyStatus.ACTIVE
    }
    val selectedBuiltIn = BuiltInFreeAiModel.fromId(settings.selectedBuiltInModelId)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MidnightCard,
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxWidth()
            .border(1.5.dp, PriyaEmerald.copy(alpha = 0.65f), RoundedCornerShape(22.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = PriyaEmerald)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "সব ফ্রি AI মডেল সুইচার (কোনো Key ছাড়াই ফ্রি)",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "যেকোনো সময় একটি ফ্রি এআই মডেল থেকে আরেকটিতে সুইচ করে ব্যবহার করুন এবং চাইলে আবার আগেরটিতে ফিরে আসুন:",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (settings.alwaysLiveWebSearch) PriyaSky.copy(alpha = 0.12f) else MidnightVoid,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        if (settings.alwaysLiveWebSearch) PriyaSky.copy(alpha = 0.65f) else MidnightOutline,
                        RoundedCornerShape(14.dp)
                    )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "রিয়েল-টাইম Google ইন্টারনেট সার্চ (সব প্রশ্নে)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (settings.alwaysLiveWebSearch) PriyaSky else TextPrimary
                        )
                        Text(
                            text = "চালু থাকলে যা বলবেন Google Search দিয়ে ইন্টারনেট থেকে সূত্রসহ সাম্প্রতিক তথ্য খুঁজে উত্তর দেবে।",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = settings.alwaysLiveWebSearch,
                        onCheckedChange = onToggleAlwaysLiveWebSearch,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MidnightVoid,
                            checkedTrackColor = PriyaSky
                        ),
                        modifier = Modifier.testTag("always_live_web_search_switch")
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BuiltInFreeAiModel.entries.forEach { model ->
                    val isSelected = activeCustom == null && selectedBuiltIn == model
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) PriyaEmerald.copy(alpha = 0.14f) else MidnightVoid,
                        onClick = { onSelectBuiltInFreeModel(model) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) PriyaEmerald else MidnightOutline,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .testTag("builtin_free_model_${model.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = model.displayNameBn,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (isSelected) PriyaEmerald else TextPrimary
                                    )
                                }
                                Text(
                                    text = model.badgeBn,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PriyaTeal
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = model.descriptionBn,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "সক্রিয় মডেল",
                                    tint = PriyaEmerald
                                )
                            } else {
                                Text(
                                    text = "সুইচ",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PriyaTeal
                                )
                            }
                        }
                    }
                }
            }

            if (activeCustom != null) {
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { onSetActiveCustomAiKey("") },
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize()
                ) {
                    Text("কাস্টম Key বন্ধ করে ফ্রি Gemini-তে ফিরুন")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FreeTierOpenCatalogCard(
    settings: AssistantSettings,
    savedAiKeys: List<SavedAiApiKey>,
    onActivatePreset: (FreeTierExternalModelPreset) -> Unit,
    noticeMessage: String?
) {
    val activeCustom = savedAiKeys.firstOrNull {
        it.id == settings.activeCustomAiKeyId && it.status == ApiKeyStatus.ACTIVE
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MidnightCard,
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxWidth()
            .border(1.dp, PriyaSky.copy(alpha = 0.5f), RoundedCornerShape(22.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "পপুলার ওপেন ও ফ্রি-টিয়ার AI মডেলসমূহ (Llama, DeepSeek, Qwen, GPT-OSS, Gemma)",
                style = MaterialTheme.typography.titleSmall,
                color = PriyaSky
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Groq, OpenRouter (:free), Hugging Face, Cerebras বা Mistral-এর ফ্রি API Key ভল্টে যোগ করা থাকলে নিচের যেকোনো মডেলে ১ ট্যাপেই সুইচ করতে পারবেন:",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
            Spacer(modifier = Modifier.height(10.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FreeTierExternalModelCatalog.presets.forEach { preset ->
                    val hasActiveProviderKey = savedAiKeys.any {
                        it.provider == preset.provider && it.status == ApiKeyStatus.ACTIVE
                    }
                    val isCurrentlyActive = activeCustom != null &&
                        activeCustom.provider == preset.provider &&
                        activeCustom.selectedModel.equals(preset.modelId, ignoreCase = true)

                    FilterChip(
                        selected = isCurrentlyActive,
                        onClick = { onActivatePreset(preset) },
                        label = {
                            Text(
                                text = if (hasActiveProviderKey) "${preset.displayNameBn} ✓" else preset.displayNameBn,
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PriyaEmerald,
                            selectedLabelColor = MidnightVoid,
                            containerColor = if (hasActiveProviderKey) PriyaTeal.copy(alpha = 0.16f) else MidnightSurfaceVariant,
                            labelColor = if (hasActiveProviderKey) PriyaTeal else TextSecondary
                        ),
                        modifier = Modifier.testTag("free_preset_${preset.id}")
                    )
                }
            }

            if (!noticeMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = PriyaAmber.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = noticeMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = PriyaAmber,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VaultHeroAndInputCard(
    isCheckingAiKey: Boolean,
    lastKeyInspection: KeyInspectionResult?,
    suggestedProvider: AiKeyProvider? = null,
    onDetectKeyHint: (String, String) -> AiKeyProvider,
    onInspectAndAddKey: (String, String, String, AiKeyProvider?) -> Unit,
    onClearInspection: () -> Unit
) {
    var apiKeyInput by remember { mutableStateOf("") }
    var labelInput by remember { mutableStateOf("") }
    var customBaseUrlInput by remember { mutableStateOf("") }
    var showRawKey by remember { mutableStateOf(false) }
    var showCustomUrlField by remember { mutableStateOf(false) }
    var selectedProviderOverride by remember(suggestedProvider) {
        mutableStateOf<AiKeyProvider?>(suggestedProvider)
    }

    val liveDetectedHint = remember(apiKeyInput, customBaseUrlInput, selectedProviderOverride) {
        selectedProviderOverride ?: onDetectKeyHint(apiKeyInput, customBaseUrlInput)
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = PriyaTeal,
        unfocusedBorderColor = MidnightOutline,
        focusedTextColor = TextPrimary,
        unfocusedTextColor = TextPrimary,
        focusedLabelColor = PriyaTeal,
        unfocusedLabelColor = TextSecondary
    )

    Column(
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MidnightCard,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, PriyaTeal.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Key, contentDescription = null, tint = PriyaTeal)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "ইউনিভার্সাল AI API Key ইনস্পেক্টর ও ভল্ট",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "যেকোনো এআই-এর API Key দিন—অ্যাপ অটো চিনে নেবে এটি কোন এআই ও কীভাবে কাজ করে, লাইভ যাচাই করে Active নাকি Reject তা জানাবে এবং Active হলে অটো-অ্যাড করে নেবে। যত খুশি ততগুলো অ্যাড করতে পারবেন!",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = apiKeyInput,
                    onValueChange = { apiKeyInput = it },
                    label = { Text("যেকোনো AI API Key পেস্ট করুন") },
                    placeholder = { Text("যেমন: sk-..., AIza..., sk-ant-..., gsk_..., sk-or-...") },
                    visualTransformation = if (showRawKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showRawKey = !showRawKey }) {
                            Icon(
                                imageVector = if (showRawKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showRawKey) "Key লুকান" else "Key দেখুন",
                                tint = TextSecondary
                            )
                        }
                    },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_key_input")
                )

                if (apiKeyInput.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = PriyaTeal.copy(alpha = 0.12f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, PriyaTeal.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "তাৎক্ষণিক শনাক্তকরণ: ${liveDetectedHint.displayNameBn}",
                                style = MaterialTheme.typography.labelLarge,
                                color = PriyaTeal
                            )
                            Text(
                                text = liveDetectedHint.aiCategoryBn,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = labelInput,
                    onValueChange = { labelInput = it },
                    label = { Text("নাম / নোট (ঐচ্ছিক, যেমন: আমার GPT-6.3 Key)") },
                    singleLine = true,
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "প্রোভাইডার সিলেক্ট (স্বয়ংক্রিয় রাখতে 'অটো' রাখুন):",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))

                val chipProviders = remember {
                    listOf<AiKeyProvider?>(
                        null,
                        AiKeyProvider.OPENAI,
                        AiKeyProvider.GEMINI,
                        AiKeyProvider.ANTHROPIC,
                        AiKeyProvider.OPENROUTER,
                        AiKeyProvider.GROQ,
                        AiKeyProvider.XAI,
                        AiKeyProvider.DEEPSEEK,
                        AiKeyProvider.PERPLEXITY,
                        AiKeyProvider.HUGGINGFACE,
                        AiKeyProvider.CEREBRAS,
                        AiKeyProvider.MISTRAL,
                        AiKeyProvider.CUSTOM_OPENAI
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    chipProviders.forEach { providerOption ->
                        val isSelected = selectedProviderOverride == providerOption
                        val chipLabel = providerOption?.displayNameBn?.substringBefore(" (") ?: "অটো-ডিটেক্ট"
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedProviderOverride = providerOption
                                if (providerOption == AiKeyProvider.CUSTOM_OPENAI) {
                                    showCustomUrlField = true
                                }
                            },
                            label = { Text(chipLabel) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PriyaTeal,
                                selectedLabelColor = MidnightVoid,
                                containerColor = MidnightSurfaceVariant,
                                labelColor = TextSecondary
                            )
                        )
                    }
                }

                TextButton(
                    onClick = { showCustomUrlField = !showCustomUrlField },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text(
                        text = if (showCustomUrlField) "কাস্টম Endpoint URL লুকান" else "+ কাস্টম OpenAI-Compatible Endpoint URL দিন",
                        color = PriyaSky
                    )
                }

                AnimatedVisibility(visible = showCustomUrlField) {
                    OutlinedTextField(
                        value = customBaseUrlInput,
                        onValueChange = { customBaseUrlInput = it },
                        label = { Text("Custom Base URL (যেমন: https://api.together.xyz/v1)") },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp)
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Button(
                    onClick = {
                        onInspectAndAddKey(
                            apiKeyInput,
                            labelInput,
                            customBaseUrlInput,
                            selectedProviderOverride
                        )
                    },
                    enabled = apiKeyInput.trim().isNotEmpty() && !isCheckingAiKey,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PriyaTeal,
                        contentColor = MidnightVoid
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("verify_add_ai_key_btn")
                ) {
                    if (isCheckingAiKey) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MidnightVoid,
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("লাইভ API যাচাই চলছে...")
                    } else {
                        Icon(Icons.Filled.Shield, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("যাচাই করুন ও অ্যাক্টিভ হলে অ্যাড করুন")
                    }
                }
            }
        }

        if (lastKeyInspection != null) {
            val borderColor = when (lastKeyInspection.status) {
                ApiKeyStatus.ACTIVE -> PriyaEmerald
                ApiKeyStatus.QUOTA_EXHAUSTED -> PriyaAmber
                ApiKeyStatus.REJECTED, ApiKeyStatus.NETWORK_ERROR -> PriyaRose
            }
            val statusIcon = when (lastKeyInspection.status) {
                ApiKeyStatus.ACTIVE -> Icons.Filled.CheckCircle
                ApiKeyStatus.QUOTA_EXHAUSTED -> Icons.Filled.Warning
                ApiKeyStatus.REJECTED, ApiKeyStatus.NETWORK_ERROR -> Icons.Filled.ErrorOutline
            }

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MidnightCard,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.5.dp, borderColor.copy(alpha = 0.8f), RoundedCornerShape(22.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(statusIcon, contentDescription = null, tint = borderColor)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = lastKeyInspection.status.labelBn,
                                style = MaterialTheme.typography.titleMedium,
                                color = borderColor
                            )
                        }
                        IconButton(onClick = onClearInspection) {
                            Icon(Icons.Filled.Close, contentDescription = "রিপোর্ট সরান", tint = TextSecondary)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "শনাক্তকৃত এআই: ${lastKeyInspection.detectedProvider.displayNameBn}",
                        style = MaterialTheme.typography.titleSmall,
                        color = TextPrimary
                    )
                    Text(
                        text = "ধরন: ${lastKeyInspection.detectedProvider.aiCategoryBn}",
                        style = MaterialTheme.typography.bodySmall,
                        color = PriyaTeal
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "স্ট্যাটাস বিবরণ: ${lastKeyInspection.statusMessageBn}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextPrimary
                    )

                    if (lastKeyInspection.autoAdded) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = PriyaEmerald.copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "✅ অ্যাক্টিভ প্রমাণিত হওয়ায় আপনার আনলিমিটেড এআই ভল্টে অটো-অ্যাড হয়েছে!",
                                style = MaterialTheme.typography.labelMedium,
                                color = PriyaEmerald,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MidnightVoid,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MidnightOutline, RoundedCornerShape(12.dp))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Info, contentDescription = null, tint = PriyaSky, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "এটি কী ধরনের এআই ও কীভাবে কাজ করে:",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = PriyaSky
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = lastKeyInspection.detectedProvider.howItWorksBn,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }

                    if (lastKeyInspection.discoveredModels.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "অ্যাভেলেবেল মডেলসমূহ (${lastKeyInspection.discoveredModels.size}টি):",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            lastKeyInspection.discoveredModels.take(8).forEach { modelName ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MidnightSurfaceVariant
                                ) {
                                    Text(
                                        text = modelName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextPrimary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveEngineSelectorCard(
    settings: AssistantSettings,
    savedAiKeys: List<SavedAiApiKey>,
    onSetActiveCustomAiKey: (String) -> Unit
) {
    val activeCustomKey = savedAiKeys.firstOrNull {
        it.id == settings.activeCustomAiKeyId && it.status == ApiKeyStatus.ACTIVE
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MidnightCard,
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxWidth()
            .border(1.dp, MidnightOutline, RoundedCornerShape(22.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = PriyaAmber)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "অ্যাপের বর্তমান চ্যাট এআই ইঞ্জিন",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            if (activeCustomKey != null) {
                Text(
                    text = "সক্রিয় কাস্টম ইঞ্জিন: ${activeCustomKey.label} (${activeCustomKey.selectedModel})",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = PriyaEmerald
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "কাস্টম Key কোনো কারণে ব্যর্থ হলে অ্যাপ স্বয়ংক্রিয়ভাবে বিল্ট-ইন Firebase Gemini-তে কাজ চালিয়ে নেবে—কোনো সমস্যা হবে না।",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { onSetActiveCustomAiKey("") },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text("বিল্ট-ইন Firebase Gemini ডিফল্টে ফিরুন")
                }
            } else {
                Text(
                    text = "বিল্ট-ইন Firebase Gemini (ডিফল্ট • ফ্রি ও নিরাপদ)",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = PriyaTeal
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "নিচের যেকোনো সক্রিয় AI Key-তে 'চ্যাটে ব্যবহার করুন' চাপলে প্রিয়া সেই এআই দিয়েও কথা বলবে।",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SavedAiKeyCard(
    item: SavedAiApiKey,
    isActiveInChat: Boolean,
    isCheckingAiKey: Boolean,
    isSandboxTestingKey: Boolean,
    onActivateForChat: () -> Unit,
    onDeactivateToDefault: () -> Unit,
    onReverify: () -> Unit,
    onUpdateModel: (String) -> Unit,
    onDelete: () -> Unit,
    onRunSandbox: (String) -> Unit
) {
    var showSecret by remember { mutableStateOf(false) }
    var showDetails by remember { mutableStateOf(false) }
    var showSandbox by remember { mutableStateOf(false) }
    var sandboxPrompt by remember { mutableStateOf("হ্যালো! তুমি কোন এআই মডেল এবং বাংলায় কীভাবে সাহায্য করতে পারো?") }
    val dateFormat = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    val statusColor = when (item.status) {
        ApiKeyStatus.ACTIVE -> PriyaEmerald
        ApiKeyStatus.QUOTA_EXHAUSTED -> PriyaAmber
        ApiKeyStatus.REJECTED, ApiKeyStatus.NETWORK_ERROR -> PriyaRose
    }

    val maskedKey = remember(item.apiKey) {
        if (item.apiKey.length <= 10) {
            "••••••••"
        } else {
            "${item.apiKey.take(6)}••••••${item.apiKey.takeLast(4)}"
        }
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MidnightCard,
        modifier = Modifier
            .widthIn(max = 680.dp)
            .fillMaxWidth()
            .border(
                width = if (isActiveInChat) 1.5.dp else 1.dp,
                color = if (isActiveInChat) PriyaEmerald else MidnightOutline,
                shape = RoundedCornerShape(20.dp)
            )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = item.provider.displayNameBn,
                        style = MaterialTheme.typography.labelMedium,
                        color = PriyaTeal
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { showSecret = !showSecret }) {
                        Icon(
                            imageVector = if (showSecret) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = if (showSecret) "Key লুকান" else "Key দেখুন",
                            tint = TextSecondary
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = "মুছে ফেলুন",
                            tint = PriyaRose
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Key: ${if (showSecret) item.apiKey else maskedKey}",
                style = MaterialTheme.typography.bodySmall,
                color = TextMuted
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${item.status.labelBn} • ${item.statusMessageBn}",
                style = MaterialTheme.typography.bodySmall,
                color = statusColor
            )
            Text(
                text = "মডেল: ${item.selectedModel} • শেষ যাচাই: ${dateFormat.format(Date(item.lastCheckedMillis))}",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (item.status == ApiKeyStatus.ACTIVE) {
                    Button(
                        onClick = { if (isActiveInChat) onDeactivateToDefault() else onActivateForChat() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isActiveInChat) PriyaEmerald else PriyaTeal,
                            contentColor = MidnightVoid
                        ),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isActiveInChat) "চ্যাটে সক্রিয় ✅" else "চ্যাটে ব্যবহার করুন")
                    }

                    OutlinedButton(
                        onClick = { showSandbox = !showSandbox },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("টেস্ট চ্যাট")
                    }
                }

                OutlinedButton(
                    onClick = onReverify,
                    enabled = !isCheckingAiKey,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("রি-চেক")
                }

                OutlinedButton(
                    onClick = { showDetails = !showDetails },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Filled.Info, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (showDetails) "তথ্য লুকান" else "কীভাবে কাজ করে ও মডেল")
                }
            }

            AnimatedVisibility(visible = showDetails) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MidnightVoid,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MidnightOutline, RoundedCornerShape(12.dp))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "ধরন: ${item.provider.aiCategoryBn}",
                                style = MaterialTheme.typography.labelLarge,
                                color = PriyaTeal
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = item.provider.howItWorksBn,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }

                    if (item.discoveredModels.isNotEmpty()) {
                        Text(
                            text = "মডেল পরিবর্তন করতে ট্যাপ করুন:",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            item.discoveredModels.take(15).forEach { m ->
                                FilterChip(
                                    selected = item.selectedModel == m,
                                    onClick = { onUpdateModel(m) },
                                    label = { Text(m) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = PriyaTeal,
                                        selectedLabelColor = MidnightVoid,
                                        containerColor = MidnightSurfaceVariant,
                                        labelColor = TextSecondary
                                    )
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = showSandbox) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = sandboxPrompt,
                        onValueChange = { sandboxPrompt = it },
                        label = { Text("এই AI-কে পরীক্ষা করতে কিছু জিজ্ঞাসা করুন") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PriyaSky,
                            unfocusedBorderColor = MidnightOutline,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onRunSandbox(sandboxPrompt) },
                        enabled = sandboxPrompt.isNotBlank() && !isSandboxTestingKey,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PriyaSky,
                            contentColor = MidnightVoid
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                    ) {
                        if (isSandboxTestingKey) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = MidnightVoid,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("উত্তর আসছে...")
                        } else {
                            Icon(Icons.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("লাইভ টেস্ট মেসেজ পাঠান")
                        }
                    }
                }
            }
        }
    }
}
