package com.aura.director.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.aura.director.data.AnamorphicRatio
import com.aura.director.data.AntibandingMode
import com.aura.director.data.AspectGuide
import com.aura.director.data.CameraUiState
import com.aura.director.data.CinemaSlate
import com.aura.director.data.FocusPeakingColor
import com.aura.director.data.MediaClipItem
import com.aura.director.data.ShutterUnit
import com.aura.director.data.StabilizationMode
import com.aura.director.data.VideoBitrateOption
import com.aura.director.data.VideoCodecProfile
import com.aura.director.data.VideoResolution
import com.aura.director.ui.theme.AuraTokens
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonitoringToolsSheet(
    state: CameraUiState,
    onToggleZebras: () -> Unit,
    onZebraThreshold: (Int) -> Unit,
    onTogglePeaking: () -> Unit,
    onPeakingColor: (FocusPeakingColor) -> Unit,
    onToggleFalseColor: () -> Unit,
    onToggleHistogram: () -> Unit,
    onToggleAudioMeter: () -> Unit,
    onToggleGrid: () -> Unit,
    onToggleCrosshair: () -> Unit,
    onToggleSafeArea: () -> Unit,
    onToggleHorizon: () -> Unit,
    onAspectGuide: (AspectGuide) -> Unit,
    onGuideOpacity: (Float) -> Unit,
    onAnamorphic: (AnamorphicRatio) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color(0xFF10141C)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Cinema Monitoring Tools", color = AuraTokens.CrispOffWhite, fontSize = 18.sp, fontWeight = FontWeight.Bold)

            ToggleRow("Zebra Stripes (${state.zebraThreshold}%)", state.showZebras, onToggleZebras)
            if (state.showZebras) {
                ChipRow(listOf(75, 85, 90, 95, 100), state.zebraThreshold, { "$it%" }, onZebraThreshold)
            }

            ToggleRow("Focus Peaking (Edge Assist)", state.showFocusPeaking, onTogglePeaking)
            if (state.showFocusPeaking) {
                ChipRow(FocusPeakingColor.entries, state.focusPeakingColor, { it.label }, onPeakingColor)
            }

            ToggleRow("False Color (IRE Exposure Map)", state.showFalseColor, onToggleFalseColor)
            ToggleRow("Live RGB Histogram (in Top Drawer)", state.showHistogram, onToggleHistogram)
            ToggleRow("Live Audio VU Meter (in Top Drawer)", state.showAudioMeter, onToggleAudioMeter)
            ToggleRow("Rule of Thirds Grid", state.showGrid, onToggleGrid)
            ToggleRow("Center Crosshair", state.showCenterCrosshair, onToggleCrosshair)
            ToggleRow("Safe Area Guide (90%)", state.showSafeArea, onToggleSafeArea)
            ToggleRow("Gyroscope Horizon Level", state.showHorizon, onToggleHorizon)

            Text("Frame Guides (Aspect Ratio)", color = AuraTokens.CyanAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            ChipRow(AspectGuide.entries, state.aspectGuide, { it.label }, onAspectGuide)
            if (state.aspectGuide != AspectGuide.OFF) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Matte Opacity", color = AuraTokens.MutedInk, fontSize = 12.sp, modifier = Modifier.width(96.dp))
                    Slider(value = state.guideOpacity, onValueChange = onGuideOpacity, valueRange = 0.25f..0.95f, modifier = Modifier.weight(1f))
                }
            }

            Text("Anamorphic De-Squeeze Preview", color = AuraTokens.CyanAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            ChipRow(AnamorphicRatio.entries, state.anamorphicRatio, { it.label }, onAnamorphic)

            Spacer(Modifier.height(22.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CinemaSettingsSheet(
    state: CameraUiState,
    initialKey: String,
    initialModel: String,
    onSelectResolution: (VideoResolution) -> Unit,
    onSelectFps: (Int) -> Unit,
    onSelectCodec: (VideoCodecProfile) -> Unit,
    onSelectBitrate: (VideoBitrateOption) -> Unit,
    onSelectShutterUnit: (ShutterUnit) -> Unit,
    onSelectStabilization: (StabilizationMode) -> Unit,
    onSelectAntibanding: (AntibandingMode) -> Unit,
    onRackDuration: (Long) -> Unit,
    onToggleLockWb: () -> Unit,
    onToggleAudio: () -> Unit,
    onToggleVolumeTrigger: () -> Unit,
    onSaveApi: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var keyInput by remember { mutableStateOf(initialKey) }
    var modelInput by remember { mutableStateOf(initialModel) }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color(0xFF10141C)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Cinema, Codec & AI Settings", color = AuraTokens.CrispOffWhite, fontSize = 18.sp, fontWeight = FontWeight.Bold)

            Text("Video Resolution", color = AuraTokens.CyanAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            ChipRow(VideoResolution.entries, state.resolution, { it.label }, onSelectResolution)

            Text("Frame Rate (FPS)", color = AuraTokens.CyanAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            ChipRow(listOf(24, 25, 30, 60), state.targetFps, { "$it fps" }, onSelectFps)

            Text("Video Codec / Dynamic Range", color = AuraTokens.CyanAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            ChipRow(VideoCodecProfile.entries, state.codecProfile, { it.label }, onSelectCodec)

            Text("Target Video Bitrate", color = AuraTokens.CyanAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            ChipRow(VideoBitrateOption.entries, state.bitrateOption, { it.label }, onSelectBitrate)

            Text("Shutter Measurement", color = AuraTokens.CyanAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            ChipRow(ShutterUnit.entries, state.shutterUnit, { it.label }, onSelectShutterUnit)

            Text("Video Stabilization", color = AuraTokens.CyanAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            ChipRow(StabilizationMode.entries, state.stabilization, { it.label }, onSelectStabilization)

            Text("Flicker-Free Antibanding", color = AuraTokens.CyanAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            ChipRow(AntibandingMode.entries, state.antibanding, { it.label }, onSelectAntibanding)

            Text("Rack Focus Transition Speed", color = AuraTokens.CyanAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            ChipRow(listOf(800L, 1500L, 3000L), state.rackFocusDurationMs, { "${it / 1000f}s" }, onRackDuration)

            ToggleRow("Lock White Balance on Record", state.lockWbOnRecord, onToggleLockWb)
            ToggleRow("Record Audio (Microphone)", state.recordAudioEnabled, onToggleAudio)
            ToggleRow("Volume Buttons Trigger Record/Shutter", state.volumeTriggersRecord, onToggleVolumeTrigger)

            Text("AI Cinematographer API (Encrypted)", color = AuraTokens.CyanAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            OutlinedTextField(
                value = keyInput,
                onValueChange = { keyInput = it },
                label = { Text("Gemini API Key") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = modelInput,
                onValueChange = { modelInput = it },
                label = { Text("Gemini Model ID") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    onSaveApi(keyInput, modelInput)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = AuraTokens.CyanAccent, contentColor = AuraTokens.Obsidian),
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Save Settings", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(22.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CinemaSlateSheet(
    slate: CinemaSlate,
    onUpdate: (CinemaSlate) -> Unit,
    onDismiss: () -> Unit
) {
    var prod by remember { mutableStateOf(slate.production) }
    var scene by remember { mutableStateOf(slate.scene) }
    var reelText by remember { mutableStateOf(slate.reel.toString()) }
    var takeText by remember { mutableStateOf(slate.take.toString()) }
    var director by remember { mutableStateOf(slate.director) }
    var interior by remember { mutableStateOf(slate.interior) }
    var dayTime by remember { mutableStateOf(slate.dayTime) }
    var goodTake by remember { mutableStateOf(slate.goodTake) }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color(0xFF10141C)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Cinema Slate & Clip Metadata", color = AuraTokens.CrispOffWhite, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("Filename prefix: ${slate.filePrefix()}", color = AuraTokens.CyanAccent, fontSize = 11.5.sp, fontFamily = FontFamily.Monospace)

            OutlinedTextField(value = prod, onValueChange = { prod = it }, label = { Text("Production Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = reelText, onValueChange = { reelText = it.filter(Char::isDigit) }, label = { Text("Reel") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = scene, onValueChange = { scene = it }, label = { Text("Scene") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = takeText, onValueChange = { takeText = it.filter(Char::isDigit) }, label = { Text("Take") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            OutlinedTextField(value = director, onValueChange = { director = it }, label = { Text("Director / Operator") }, singleLine = true, modifier = Modifier.fillMaxWidth())

            ToggleRow(if (interior) "Location: INTERIOR (INT)" else "Location: EXTERIOR (EXT)", interior) { interior = !interior }
            ToggleRow(if (dayTime) "Time: DAY" else "Time: NIGHT", dayTime) { dayTime = !dayTime }
            ToggleRow("Mark Last Clip as Good Take", goodTake) { goodTake = !goodTake }

            Button(
                onClick = {
                    onUpdate(
                        slate.copy(
                            production = prod.ifBlank { "AURA_PROD" },
                            reel = reelText.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                            scene = scene.ifBlank { "01" },
                            take = takeText.toIntOrNull()?.coerceAtLeast(1) ?: 1,
                            director = director,
                            interior = interior,
                            dayTime = dayTime,
                            goodTake = goodTake
                        )
                    )
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = AuraTokens.CyanAccent, contentColor = AuraTokens.Obsidian),
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Apply Slate", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaClipsSheet(
    clips: List<MediaClipItem>,
    onOpenClip: (MediaClipItem) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color(0xFF10141C)) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Media Clips (${clips.size})", color = AuraTokens.CrispOffWhite, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            if (clips.isEmpty()) {
                Text("No captured photos or video clips yet.", color = AuraTokens.MutedInk, fontSize = 13.sp)
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(clips) { clip ->
                        Surface(
                            color = AuraTokens.GlassSurface,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, AuraTokens.GlassBorder),
                            modifier = Modifier.fillMaxWidth().clickable { onOpenClip(clip) }
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)).background(Color.Black),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AsyncImage(
                                        model = clip.uri,
                                        contentDescription = clip.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(56.dp)
                                    )
                                    if (clip.isVideo) {
                                        Icon(Icons.Rounded.PlayArrow, null, tint = Color.White, modifier = Modifier.size(22.dp))
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(clip.name, color = AuraTokens.CrispOffWhite, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    val mb = clip.sizeBytes / (1024f * 1024f)
                                    val meta = if (clip.isVideo) {
                                        val s = clip.durationMs / 1000L
                                        String.format(Locale.US, "VIDEO • %02d:%02d • %.1f MB", s / 60, s % 60, mb)
                                    } else {
                                        String.format(Locale.US, "PHOTO • %.1f MB", mb)
                                    }
                                    Text(meta, color = AuraTokens.MutedInk, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}

@Composable
private fun ToggleRow(title: String, checked: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, color = AuraTokens.CrispOffWhite, fontSize = 13.sp)
        Switch(checked = checked, onCheckedChange = { onToggle() })
    }
}

@Composable
private fun <T> ChipRow(
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        options.forEach { item ->
            val active = item == selected
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (active) AuraTokens.CyanAccent else Color.White.copy(alpha = 0.08f))
                    .clickable { onSelect(item) }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = labelOf(item),
                    color = if (active) AuraTokens.Obsidian else AuraTokens.CrispOffWhite,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
