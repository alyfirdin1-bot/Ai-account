package com.example.ui.screens.hub

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Animation
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import android.graphics.BitmapFactory
import com.example.R
import com.example.data.AssistantSettings
import com.example.data.LiveVoiceState
import com.example.data.PriyaAvatarOutfit
import com.example.device.PriyaWallpaperTarget
import com.example.ui.SystemPermissionsStatus
import com.example.ui.components.PriyaFullBodyCharacterStage
import com.example.ui.theme.MidnightCard
import com.example.ui.theme.MidnightOutline
import com.example.ui.theme.MidnightSurfaceVariant
import com.example.ui.theme.MidnightVoid
import com.example.ui.theme.PriyaAmber
import com.example.ui.theme.PriyaEmerald
import com.example.ui.theme.PriyaSky
import com.example.ui.theme.PriyaTeal
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.io.File

fun LazyListScope.smartHubAvatarStudioSection(
    settings: AssistantSettings,
    permissions: SystemPermissionsStatus,
    liveState: LiveVoiceState,
    speechLevel: Float,
    isTtsSpeaking: Boolean,
    floatingCharacterVisible: Boolean,
    onSelectOutfit: (PriyaAvatarOutfit) -> Unit,
    onImportCustomOutfit: (Int, Uri) -> Unit,
    onToggleHomeAnimation: (Boolean) -> Unit,
    onToggleFloatingCharacter: (Boolean) -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onPinHomeWidget: () -> Unit,
    onSetWallpaper: (PriyaWallpaperTarget) -> Unit = {},
    onTestCharacterMotion: () -> Unit = {}
) {
    // 1. Live Interactive Character Preview Stage
    item {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MidnightCard,
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .border(1.dp, PriyaTeal.copy(alpha = 0.4f), RoundedCornerShape(22.dp))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Checkroom,
                            contentDescription = null,
                            tint = PriyaTeal,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "প্রিয়ার পোশাক ও হোম স্টুডিও",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = PriyaTeal.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = settings.avatarOutfit.shortBadgeBn,
                            style = MaterialTheme.typography.labelSmall,
                            color = PriyaTeal,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "যেকোনো পোশাক বা আপনার ছবিতে রিয়েল-টাইম পরিবর্তন করুন, হোম স্ক্রিনে এনিমেশন চালু করুন এবং ফ্লোটিং চরিত্র হিসেবে ফোনের উপরে রাখুন।",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                Spacer(modifier = Modifier.height(12.dp))

                PriyaFullBodyCharacterStage(
                    liveState = liveState,
                    behaviorMode = settings.behaviorMode,
                    avatarOutfit = settings.avatarOutfit,
                    customOutfit1Path = settings.customOutfit1Path,
                    customOutfit2Path = settings.customOutfit2Path,
                    enableIdleAnimation = settings.avatarHomeAnimEnabled,
                    speechLevel = speechLevel,
                    isTtsSpeaking = isTtsSpeaking,
                    onClick = {
                        val next = when (settings.avatarOutfit) {
                            PriyaAvatarOutfit.CLASSIC -> PriyaAvatarOutfit.KITCHEN_APRON
                            PriyaAvatarOutfit.KITCHEN_APRON -> PriyaAvatarOutfit.COZY_CARDIGAN
                            PriyaAvatarOutfit.COZY_CARDIGAN -> PriyaAvatarOutfit.SKETCH_APRON
                            PriyaAvatarOutfit.SKETCH_APRON -> PriyaAvatarOutfit.SKETCH_CARDIGAN
                            PriyaAvatarOutfit.SKETCH_CARDIGAN -> if (settings.customOutfit1Path.isNotBlank()) PriyaAvatarOutfit.CUSTOM_1 else PriyaAvatarOutfit.CLASSIC
                            PriyaAvatarOutfit.CUSTOM_1 -> if (settings.customOutfit2Path.isNotBlank()) PriyaAvatarOutfit.CUSTOM_2 else PriyaAvatarOutfit.CLASSIC
                            PriyaAvatarOutfit.CUSTOM_2 -> PriyaAvatarOutfit.CLASSIC
                        }
                        onSelectOutfit(next)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(310.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Animation,
                            contentDescription = null,
                            tint = PriyaAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "হোম স্ক্রিন ও চরিত্র এনিমেশন",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary
                            )
                            Text(
                                text = "চোখ পড়া, মুখ নড়া ও হাত নাড়ার এনিমেশন চালু রাখুন",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                    Switch(
                        checked = settings.avatarHomeAnimEnabled,
                        onCheckedChange = onToggleHomeAnimation,
                        colors = SwitchDefaults.colors(checkedTrackColor = PriyaTeal),
                        modifier = Modifier.testTag("avatar_home_animation_switch")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedButton(
                    onClick = onTestCharacterMotion,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("test_character_motion_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Animation,
                        contentDescription = null,
                        tint = PriyaTeal,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "চোখ, মুখ ও হাত নড়াচড়া টেস্ট করুন",
                        color = TextPrimary
                    )
                }
            }
        }
    }

    // 2. Outfit Switcher & Custom 2-Photo Slots Card
    item {
        val custom1Picker = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia()
        ) { uri ->
            if (uri != null) onImportCustomOutfit(1, uri)
        }
        val custom2Picker = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia()
        ) { uri ->
            if (uri != null) onImportCustomOutfit(2, uri)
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
                Text(
                    text = "পোশাক পরিবর্তন করুন ও স্থায়ী রাখুন",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "আগের বানি লুক, কিচেন অ্যাপ্রন লুক, কার্ডিগান লুক অথবা আপনার পছন্দের ২টি ছবি চেঞ্জ করে পরান। মুখেও বলতে পারেন: 'অ্যাপ্রন পরো' বা 'আগের পোশাক পরো'।",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                Spacer(modifier = Modifier.height(12.dp))

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val builtIns = listOf(
                        PriyaAvatarOutfit.CLASSIC,
                        PriyaAvatarOutfit.KITCHEN_APRON,
                        PriyaAvatarOutfit.COZY_CARDIGAN,
                        PriyaAvatarOutfit.SKETCH_APRON,
                        PriyaAvatarOutfit.SKETCH_CARDIGAN
                    )
                    items(builtIns, key = { it.id }) { outfit ->
                        val selected = settings.avatarOutfit == outfit
                        val drawableRes = when (outfit) {
                            PriyaAvatarOutfit.KITCHEN_APRON -> R.drawable.img_priya_outfit_apron_1797431332580
                            PriyaAvatarOutfit.COZY_CARDIGAN -> R.drawable.img_priya_outfit_cardigan_1797431334671
                            PriyaAvatarOutfit.SKETCH_APRON -> R.drawable.img_priya_colored_sketch_apron_1797433299457
                            PriyaAvatarOutfit.SKETCH_CARDIGAN -> R.drawable.img_priya_colored_sketch_cardigan_1797433299783
                            else -> R.drawable.img_priya_colored_vcut_1797409875346
                        }
                        OutfitPreviewCard(
                            title = outfit.shortBadgeBn,
                            selected = selected,
                            drawableRes = drawableRes,
                            customFilePath = "",
                            onClick = { onSelectOutfit(outfit) },
                            tag = "outfit_card_${outfit.id}"
                        )
                    }

                    item {
                        OutfitPreviewCard(
                            title = if (settings.customOutfit1Path.isNotBlank()) "কাস্টম ১" else "ছবি ১ দিন",
                            selected = settings.avatarOutfit == PriyaAvatarOutfit.CUSTOM_1,
                            drawableRes = null,
                            customFilePath = settings.customOutfit1Path,
                            onClick = {
                                if (settings.customOutfit1Path.isNotBlank()) {
                                    onSelectOutfit(PriyaAvatarOutfit.CUSTOM_1)
                                } else {
                                    custom1Picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                }
                            },
                            tag = "outfit_card_custom_1"
                        )
                    }

                    item {
                        OutfitPreviewCard(
                            title = if (settings.customOutfit2Path.isNotBlank()) "কাস্টম ২" else "ছবি ২ দিন",
                            selected = settings.avatarOutfit == PriyaAvatarOutfit.CUSTOM_2,
                            drawableRes = null,
                            customFilePath = settings.customOutfit2Path,
                            onClick = {
                                if (settings.customOutfit2Path.isNotBlank()) {
                                    onSelectOutfit(PriyaAvatarOutfit.CUSTOM_2)
                                } else {
                                    custom2Picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                }
                            },
                            tag = "outfit_card_custom_2"
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            custom1Picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("pick_custom_outfit_1_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AddPhotoAlternate,
                            contentDescription = "কাস্টম ছবি ১ বদলান",
                            tint = PriyaSky,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("ছবি ১ বদলান", color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    OutlinedButton(
                        onClick = {
                            custom2Picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("pick_custom_outfit_2_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AddPhotoAlternate,
                            contentDescription = "কাস্টম ছবি ২ বদলান",
                            tint = PriyaAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("ছবি ২ বদলান", color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }

    // 3. Home Screen Widget & Touch-Draggable Floating Character Overlay Card
    item {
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
                    Icon(
                        imageVector = Icons.Filled.TouchApp,
                        contentDescription = null,
                        tint = PriyaEmerald,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "ফোনের হোম স্ক্রিনে প্রিয়া ও ফ্লোটিং এনিমেশন",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "হোম স্ক্রিনে প্রিয়ার ছবি ও এনিমেশন উইজেট যোগ করুন। ছবির উপর টিপ দিলেই ফোনের উপরে প্রিয়া ভেসে উঠবে যা আপনি হোম স্ক্রিনের যেকোনো জায়গায় ছুঁয়ে সরাতে পারবেন।",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                Spacer(modifier = Modifier.height(12.dp))

                if (!permissions.overlayGranted) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = PriyaAmber.copy(alpha = 0.14f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, PriyaAmber.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = "ফোনের উপরে প্রিয়াকে রাখতে Overlay অনুমতি দিন",
                                style = MaterialTheme.typography.labelLarge,
                                color = PriyaAmber
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            OutlinedButton(
                                onClick = onOpenOverlaySettings,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("grant_overlay_for_character_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.OpenInNew,
                                    contentDescription = null,
                                    tint = PriyaAmber,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Overlay অনুমতি অন করুন", color = TextPrimary)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ফোনের উপরে ফ্লোটিং প্রিয়া",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        Text(
                            text = if (floatingCharacterVisible) "চালু আছে — হোম স্ক্রিনে টেনে যেকোনো জায়গায় রাখুন" else "চালু করলে হোম স্ক্রিনে সব সময় ভাসবে ও ছোঁয়া যাবে",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (floatingCharacterVisible) PriyaEmerald else TextSecondary
                        )
                    }
                    Switch(
                        checked = floatingCharacterVisible || settings.floatingCharacterEnabled,
                        onCheckedChange = onToggleFloatingCharacter,
                        colors = SwitchDefaults.colors(checkedTrackColor = PriyaEmerald),
                        modifier = Modifier.testTag("floating_character_switch")
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = onPinHomeWidget,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PriyaTeal,
                        contentColor = MidnightVoid
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("pin_home_widget_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Home,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("ফোনের হোম স্ক্রিনে ছবি উইজেট যোগ করুন")
                }
            }
        }
    }

    // 4. Phone Home & Lock Screen Wallpaper Card
    item {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MidnightCard,
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .border(1.dp, PriyaSky.copy(alpha = 0.4f), RoundedCornerShape(22.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Wallpaper,
                        contentDescription = null,
                        tint = PriyaSky,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "হোম ও লক স্ক্রিন ওয়ালপেপার সেট করুন",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "উপরে সিলেক্ট করা প্রিয়ার ছবিটি (${settings.avatarOutfit.shortBadgeBn}) ডার্ক স্টুডিও ব্যাকগ্রাউন্ডসহ সরাসরি ফোনের হোম স্ক্রিন ও লক স্ক্রিনে ওয়ালপেপার হিসেবে সেট করুন।",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onSetWallpaper(PriyaWallpaperTarget.HOME) },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("set_home_wallpaper_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Home,
                            contentDescription = null,
                            tint = PriyaTeal,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("হোম স্ক্রিন", color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }

                    OutlinedButton(
                        onClick = { onSetWallpaper(PriyaWallpaperTarget.LOCK) },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("set_lock_wallpaper_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = PriyaAmber,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("লক স্ক্রিন", color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = { onSetWallpaper(PriyaWallpaperTarget.BOTH) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PriyaSky,
                        contentColor = MidnightVoid
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("set_both_wallpaper_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Wallpaper,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("হোম ও লক উভয় স্ক্রিনে ওয়ালপেপার সেট করুন")
                }
            }
        }
    }
}

@Composable
private fun OutfitPreviewCard(
    title: String,
    selected: Boolean,
    drawableRes: Int?,
    customFilePath: String,
    onClick: () -> Unit,
    tag: String
) {
    val customBitmap = remember(customFilePath) {
        if (customFilePath.isNotBlank() && File(customFilePath).exists()) {
            runCatching {
                val opts = BitmapFactory.Options().apply { inSampleSize = 3 }
                BitmapFactory.decodeFile(customFilePath, opts)
            }.getOrNull()
        } else null
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) PriyaTeal.copy(alpha = 0.18f) else MidnightSurfaceVariant,
        modifier = Modifier
            .width(106.dp)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) PriyaTeal else MidnightOutline,
                shape = RoundedCornerShape(16.dp)
            )
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .testTag(tag)
    ) {
        Column(
            modifier = Modifier.padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(3f / 4f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF040B1B)),
                contentAlignment = Alignment.Center
            ) {
                when {
                    customBitmap != null -> {
                        Image(
                            bitmap = customBitmap.asImageBitmap(),
                            contentDescription = title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    drawableRes != null -> {
                        Image(
                            painter = painterResource(id = drawableRes),
                            contentDescription = title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    else -> {
                        Icon(
                            imageVector = Icons.Filled.AddPhotoAlternate,
                            contentDescription = title,
                            tint = PriyaSky,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                if (selected) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "নির্বাচিত",
                        tint = PriyaTeal,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .size(18.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) PriyaTeal else TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
