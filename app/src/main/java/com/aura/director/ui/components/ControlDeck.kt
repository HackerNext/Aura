package com.aura.director.ui.components

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewComfy
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.aura.director.data.CameraMode
import com.aura.director.data.CameraUiState
import com.aura.director.data.FlashOption
import com.aura.director.data.RecommendedSettings
import com.aura.director.data.ShutterUnit
import com.aura.director.data.WbPreset
import com.aura.director.ui.theme.AuraTokens
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Iconic Blackmagic Cinema-style Status Strip:
 * FPS | SHUTTER (° or 1/s) | ISO (Live) | WB | TIMECODE | BATTERY & STORAGE
 */
@Composable
fun CinemaStatusTopBar(
    state: CameraUiState,
    onTapFps: () -> Unit,
    onTapShutterLock: () -> Unit,
    onTapPro: () -> Unit,
    onOpenSlate: () -> Unit,
    modifier: Modifier = Modifier
) {
    val liveShutterDenom = if (state.telemetry.liveShutterNs > 0L) {
        (1_000_000_000.0 / state.telemetry.liveShutterNs).roundToInt().coerceAtLeast(1)
    } else state.manualShutterDenom

    val shutterLabel = if (state.shutterUnit == ShutterUnit.ANGLE) {
        "${state.shutterAngleDeg.roundToInt()}°"
    } else {
        "1/${if (state.isManualExposure) state.manualShutterDenom else liveShutterDenom}"
    }

    val isoLabel = if (state.isManualExposure) "${state.manualIso}" else "A ${state.telemetry.liveIso}"
    val wbLabel = if (state.wbPreset == WbPreset.CUSTOM) "${state.manualKelvin}K" else state.wbPreset.label

    Surface(
        color = AuraTokens.DeepGlass,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, AuraTokens.GlassBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Row 1: Blackmagic numeric cinema metrics
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CinemaStatCell("RES", state.resolution.label, onTapFps)
                CinemaStatCell("FPS", "${state.targetFps}", onTapFps)
                CinemaStatCell(
                    label = if (state.shutterUnit == ShutterUnit.ANGLE) "SHUTTER" else "SS",
                    value = shutterLabel,
                    onClick = onTapShutterLock,
                    accent = state.isManualExposure
                )
                CinemaStatCell("ISO", isoLabel, onTapPro, accent = state.isManualExposure)
                CinemaStatCell("WB", wbLabel, onTapPro, accent = state.wbPreset != WbPreset.AUTO)
                CinemaStatCell("SLATE", "S${state.slate.scene} T${state.slate.take}", onOpenSlate)
            }

            // Row 2: Live Timecode + Battery + Storage
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .background(
                                if (state.isRecording) AuraTokens.RecordCrimson else AuraTokens.LevelEmerald,
                                CircleShape
                            )
                    )
                    Text(
                        text = state.timecodeText,
                        color = if (state.isRecording) AuraTokens.RecordCrimson else AuraTokens.CrispOffWhite,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Text(
                    text = String.format(
                        Locale.US,
                        "%s • %d%% • %.1f GB FREE",
                        state.stabilization.label,
                        state.batteryPercent,
                        state.freeStorageGb
                    ),
                    color = AuraTokens.MutedInk,
                    fontSize = 9.5.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}

@Composable
private fun CinemaStatCell(label: String, value: String, onClick: () -> Unit, accent: Boolean = false) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(text = label, color = AuraTokens.MutedInk, fontSize = 8.sp, fontWeight = FontWeight.Bold)
        Text(
            text = value,
            color = if (accent) AuraTokens.CyanAccent else AuraTokens.CrispOffWhite,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
fun QuickActionPillBar(
    state: CameraUiState,
    onToggleAutoCoach: () -> Unit,
    onToggleVoiceCoach: () -> Unit,
    onToggleAeAfLock: () -> Unit,
    onOpenGuidesSheet: () -> Unit,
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
                .padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            val coachBg by animateColorAsState(
                if (state.isAutoCoachEnabled) AuraTokens.CyanAccent else Color.White.copy(alpha = 0.08f),
                label = "coach_bg"
            )
            Surface(
                color = coachBg,
                shape = CircleShape,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onToggleAutoCoach)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.AutoAwesome,
                        contentDescription = "AI Coach",
                        tint = if (state.isAutoCoachEnabled) AuraTokens.Obsidian else AuraTokens.CrispOffWhite,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (state.isAutoCoachEnabled) "COACH ON" else "COACH",
                        color = if (state.isAutoCoachEnabled) AuraTokens.Obsidian else AuraTokens.CrispOffWhite,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            IconButton(onClick = onToggleVoiceCoach, modifier = Modifier.size(34.dp)) {
                Icon(
                    if (state.isVoiceCoachEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                    contentDescription = "Voice Coach",
                    tint = if (state.isVoiceCoachEnabled) AuraTokens.LevelEmerald else AuraTokens.MutedInk,
                    modifier = Modifier.size(17.dp)
                )
            }

            IconButton(onClick = onToggleAeAfLock, modifier = Modifier.size(34.dp)) {
                Icon(
                    if (state.isAeAfLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                    contentDescription = "AE/AF Lock",
                    tint = if (state.isAeAfLocked) AuraTokens.AmberHighlight else AuraTokens.MutedInk,
                    modifier = Modifier.size(17.dp)
                )
            }

            IconButton(onClick = onOpenGuidesSheet, modifier = Modifier.size(34.dp)) {
                val activeOverlay = state.showZebras || state.showFocusPeaking || state.showFalseColor || state.aspectGuide.ratio != null
                Icon(
                    Icons.Rounded.ViewComfy,
                    contentDescription = "Cinema Monitoring Tools",
                    tint = if (activeOverlay) AuraTokens.CyanAccent else AuraTokens.CrispOffWhite,
                    modifier = Modifier.size(17.dp)
                )
            }

            IconButton(onClick = onCycleFlash, modifier = Modifier.size(34.dp)) {
                val icon = when (state.flashOption) {
                    FlashOption.OFF -> Icons.Rounded.FlashOff
                    FlashOption.AUTO -> Icons.Rounded.FlashAuto
                    FlashOption.ON -> Icons.Rounded.FlashOn
                }
                Icon(
                    icon,
                    contentDescription = "Flash",
                    tint = if (state.flashOption == FlashOption.OFF) AuraTokens.MutedInk else AuraTokens.AmberHighlight,
                    modifier = Modifier.size(17.dp)
                )
            }

            IconButton(onClick = onFlipCamera, modifier = Modifier.size(34.dp)) {
                Icon(
                    Icons.Rounded.Cameraswitch,
                    contentDescription = "Flip Camera",
                    tint = AuraTokens.CrispOffWhite,
                    modifier = Modifier.size(17.dp)
                )
            }

            IconButton(onClick = onOpenSettings, modifier = Modifier.size(34.dp)) {
                Icon(
                    Icons.Rounded.Settings,
                    contentDescription = "Settings",
                    tint = if (state.hasApiKey) AuraTokens.CrispOffWhite else AuraTokens.AmberHighlight,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}

/**
 * Zoom Lens Presets + Interactive Smooth Zoom Slider
 */
@Composable
fun ZoomControlStrip(
    zoomRatio: Float,
    minZoom: Float,
    maxZoom: Float,
    showSlider: Boolean,
    onSelectZoom: (Float) -> Unit,
    onToggleSlider: () -> Unit
) {
    val presets = remember(minZoom, maxZoom) {
        buildList {
            if (minZoom < 0.85f) add((minZoom * 10f).roundToInt() / 10f)
            add(1.0f)
            if (maxZoom >= 2.0f) add(2.0f)
            if (maxZoom >= 3.0f) add(3.0f)
            if (maxZoom >= 5.0f) add(5.0f)
        }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        AnimatedVisibility(visible = showSlider) {
            Surface(
                color = AuraTokens.DeepGlass,
                shape = CircleShape,
                border = BorderStroke(1.dp, AuraTokens.GlassBorder),
                modifier = Modifier.padding(horizontal = 24.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = String.format(Locale.US, "%.1fx", zoomRatio),
                        color = AuraTokens.CyanAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.width(38.dp)
                    )
                    Slider(
                        value = zoomRatio.coerceIn(minZoom, maxZoom),
                        onValueChange = onSelectZoom,
                        valueRange = minZoom..maxZoom.coerceAtLeast(minZoom + 0.5f),
                        colors = SliderDefaults.colors(
                            thumbColor = AuraTokens.CyanAccent,
                            activeTrackColor = AuraTokens.CyanAccent,
                            inactiveTrackColor = Color.White.copy(alpha = 0.2f)
                        ),
                        modifier = Modifier.weight(1f).height(28.dp)
                    )
                }
            }
        }

        Surface(
            color = AuraTokens.DeepGlass,
            shape = CircleShape,
            border = BorderStroke(1.dp, AuraTokens.GlassBorder)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                presets.forEach { preset ->
                    val active = kotlin.math.abs(zoomRatio - preset) < 0.15f
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (active) AuraTokens.CyanAccent else Color.Transparent)
                            .clickable { onSelectZoom(preset) }
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (preset == preset.toInt().toFloat()) "${preset.toInt()}x" else "${preset}x",
                            color = if (active) AuraTokens.Obsidian else AuraTokens.CrispOffWhite,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (showSlider) Color.White.copy(alpha = 0.18f) else Color.Transparent)
                        .clickable(onClick = onToggleSlider)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = String.format(Locale.US, "%.1fx ▾", zoomRatio),
                        color = AuraTokens.AmberHighlight,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}

/**
 * Fixed-Bottom Control Deck:
 * NO animateContentSize on the outer container so the Shutter/Record button NEVER jumps or clips off-screen!
 */
@Composable
fun BottomControlDeck(
    state: CameraUiState,
    onApplyAiSettings: () -> Unit,
    onLock180Shutter: () -> Unit,
    onUndoAiSettings: () -> Unit,
    onToggleProTray: () -> Unit,
    onManualEvChange: (Float) -> Unit,
    onManualIsoChange: (Int) -> Unit,
    onManualShutterChange: (Int) -> Unit,
    onShutterAngleChange: (Float) -> Unit,
    onWbPresetSelect: (WbPreset) -> Unit,
    onManualKelvinChange: (Int) -> Unit,
    onManualTintChange: (Int) -> Unit,
    onManualFocusChange: (Float) -> Unit,
    onSaveRackPreset: (Int) -> Unit,
    onPullRackPreset: (Int) -> Unit,
    onResetManual: () -> Unit,
    onSelectZoom: (Float) -> Unit,
    onToggleZoomSlider: () -> Unit,
    onSelectMode: (CameraMode) -> Unit,
    onShutter: () -> Unit,
    onScanScene: () -> Unit,
    onOpenGallery: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Status banner with quick UNDO
        AnimatedVisibility(visible = state.settingsAppliedBanner != null) {
            Surface(
                color = AuraTokens.DeepGlass,
                shape = CircleShape,
                border = BorderStroke(1.dp, AuraTokens.LevelEmerald.copy(alpha = 0.7f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = state.settingsAppliedBanner.orEmpty(),
                        color = AuraTokens.LevelEmerald,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (state.canUndoAiSettings) {
                        Text(
                            text = "UNDO",
                            color = AuraTokens.AmberHighlight,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.clickable(onClick = onUndoAiSettings)
                        )
                    }
                }
            }
        }

        // Collapsible Blackmagic Pro Manual Tray (Exposure | White Balance | Rack Focus tabs)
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
                onShutterAngleChange = onShutterAngleChange,
                onLock180 = onLock180Shutter,
                onWbPresetSelect = onWbPresetSelect,
                onKelvinChange = onManualKelvinChange,
                onTintChange = onManualTintChange,
                onFocusChange = onManualFocusChange,
                onSaveRackPreset = onSaveRackPreset,
                onPullRackPreset = onPullRackPreset,
                onResetAuto = onResetManual
            )
        }

        // AI-Recommended Settings Strip (compact, never clipped)
        state.directorCue?.recommendedSettings?.let { settings ->
            AiSettingsPillStrip(settings = settings, onApply = onApplyAiSettings)
        }

        // Zoom Lens Presets + Slider
        ZoomControlStrip(
            zoomRatio = state.zoomRatio,
            minZoom = state.minZoomRatio,
            maxZoom = state.maxZoomRatio,
            showSlider = state.showZoomSlider,
            onSelectZoom = onSelectZoom,
            onToggleSlider = onToggleZoomSlider
        )

        // Mode Selector + PRO Tray Pill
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
                modifier = Modifier.clip(CircleShape).clickable(onClick = onToggleProTray)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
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
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Pinned Action Row: Gallery | Tactile Morphing Shutter / Record | SCAN SCENE
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(AuraTokens.GlassSurface)
                    .border(1.5.dp, AuraTokens.GlassBorder, CircleShape)
                    .clickable(onClick = onOpenGallery),
                contentAlignment = Alignment.Center
            ) {
                if (state.latestMediaUri != null) {
                    AsyncImage(
                        model = state.latestMediaUri,
                        contentDescription = "Media Clips",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(50.dp)
                    )
                } else {
                    Icon(Icons.Rounded.PhotoLibrary, "Gallery", tint = AuraTokens.MutedInk, modifier = Modifier.size(21.dp))
                }
            }

            val innerSize by animateDpAsState(
                targetValue = if (state.isRecording) 28.dp else 60.dp,
                animationSpec = AuraTokens.expressiveSpring(),
                label = "shutter_size"
            )
            val innerCorner by animateDpAsState(
                targetValue = if (state.isRecording) 8.dp else 30.dp,
                animationSpec = AuraTokens.expressiveSpring(),
                label = "shutter_corner"
            )
            val innerColor by animateColorAsState(
                targetValue = if (state.mode == CameraMode.VIDEO) AuraTokens.RecordCrimson else AuraTokens.CrispOffWhite,
                label = "shutter_color"
            )

            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .border(3.dp, Color.White.copy(alpha = 0.92f), CircleShape)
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
                modifier = Modifier.size(50.dp).clip(CircleShape).clickable(onClick = onScanScene)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Radar, "Scan Scene", tint = AuraTokens.CyanAccent, modifier = Modifier.size(23.dp))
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
    onShutterAngleChange: (Float) -> Unit,
    onLock180: () -> Unit,
    onWbPresetSelect: (WbPreset) -> Unit,
    onKelvinChange: (Int) -> Unit,
    onTintChange: (Int) -> Unit,
    onFocusChange: (Float) -> Unit,
    onSaveRackPreset: (Int) -> Unit,
    onPullRackPreset: (Int) -> Unit,
    onResetAuto: () -> Unit
) {
    var activeTab by remember { mutableIntStateOf(0) } // 0=EXP, 1=WB, 2=FOCUS

    Surface(
        color = AuraTokens.DeepGlass,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, AuraTokens.GlassBorder),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("EXPOSURE", "WB / TINT", "RACK FOCUS").forEachIndexed { idx, title ->
                        val selected = activeTab == idx
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (selected) AuraTokens.CyanAccent else Color.White.copy(alpha = 0.08f))
                                .clickable { activeTab = idx }
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = title,
                                color = if (selected) AuraTokens.Obsidian else AuraTokens.CrispOffWhite,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Text(
                    text = "AUTO",
                    color = AuraTokens.AmberHighlight,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.clip(CircleShape).clickable(onClick = onResetAuto).padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }

            when (activeTab) {
                0 -> {
                    ProSliderRow(
                        label = "EV",
                        valueText = String.format(Locale.US, "%+.1f", state.manualEv),
                        value = state.manualEv,
                        range = -2f..2f,
                        onValueChange = onEvChange
                    )
                    ProSliderRow(
                        label = "ISO",
                        valueText = "${state.manualIso}",
                        value = state.manualIso.toFloat().coerceIn(
                            state.telemetry.minIso.toFloat(),
                            state.telemetry.maxIso.toFloat().coerceAtMost(6400f)
                        ),
                        range = state.telemetry.minIso.toFloat()..state.telemetry.maxIso.toFloat().coerceAtMost(6400f),
                        onValueChange = { onIsoChange((it / 25f).roundToInt() * 25) }
                    )
                    if (state.shutterUnit == ShutterUnit.ANGLE) {
                        ProSliderRow(
                            label = "ANG",
                            valueText = "${state.shutterAngleDeg.roundToInt()}°",
                            value = state.shutterAngleDeg,
                            range = 15f..360f,
                            onValueChange = onShutterAngleChange
                        )
                    } else {
                        ProSliderRow(
                            label = "SS",
                            valueText = "1/${state.manualShutterDenom}s",
                            value = state.manualShutterDenom.toFloat().coerceIn(24f, 2000f),
                            range = 24f..2000f,
                            onValueChange = { onShutterChange(it.roundToInt()) }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Surface(
                            color = AuraTokens.CyanAccent.copy(alpha = 0.16f),
                            shape = CircleShape,
                            border = BorderStroke(1.dp, AuraTokens.CyanAccent.copy(alpha = 0.5f)),
                            modifier = Modifier.clip(CircleShape).clickable(onClick = onLock180)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.MovieFilter, null, tint = AuraTokens.CyanAccent, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("LOCK 180° MATCHED EXPOSURE", color = AuraTokens.CyanAccent, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                1 -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        WbPreset.entries.forEach { preset ->
                            val active = state.wbPreset == preset
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (active) AuraTokens.AmberHighlight else Color.White.copy(alpha = 0.08f))
                                    .clickable { onWbPresetSelect(preset) }
                                    .padding(horizontal = 9.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = preset.label,
                                    color = if (active) AuraTokens.Obsidian else AuraTokens.CrispOffWhite,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    ProSliderRow(
                        label = "TEMP",
                        valueText = "${state.manualKelvin}K",
                        value = state.manualKelvin.toFloat(),
                        range = 2500f..10000f,
                        onValueChange = { onKelvinChange((it / 100f).roundToInt() * 100) }
                    )
                    ProSliderRow(
                        label = "TINT",
                        valueText = String.format(Locale.US, "%+d", state.manualTint),
                        value = state.manualTint.toFloat(),
                        range = -50f..50f,
                        onValueChange = { onTintChange(it.roundToInt()) }
                    )
                }
                else -> {
                    ProSliderRow(
                        label = "FOC",
                        valueText = if (state.manualFocusNormalized <= 0.01f) "AUTO" else "${(state.manualFocusNormalized * 100).roundToInt()}%",
                        value = state.manualFocusNormalized,
                        range = 0f..1f,
                        onValueChange = onFocusChange
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("RACK PRESETS", color = AuraTokens.MutedInk, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                Triple(1, "F1", state.rackFocusA),
                                Triple(2, "F2", state.rackFocusB),
                                Triple(3, "F3", state.rackFocusC)
                            ).forEach { (slot, label, savedVal) ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(if (savedVal != null) AuraTokens.CyanAccent else Color.White.copy(alpha = 0.08f))
                                            .clickable {
                                                if (savedVal != null) onPullRackPreset(slot) else onSaveRackPreset(slot)
                                            }
                                            .padding(horizontal = 9.dp, vertical = 4.dp)
                                    ) {
                                        Text(
                                            text = if (savedVal != null) "PULL $label" else "SET $label",
                                            color = if (savedVal != null) AuraTokens.Obsidian else AuraTokens.CrispOffWhite,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    if (savedVal != null) {
                                        Text(
                                            text = "↻",
                                            color = AuraTokens.MutedInk,
                                            fontSize = 12.sp,
                                            modifier = Modifier.clickable { onSaveRackPreset(slot) }.padding(horizontal = 2.dp)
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
}

@Composable
private fun ProSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = AuraTokens.MutedInk, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(36.dp))
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = AuraTokens.CyanAccent,
                activeTrackColor = AuraTokens.CyanAccent,
                inactiveTrackColor = Color.White.copy(alpha = 0.16f)
            ),
            modifier = Modifier.weight(1f).height(26.dp)
        )
        Text(
            text = valueText,
            color = AuraTokens.CrispOffWhite,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.width(52.dp).padding(start = 6.dp)
        )
    }
}

@Composable
private fun AiSettingsPillStrip(settings: RecommendedSettings, onApply: () -> Unit) {
    Surface(
        color = AuraTokens.DeepGlass,
        shape = CircleShape,
        border = BorderStroke(1.dp, AuraTokens.GlassBorder),
        modifier = Modifier.padding(horizontal = 12.dp)
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricTag("EV", settings.ev)
            MetricTag("WB", settings.wb)
            MetricTag("ISO", settings.iso)
            Surface(
                color = AuraTokens.CyanAccent,
                shape = CircleShape,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onApply)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Tune, null, tint = AuraTokens.Obsidian, modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("APPLY SAFE AI", color = AuraTokens.Obsidian, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

@Composable
private fun MetricTag(label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("$label ", color = AuraTokens.MutedInk, fontSize = 9.5.sp, fontWeight = FontWeight.Medium)
        Text(value, color = AuraTokens.CrispOffWhite, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ModeSegmentedPill(selected: CameraMode, onSelect: (CameraMode) -> Unit) {
    Surface(
        color = AuraTokens.GlassSurface,
        shape = CircleShape,
        border = BorderStroke(1.dp, AuraTokens.GlassBorder)
    ) {
        Row(modifier = Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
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
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = mode.name,
                        color = if (isSelected) AuraTokens.CrispOffWhite else AuraTokens.MutedInk,
                        fontSize = 11.5.sp,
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
    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
        Surface(
            color = AuraTokens.DeepGlass,
            shape = RoundedCornerShape(28.dp),
            border = BorderStroke(1.dp, AuraTokens.GlassBorder)
        ) {
            Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("AURA Cinema Director", color = AuraTokens.CrispOffWhite, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Grant Camera, Microphone, and Media access to unlock the Blackmagic-grade cinema viewfinder, live histogram, VU meter, focus peaking, zebras, and AI Director.",
                    color = AuraTokens.MutedInk,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
                Button(
                    onClick = onGrantPermissions,
                    colors = ButtonDefaults.buttonColors(containerColor = AuraTokens.CyanAccent, contentColor = AuraTokens.Obsidian),
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Enable Camera & Audio", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
