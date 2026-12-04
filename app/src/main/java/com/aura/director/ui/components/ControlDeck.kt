package com.aura.director.ui.components

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.FlashAuto
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.aura.director.data.CameraMode
import com.aura.director.data.CameraUiState
import com.aura.director.data.FlashOption
import com.aura.director.data.RecommendedSettings
import com.aura.director.ui.theme.AuraTokens
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun TopFloatingPillBar(
    state: CameraUiState,
    onToggleGrid: () -> Unit,
    onToggleHorizon: () -> Unit,
    onToggleAutoCoach: () -> Unit,
    onToggleVoiceCoach: () -> Unit,
    onCycleFlash: () -> Unit,
    onFlipCamera: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = AuraTokens.GlassSurface,
        shape = CircleShape,
        border = BorderStroke(1.dp, AuraTokens.GlassBorder),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            IconButton(onClick = onToggleGrid, modifier = Modifier.size(36.dp)) {
                Icon(
                    Icons.Rounded.GridOn,
                    contentDescription = "Grid",
                    tint = if (state.showGrid) AuraTokens.CyanAccent else AuraTokens.MutedInk,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(onClick = onToggleHorizon, modifier = Modifier.size(36.dp)) {
                Icon(
                    Icons.Rounded.Straighten,
                    contentDescription = "Horizon Level",
                    tint = if (state.showHorizon) AuraTokens.CyanAccent else AuraTokens.MutedInk,
                    modifier = Modifier.size(18.dp)
                )
            }
            val coachBg by animateColorAsState(
                if (state.isAutoCoachEnabled) AuraTokens.CyanAccent else Color.White.copy(alpha = 0.08f),
                label = "coach_bg"
            )
            Surface(
                color = coachBg,
                shape = CircleShape,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onToggleAutoCoach)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.AutoAwesome,
                        contentDescription = "AI Auto-Coach",
                        tint = if (state.isAutoCoachEnabled) AuraTokens.Obsidian else AuraTokens.CrispOffWhite,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (state.isAutoCoachEnabled) "COACH ON" else "COACH",
                        color = if (state.isAutoCoachEnabled) AuraTokens.Obsidian else AuraTokens.CrispOffWhite,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            IconButton(onClick = onToggleVoiceCoach, modifier = Modifier.size(36.dp)) {
                Icon(
                    if (state.isVoiceCoachEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                    contentDescription = "Voice Coaching",
                    tint = if (state.isVoiceCoachEnabled) AuraTokens.LevelEmerald else AuraTokens.MutedInk,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(onClick = onCycleFlash, modifier = Modifier.size(36.dp)) {
                val icon = when (state.flashOption) {
                    FlashOption.OFF -> Icons.Rounded.FlashOff
                    FlashOption.AUTO -> Icons.Rounded.FlashAuto
                    FlashOption.ON -> Icons.Rounded.FlashOn
                }
                Icon(
                    icon,
                    contentDescription = "Flash",
                    tint = if (state.flashOption == FlashOption.OFF) AuraTokens.MutedInk else AuraTokens.AmberHighlight,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(onClick = onFlipCamera, modifier = Modifier.size(36.dp)) {
                Icon(
                    Icons.Rounded.Cameraswitch,
                    contentDescription = "Flip Camera",
                    tint = AuraTokens.CrispOffWhite,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(onClick = onOpenSettings, modifier = Modifier.size(36.dp)) {
                Icon(
                    Icons.Rounded.Settings,
                    contentDescription = "API Settings",
                    tint = if (state.hasApiKey) AuraTokens.MutedInk else AuraTokens.AmberHighlight,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun BottomControlDeck(
    state: CameraUiState,
    onApplyAiSettings: () -> Unit,
    onToggleProTray: () -> Unit,
    onManualEvChange: (Float) -> Unit,
    onManualIsoChange: (Int) -> Unit,
    onManualShutterChange: (Int) -> Unit,
    onManualFocusChange: (Float) -> Unit,
    onResetManual: () -> Unit,
    onSelectMode: (CameraMode) -> Unit,
    onShutter: () -> Unit,
    onScanScene: () -> Unit,
    onOpenGallery: (Uri?) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(AuraTokens.expressiveSpring()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AnimatedVisibility(visible = state.settingsAppliedBanner != null) {
            Surface(
                color = AuraTokens.LevelEmerald.copy(alpha = 0.2f),
                shape = CircleShape,
                border = BorderStroke(1.dp, AuraTokens.LevelEmerald.copy(alpha = 0.6f))
            ) {
                Text(
                    text = state.settingsAppliedBanner.orEmpty(),
                    color = AuraTokens.LevelEmerald,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }
        }

        // Collapsible Pro Manual Exposure / ISO / Shutter / Focus Tray
        AnimatedVisibility(
            visible = state.isProTrayExpanded,
            enter = fadeIn() + expandVertically(AuraTokens.expressiveSpring()),
            exit = fadeOut() + shrinkVertically(AuraTokens.expressiveSpring())
        ) {
            ProManualTray(
                state = state,
                onEvChange = onManualEvChange,
                onIsoChange = onManualIsoChange,
                onShutterChange = onManualShutterChange,
                onFocusChange = onManualFocusChange,
                onResetAuto = onResetManual
            )
        }

        // AI-Recommended Settings Strip + APPLY AI SETTINGS
        state.directorCue?.recommendedSettings?.let { settings ->
            AiSettingsPillStrip(settings = settings, onApply = onApplyAiSettings)
        }

        // Live Recording Timer
        AnimatedVisibility(visible = state.isRecording) {
            val mins = state.recordingSeconds / 60
            val secs = state.recordingSeconds % 60
            Surface(color = AuraTokens.RecordCrimson, shape = CircleShape) {
                Text(
                    text = "REC %02d:%02d".format(mins, secs),
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }
        }

        // Mode Selector + PRO Tray Toggle Row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ModeSegmentedPill(selected = state.mode, onSelect = onSelectMode)

            val proBg by animateColorAsState(
                if (state.isProTrayExpanded) AuraTokens.CyanAccent else AuraTokens.GlassSurface,
                label = "pro_bg"
            )
            Surface(
                color = proBg,
                shape = CircleShape,
                border = BorderStroke(1.dp, AuraTokens.GlassBorder),
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onToggleProTray)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.Tune,
                        contentDescription = "Pro Controls",
                        tint = if (state.isProTrayExpanded) AuraTokens.Obsidian else AuraTokens.CrispOffWhite,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "PRO",
                        color = if (state.isProTrayExpanded) AuraTokens.Obsidian else AuraTokens.CrispOffWhite,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Bottom Action Row: Gallery | Morphing Shutter | SCAN SCENE
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(AuraTokens.GlassSurface)
                    .border(1.5.dp, AuraTokens.GlassBorder, CircleShape)
                    .clickable { onOpenGallery(state.latestMediaUri) },
                contentAlignment = Alignment.Center
            ) {
                if (state.latestMediaUri != null) {
                    AsyncImage(
                        model = state.latestMediaUri,
                        contentDescription = "Latest Media",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(52.dp)
                    )
                } else {
                    Icon(
                        Icons.Rounded.PhotoLibrary,
                        contentDescription = "Gallery",
                        tint = AuraTokens.MutedInk,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            val innerSize by animateDpAsState(
                targetValue = if (state.isRecording) 30.dp else 62.dp,
                animationSpec = AuraTokens.expressiveSpring(),
                label = "shutter_size"
            )
            val innerCorner by animateDpAsState(
                targetValue = if (state.isRecording) 8.dp else 31.dp,
                animationSpec = AuraTokens.expressiveSpring(),
                label = "shutter_corner"
            )
            val innerColor by animateColorAsState(
                targetValue = if (state.mode == CameraMode.VIDEO) AuraTokens.RecordCrimson else AuraTokens.CrispOffWhite,
                label = "shutter_color"
            )

            Box(
                modifier = Modifier
                    .size(78.dp)
                    .clip(CircleShape)
                    .border(3.dp, Color.White.copy(alpha = 0.9f), CircleShape)
                    .clickable(onClick = onShutter),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(innerSize)
                        .clip(RoundedCornerShape(innerCorner))
                        .background(innerColor)
                )
            }

            Surface(
                color = AuraTokens.GlassSurface,
                shape = CircleShape,
                border = BorderStroke(1.dp, AuraTokens.CyanAccent.copy(alpha = 0.65f)),
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onScanScene)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.Radar,
                        contentDescription = "Scan Scene",
                        tint = AuraTokens.CyanAccent,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ProManualTray(
    state: CameraUiState,
    onEvChange: (Float) -> Unit,
    onIsoChange: (Int) -> Unit,
    onShutterChange: (Int) -> Unit,
    onFocusChange: (Float) -> Unit,
    onResetAuto: () -> Unit
) {
    Surface(
        color = AuraTokens.GlassSurface,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, AuraTokens.GlassBorder),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (state.isManualExposure) "PRO MANUAL (AE OFF)" else "PRO CONTROLS (AE ON)",
                    color = AuraTokens.CyanAccent,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Text(
                    text = "RESET AUTO",
                    color = AuraTokens.AmberHighlight,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onResetAuto)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }

            ProSliderRow(
                label = "EV",
                valueText = String.format(Locale.US, "%+.1f", state.manualEv),
                value = state.manualEv,
                range = -2f..2f,
                onValueChange = onEvChange
            )
            ProSliderRow(
                label = "ISO",
                valueText = state.manualIso.toString(),
                value = state.manualIso.toFloat(),
                range = 50f..3200f,
                onValueChange = { onIsoChange((it / 50f).roundToInt() * 50) }
            )
            ProSliderRow(
                label = "SS",
                valueText = "1/${state.manualShutterDenom}s",
                value = state.manualShutterDenom.toFloat(),
                range = 30f..2000f,
                onValueChange = { onShutterChange(it.roundToInt()) }
            )
            ProSliderRow(
                label = "FOC",
                valueText = if (state.manualFocusNormalized <= 0.01f) "AUTO" else "${(state.manualFocusNormalized * 100).roundToInt()}%",
                value = state.manualFocusNormalized,
                range = 0f..1f,
                onValueChange = onFocusChange
            )
        }
    }
}

@Composable
private fun ProSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = AuraTokens.MutedInk,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(34.dp)
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = AuraTokens.CyanAccent,
                activeTrackColor = AuraTokens.CyanAccent,
                inactiveTrackColor = Color.White.copy(alpha = 0.16f)
            ),
            modifier = Modifier
                .weight(1f)
                .height(30.dp)
        )
        Text(
            text = valueText,
            color = AuraTokens.CrispOffWhite,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .width(52.dp)
                .padding(start = 6.dp)
        )
    }
}

@Composable
private fun AiSettingsPillStrip(settings: RecommendedSettings, onApply: () -> Unit) {
    Surface(
        color = AuraTokens.GlassSurface,
        shape = CircleShape,
        border = BorderStroke(1.dp, AuraTokens.GlassBorder),
        modifier = Modifier.padding(horizontal = 14.dp)
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MetricTag("ISO", settings.iso)
            MetricTag("SS", settings.shutter)
            MetricTag("EV", settings.ev)
            MetricTag("WB", settings.wb)
            Surface(
                color = AuraTokens.CyanAccent,
                shape = CircleShape,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onApply)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = AuraTokens.Obsidian,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "APPLY AI SETTINGS",
                        color = AuraTokens.Obsidian,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricTag(label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text = "$label ", color = AuraTokens.MutedInk, fontSize = 10.sp, fontWeight = FontWeight.Medium)
        Text(text = value, color = AuraTokens.CrispOffWhite, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ModeSegmentedPill(selected: CameraMode, onSelect: (CameraMode) -> Unit) {
    Surface(
        color = AuraTokens.GlassSurface,
        shape = CircleShape,
        border = BorderStroke(1.dp, AuraTokens.GlassBorder)
    ) {
        Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            CameraMode.entries.forEach { mode ->
                val isSelected = mode == selected
                val bg by animateColorAsState(
                    if (isSelected) Color.White.copy(alpha = 0.16f) else Color.Transparent,
                    label = "mode_pill_bg"
                )
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(bg)
                        .clickable { onSelect(mode) }
                        .padding(horizontal = 18.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = mode.name,
                        color = if (isSelected) AuraTokens.CrispOffWhite else AuraTokens.MutedInk,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        letterSpacing = 1.sp
                    )
                }
            }
        }
    }
}

@Composable
fun PermissionsOnboardingCard(onGrantPermissions: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = AuraTokens.GlassSurface,
            shape = RoundedCornerShape(28.dp),
            border = BorderStroke(1.dp, AuraTokens.GlassBorder)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = "AURA Director",
                    color = AuraTokens.CrispOffWhite,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Grant Camera, Microphone, and Media access to enable the live CameraX viewfinder, real-time AI framing cues, voice coaching, and MediaStore gallery capture.",
                    color = AuraTokens.MutedInk,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
                Button(
                    onClick = onGrantPermissions,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AuraTokens.CyanAccent,
                        contentColor = AuraTokens.Obsidian
                    ),
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Enable Camera & Audio", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApiKeySettingsSheet(
    initialKey: String,
    engineLabel: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var keyInput by remember { mutableStateOf(initialKey) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF12161E)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("AI Director Engine", color = AuraTokens.CrispOffWhite, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("Active route: $engineLabel", color = AuraTokens.CyanAccent, fontSize = 12.sp)
            OutlinedTextField(
                value = keyInput,
                onValueChange = { keyInput = it },
                label = { Text("Gemini API Key (Encrypted)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    onSave(keyInput)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = AuraTokens.CyanAccent,
                    contentColor = AuraTokens.Obsidian
                ),
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save Securely", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
