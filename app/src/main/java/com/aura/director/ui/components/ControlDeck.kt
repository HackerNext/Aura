package com.aura.director.ui.components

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
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.FlashAuto
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewComfy
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import com.aura.director.data.LutProfile
import com.aura.director.data.RecommendedSettings
import com.aura.director.data.ShutterUnit
import com.aura.director.data.WbPreset
import com.aura.director.ui.theme.AuraTokens
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun CompactTopCinemaStrip(
    state: CameraUiState,
    onToggleDrawer: () -> Unit,
    onToggleAutoCoach: () -> Unit,
    onToggleRotate: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = AuraTokens.DeepGlass,
        shape = CircleShape,
        border = BorderStroke(1.dp, AuraTokens.GlassBorder),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onToggleDrawer)
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .background(
                            if (state.isRecording) AuraTokens.RecordCrimson else AuraTokens.LevelEmerald,
                            CircleShape
                        )
                )
                Text(
                    text = if (state.isRecording) {
                        state.timecodeText
                    } else {
                        "${state.resolution.label} ${state.targetFps}p • ${state.codecProfile.shortLabel}"
                    },
                    color = if (state.isRecording) AuraTokens.RecordCrimson else AuraTokens.CrispOffWhite,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
                Icon(
                    imageVector = if (state.isTopDrawerExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Expand HUD",
                    tint = AuraTokens.CyanAccent,
                    modifier = Modifier.size(18.dp)
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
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
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = "AI Coach",
                            tint = if (state.isAutoCoachEnabled) AuraTokens.Obsidian else AuraTokens.CrispOffWhite,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = if (state.isAutoCoachEnabled) "COACH ON" else "COACH",
                            color = if (state.isAutoCoachEnabled) AuraTokens.Obsidian else AuraTokens.CrispOffWhite,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Surface(
                    color = if (state.isLandscapeLocked) AuraTokens.AmberHighlight else Color.White.copy(alpha = 0.08f),
                    shape = CircleShape,
                    modifier = Modifier.clip(CircleShape).clickable(onClick = onToggleRotate)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.ScreenRotation,
                            contentDescription = "Rotate Portrait / Landscape",
                            tint = if (state.isLandscapeLocked) AuraTokens.Obsidian else AuraTokens.CrispOffWhite,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = if (state.isLandscapeLocked) "LAND" else "PORT",
                            color = if (state.isLandscapeLocked) AuraTokens.Obsidian else AuraTokens.CrispOffWhite,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                IconButton(onClick = onOpenSettings, modifier = Modifier.size(28.dp)) {
                    Icon(
                        Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = if (state.hasApiKey) AuraTokens.CrispOffWhite else AuraTokens.AmberHighlight,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ExpandedCinemaDrawer(
    state: CameraUiState,
    onTapFps: () -> Unit,
    onTapShutterLock: () -> Unit,
    onTapPro: () -> Unit,
    onOpenSlate: () -> Unit,
    onToggleVoiceCoach: () -> Unit,
    onToggleAeAfLock: () -> Unit,
    onOpenGuidesSheet: () -> Unit,
    onCycleFlash: () -> Unit,
    onFlipCamera: () -> Unit,
    onToggleHistogramExpand: () -> Unit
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

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            color = AuraTokens.DeepGlass,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, AuraTokens.GlassBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CinemaStatCell("RES", state.resolution.label, onTapFps)
                    CinemaStatCell("FPS", "${state.targetFps}", onTapFps)
                    CinemaStatCell("SHUTTER", shutterLabel, onTapShutterLock, accent = state.isManualExposure)
                    CinemaStatCell("ISO", isoLabel, onTapPro, accent = state.isManualExposure)
                    CinemaStatCell("WB", wbLabel, onTapPro, accent = state.wbPreset != WbPreset.AUTO)
                    CinemaStatCell("SLATE", "S${state.slate.scene} T${state.slate.take}", onOpenSlate)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${state.timecodeText} • ${state.bitrateOption.label}",
                        color = AuraTokens.CrispOffWhite,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = String.format(
                            Locale.US,
                            "%s • %d%% • %.1fGB",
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

        Surface(
            color = AuraTokens.GlassSurface,
            shape = CircleShape,
            border = BorderStroke(1.dp, AuraTokens.GlassBorder)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(onClick = onToggleVoiceCoach, modifier = Modifier.size(32.dp)) {
                    Icon(
                        if (state.isVoiceCoachEnabled) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeOff,
                        contentDescription = "Voice Coach",
                        tint = if (state.isVoiceCoachEnabled) AuraTokens.LevelEmerald else AuraTokens.MutedInk,
                        modifier = Modifier.size(17.dp)
                    )
                }
                IconButton(onClick = onToggleAeAfLock, modifier = Modifier.size(32.dp)) {
                    Icon(
                        if (state.isAeAfLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                        contentDescription = "AE/AF Lock",
                        tint = if (state.isAeAfLocked) AuraTokens.AmberHighlight else AuraTokens.MutedInk,
                        modifier = Modifier.size(17.dp)
                    )
                }
                IconButton(onClick = onOpenGuidesSheet, modifier = Modifier.size(32.dp)) {
                    val activeOverlay = state.showZebras || state.showFocusPeaking || state.showFalseColor || state.aspectGuide.ratio != null
                    Icon(
                        Icons.Rounded.ViewComfy,
                        contentDescription = "Monitoring Tools",
                        tint = if (activeOverlay) AuraTokens.CyanAccent else AuraTokens.CrispOffWhite,
                        modifier = Modifier.size(17.dp)
                    )
                }
                IconButton(onClick = onCycleFlash, modifier = Modifier.size(32.dp)) {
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
                IconButton(onClick = onFlipCamera, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Cameraswitch, "Flip Camera", tint = AuraTokens.CrispOffWhite, modifier = Modifier.size(17.dp))
                }
            }
        }

        if (state.showHistogram || state.showAudioMeter) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                if (state.showHistogram) {
                    LiveHistogramWidget(
                        data = state.histogram,
                        expanded = state.isHistogramExpanded,
                        onToggleExpand = onToggleHistogramExpand
                    )
                } else Spacer(Modifier.width(1.dp))

                if (state.showAudioMeter) {
                    LiveAudioVuMeter(levelDb = state.audioLevelDb)
                }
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
            .padding(horizontal = 5.dp, vertical = 2.dp)
    ) {
        Text(text = label, color = AuraTokens.MutedInk, fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
        Text(
            text = value,
            color = if (accent) AuraTokens.CyanAccent else AuraTokens.CrispOffWhite,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
    }
}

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

    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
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
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.width(36.dp)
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
                        modifier = Modifier.weight(1f).height(26.dp)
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
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                presets.forEach { preset ->
                    val active = kotlin.math.abs(zoomRatio - preset) < 0.15f
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (active) AuraTokens.CyanAccent else Color.Transparent)
                            .clickable { onSelectZoom(preset) }
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = if (preset == preset.toInt().toFloat()) "${preset.toInt()}x" else "${preset}x",
                            color = if (active) AuraTokens.Obsidian else AuraTokens.CrispOffWhite,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (showSlider) Color.White.copy(alpha = 0.18f) else Color.Transparent)
                        .clickable(onClick = onToggleSlider)
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = String.format(Locale.US, "%.1fx ▾", zoomRatio),
                        color = AuraTokens.AmberHighlight,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}

@Composable
fun BottomControlDeck(
    state: CameraUiState,
    onApplyAiSettings: () -> Unit,
    onLock180Shutter: () -> Unit,
    onUndoAiSettings: () -> Unit,
    onToggleProTray: () -> Unit,
    onToggleColorTray: () -> Unit,
    onSelectLut: (LutProfile) -> Unit,
    onLutIntensity: (Float) -> Unit,
    onColorContrast: (Float) -> Unit,
    onColorSaturation: (Float) -> Unit,
    onColorWarmth: (Float) -> Unit,
    onColorFade: (Float) -> Unit,
    onResetColor: () -> Unit,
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
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        AnimatedVisibility(visible = state.settingsAppliedBanner != null) {
            Surface(
                color = AuraTokens.DeepGlass,
                shape = CircleShape,
                border = BorderStroke(1.dp, AuraTokens.LevelEmerald.copy(alpha = 0.7f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = state.settingsAppliedBanner.orEmpty(),
                        color = AuraTokens.LevelEmerald,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (state.canUndoAiSettings) {
                        Text(
                            text = "UNDO",
                            color = AuraTokens.AmberHighlight,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.clickable(onClick = onUndoAiSettings)
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = state.isColorTrayExpanded,
            enter = fadeIn() + expandVertically(AuraTokens.expressiveSpring()),
            exit = fadeOut() + shrinkVertically(AuraTokens.expressiveSpring())
        ) {
            LutColorStudioTray(
                state = state,
                onSelectLut = onSelectLut,
                onIntensity = onLutIntensity,
                onContrast = onColorContrast,
                onSaturation = onColorSaturation,
                onWarmth = onColorWarmth,
                onFade = onColorFade,
                onReset = onResetColor
            )
        }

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

        if (state.directorCue != null && !state.isDirectorCardCollapsed) {
            AiSettingsPillStrip(settings = state.directorCue.recommendedSettings, onApply = onApplyAiSettings)
        }

        ZoomControlStrip(
            zoomRatio = state.zoomRatio,
            minZoom = state.minZoomRatio,
            maxZoom = state.maxZoomRatio,
            showSlider = state.showZoomSlider,
            onSelectZoom = onSelectZoom,
            onToggleSlider = onToggleZoomSlider
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val lutActive = state.isColorTrayExpanded || state.colorGrade.isActive
            Surface(
                color = if (state.isColorTrayExpanded) AuraTokens.AmberHighlight else AuraTokens.GlassSurface,
                shape = CircleShape,
                border = BorderStroke(1.dp, if (lutActive) AuraTokens.AmberHighlight else AuraTokens.GlassBorder),
                modifier = Modifier.clip(CircleShape).clickable(onClick = onToggleColorTray)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.ColorLens,
                        contentDescription = "LUT & Color",
                        tint = if (state.isColorTrayExpanded) AuraTokens.Obsidian else AuraTokens.AmberHighlight,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = if (state.colorGrade.lut != LutProfile.NONE) state.colorGrade.lut.brandTag else "LUT",
                        color = if (state.isColorTrayExpanded) AuraTokens.Obsidian else AuraTokens.CrispOffWhite,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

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
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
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
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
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
                        modifier = Modifier.size(48.dp)
                    )
                } else {
                    Icon(Icons.Rounded.PhotoLibrary, "Gallery", tint = AuraTokens.MutedInk, modifier = Modifier.size(20.dp))
                }
            }

            val innerSize by animateDpAsState(
                targetValue = if (state.isRecording) 26.dp else 56.dp,
                animationSpec = AuraTokens.expressiveSpring(),
                label = "shutter_size"
            )
            val innerCorner by animateDpAsState(
                targetValue = if (state.isRecording) 8.dp else 28.dp,
                animationSpec = AuraTokens.expressiveSpring(),
                label = "shutter_corner"
            )
            val innerColor by animateColorAsState(
                targetValue = if (state.mode == CameraMode.VIDEO) AuraTokens.RecordCrimson else AuraTokens.CrispOffWhite,
                label = "shutter_color"
            )

            Box(
                modifier = Modifier
                    .size(72.dp)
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
                color = if (state.isAnalyzing) AuraTokens.CyanAccent else AuraTokens.DeepGlass,
                shape = CircleShape,
                border = BorderStroke(1.5.dp, AuraTokens.CyanAccent),
                modifier = Modifier
                    .height(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onScanScene)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (state.isAnalyzing) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = AuraTokens.Obsidian,
                            modifier = Modifier.size(14.dp)
                        )
                    } else {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = "Scan Scene Now",
                            tint = AuraTokens.CyanAccent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = if (state.isAnalyzing) "..." else "SCAN",
                        color = if (state.isAnalyzing) AuraTokens.Obsidian else AuraTokens.CyanAccent,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }
}

@Composable
private fun LutColorStudioTray(
    state: CameraUiState,
    onSelectLut: (LutProfile) -> Unit,
    onIntensity: (Float) -> Unit,
    onContrast: (Float) -> Unit,
    onSaturation: (Float) -> Unit,
    onWarmth: (Float) -> Unit,
    onFade: (Float) -> Unit,
    onReset: () -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }
    val g = state.colorGrade

    Surface(
        color = AuraTokens.DeepGlass,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, AuraTokens.AmberHighlight.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("FLAGSHIP LUTS", "COLOR GRADE").forEachIndexed { idx, title ->
                        val active = tab == idx
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (active) AuraTokens.AmberHighlight else Color.White.copy(alpha = 0.08f))
                                .clickable { tab = idx }
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = title,
                                color = if (active) AuraTokens.Obsidian else AuraTokens.CrispOffWhite,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Text(
                    text = "RESET",
                    color = AuraTokens.CyanAccent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.clip(CircleShape).clickable(onClick = onReset).padding(horizontal = 6.dp, vertical = 3.dp)
                )
            }

            if (tab == 0) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LutProfile.entries.forEach { lut ->
                        val active = g.lut == lut
                        Surface(
                            color = if (active) AuraTokens.AmberHighlight else Color.White.copy(alpha = 0.08f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { onSelectLut(lut) }
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = lut.brandTag,
                                    color = if (active) AuraTokens.Obsidian else AuraTokens.AmberHighlight,
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = lut.label,
                                    color = if (active) AuraTokens.Obsidian else AuraTokens.CrispOffWhite,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
                if (g.lut != LutProfile.NONE) {
                    ProSliderRow(
                        label = "MIX",
                        valueText = "${(g.intensity * 100).roundToInt()}%",
                        value = g.intensity,
                        range = 0f..1f,
                        onValueChange = onIntensity
                    )
                }
            } else {
                ProSliderRow("CON", String.format(Locale.US, "%+.0f", g.contrast * 100), g.contrast, -0.4f..0.4f, onContrast)
                ProSliderRow("SAT", String.format(Locale.US, "%+.0f", g.saturation * 100), g.saturation, -0.6f..0.6f, onSaturation)
                ProSliderRow("WRM", String.format(Locale.US, "%+.0f", g.warmth * 100), g.warmth, -0.4f..0.4f, onWarmth)
                ProSliderRow("FADE", String.format(Locale.US, "%.0f", g.fade * 100), g.fade, 0f..0.25f, onFade)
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
    var activeTab by remember { mutableIntStateOf(0) }

    Surface(
        color = AuraTokens.DeepGlass,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, AuraTokens.GlassBorder),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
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
                    ProSliderRow("EV", String.format(Locale.US, "%+.1f", state.manualEv), state.manualEv, -2f..2f, onEvChange)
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
                        ProSliderRow("ANG", "${state.shutterAngleDeg.roundToInt()}°", state.shutterAngleDeg, 15f..360f, onShutterAngleChange)
                    } else {
                        ProSliderRow("SS", "1/${state.manualShutterDenom}s", state.manualShutterDenom.toFloat().coerceIn(24f, 2000f), 24f..2000f) {
                            onShutterChange(it.roundToInt())
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Surface(
                            color = AuraTokens.CyanAccent.copy(alpha = 0.16f),
                            shape = CircleShape,
                            border = BorderStroke(1.dp, AuraTokens.CyanAccent.copy(alpha = 0.5f)),
                            modifier = Modifier.clip(CircleShape).clickable(onClick = onLock180)
                        ) {
                            Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.MovieFilter, null, tint = AuraTokens.CyanAccent, modifier = Modifier.size(13.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("LOCK 180° MATCHED", color = AuraTokens.CyanAccent, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                1 -> {
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        WbPreset.entries.forEach { preset ->
                            val active = state.wbPreset == preset
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (active) AuraTokens.AmberHighlight else Color.White.copy(alpha = 0.08f))
                                    .clickable { onWbPresetSelect(preset) }
                                    .padding(horizontal = 9.dp, vertical = 4.dp)
                            ) {
                                Text(preset.label, color = if (active) AuraTokens.Obsidian else AuraTokens.CrispOffWhite, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    ProSliderRow("TEMP", "${state.manualKelvin}K", state.manualKelvin.toFloat(), 2500f..10000f) { onKelvinChange((it / 100f).roundToInt() * 100) }
                    ProSliderRow("TINT", String.format(Locale.US, "%+d", state.manualTint), state.manualTint.toFloat(), -50f..50f) { onTintChange(it.roundToInt()) }
                }
                else -> {
                    ProSliderRow(
                        label = "FOC",
                        valueText = if (state.manualFocusNormalized <= 0.01f) "AUTO" else "${(state.manualFocusNormalized * 100).roundToInt()}%",
                        value = state.manualFocusNormalized,
                        range = 0f..1f,
                        onValueChange = onFocusChange
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("RACK PRESETS", color = AuraTokens.MutedInk, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                Triple(1, "F1", state.rackFocusA),
                                Triple(2, "F2", state.rackFocusB),
                                Triple(3, "F3", state.rackFocusC)
                            ).forEach { (slot, label, savedVal) ->
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(if (savedVal != null) AuraTokens.CyanAccent else Color.White.copy(alpha = 0.08f))
                                            .clickable { if (savedVal != null) onPullRackPreset(slot) else onSaveRackPreset(slot) }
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
                                        Text("↻", color = AuraTokens.MutedInk, fontSize = 12.sp, modifier = Modifier.clickable { onSaveRackPreset(slot) }.padding(horizontal = 2.dp))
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
        Text(label, color = AuraTokens.MutedInk, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(36.dp))
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = AuraTokens.CyanAccent,
                activeTrackColor = AuraTokens.CyanAccent,
                inactiveTrackColor = Color.White.copy(alpha = 0.16f)
            ),
            modifier = Modifier.weight(1f).height(24.dp)
        )
        Text(
            text = valueText,
            color = AuraTokens.CrispOffWhite,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = FontFamily.Monospace,
            modifier = Modifier.width(48.dp).padding(start = 6.dp)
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
                .padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetricTag("EV", settings.ev)
            MetricTag("WB", settings.wb)
            if (settings.recommendedLut.isNotBlank()) {
                MetricTag("LUT", settings.recommendedLut)
            }
            Surface(
                color = AuraTokens.CyanAccent,
                shape = CircleShape,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onApply)
            ) {
                Row(modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Tune, null, tint = AuraTokens.Obsidian, modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("APPLY SAFE AI", color = AuraTokens.Obsidian, fontSize = 9.5.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

@Composable
private fun MetricTag(label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("$label ", color = AuraTokens.MutedInk, fontSize = 9.sp, fontWeight = FontWeight.Medium)
        Text(value, color = AuraTokens.CrispOffWhite, fontSize = 10.sp, fontWeight = FontWeight.Bold)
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
                        .padding(horizontal = 14.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = mode.name,
                        color = if (isSelected) AuraTokens.CrispOffWhite else AuraTokens.MutedInk,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        letterSpacing = 0.8.sp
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
                Text("AURA v3 Cinema Director", color = AuraTokens.CrispOffWhite, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Grant Camera, Microphone, and Media access for live LUTs, Landscape cinema recording, multi-mode AI Coaching, and Blackmagic monitoring tools.",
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
