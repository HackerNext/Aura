package com.aura.director.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.director.data.AspectGuide
import com.aura.director.data.CoachFocusMode
import com.aura.director.data.DirectorCue
import com.aura.director.data.HistogramData
import com.aura.director.sensor.HorizonState
import com.aura.director.ui.theme.AuraTokens

@Composable
fun AssistPixelOverlay(bitmap: Bitmap?) {
    if (bitmap == null) return
    Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize()
    )
}

@Composable
fun AspectRatioFrameGuideOverlay(guide: AspectGuide, opacity: Float) {
    val targetRatio = guide.ratio ?: return
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val screenRatio = w / h
        val matte = Color.Black.copy(alpha = opacity.coerceIn(0.15f, 0.95f))
        val border = Color.White.copy(alpha = 0.55f)

        if (targetRatio > screenRatio) {
            val boxH = w / targetRatio
            val barH = ((h - boxH) / 2f).coerceAtLeast(0f)
            drawRect(matte, Offset.Zero, Size(w, barH))
            drawRect(matte, Offset(0f, h - barH), Size(w, barH))
            drawLine(border, Offset(0f, barH), Offset(w, barH), 1.dp.toPx())
            drawLine(border, Offset(0f, h - barH), Offset(w, h - barH), 1.dp.toPx())
        } else {
            val boxW = h * targetRatio
            val barW = ((w - boxW) / 2f).coerceAtLeast(0f)
            drawRect(matte, Offset.Zero, Size(barW, h))
            drawRect(matte, Offset(w - barW, 0f), Size(barW, h))
            drawLine(border, Offset(barW, 0f), Offset(barW, h), 1.dp.toPx())
            drawLine(border, Offset(w - barW, 0f), Offset(w - barW, h), 1.dp.toPx())
        }
    }
}

@Composable
fun CinemaScreenGuidesOverlay(
    showGrid: Boolean,
    showCrosshair: Boolean,
    showSafeArea: Boolean
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val stroke = 1.dp.toPx()
        if (showGrid) {
            val color = Color.White.copy(alpha = 0.22f)
            val thirdW = size.width / 3f
            val thirdH = size.height / 3f
            for (i in 1..2) {
                drawLine(color, Offset(thirdW * i, 0f), Offset(thirdW * i, size.height), stroke)
                drawLine(color, Offset(0f, thirdH * i), Offset(size.width, thirdH * i), stroke)
            }
        }
        if (showSafeArea) {
            val insetX = size.width * 0.05f
            val insetY = size.height * 0.05f
            drawRect(
                color = Color.White.copy(alpha = 0.30f),
                topLeft = Offset(insetX, insetY),
                size = Size(size.width - insetX * 2, size.height - insetY * 2),
                style = Stroke(width = 1.dp.toPx())
            )
        }
        if (showCrosshair) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val arm = 12.dp.toPx()
            val cColor = Color.White.copy(alpha = 0.65f)
            drawLine(cColor, Offset(cx - arm, cy), Offset(cx + arm, cy), 1.5.dp.toPx())
            drawLine(cColor, Offset(cx, cy - arm), Offset(cx, cy + arm), 1.5.dp.toPx())
        }
    }
}

@Composable
fun TapFocusReticleOverlay(point: Pair<Float, Float>?, isLocked: Boolean) {
    if (point == null) return
    val color = if (isLocked) AuraTokens.AmberHighlight else AuraTokens.CyanAccent
    Canvas(modifier = Modifier.fillMaxSize()) {
        val center = Offset(point.first, point.second)
        val half = 30.dp.toPx()
        drawRect(
            color = color,
            topLeft = Offset(center.x - half, center.y - half),
            size = Size(half * 2, half * 2),
            style = Stroke(width = 2.dp.toPx())
        )
        drawCircle(color = color, radius = 3.dp.toPx(), center = center)
    }
}

@Composable
fun GyroHorizonOverlay(visible: Boolean, horizon: HorizonState) {
    if (!visible) return
    Canvas(modifier = Modifier.fillMaxSize()) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val lineHalf = 52.dp.toPx()
        val gap = 14.dp.toPx()
        val color = if (horizon.isLevel) AuraTokens.LevelEmerald else Color.White.copy(alpha = 0.72f)

        drawLine(
            color = Color.White.copy(alpha = 0.35f),
            start = Offset(cx - lineHalf - 16.dp.toPx(), cy),
            end = Offset(cx - lineHalf - 4.dp.toPx(), cy),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color.White.copy(alpha = 0.35f),
            start = Offset(cx + lineHalf + 4.dp.toPx(), cy),
            end = Offset(cx + lineHalf + 16.dp.toPx(), cy),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )

        rotate(degrees = -horizon.rollDegrees, pivot = Offset(cx, cy)) {
            drawLine(color, Offset(cx - lineHalf, cy), Offset(cx - gap, cy), 2.2.dp.toPx(), StrokeCap.Round)
            drawLine(color, Offset(cx + gap, cy), Offset(cx + lineHalf, cy), 2.2.dp.toPx(), StrokeCap.Round)
        }
    }
}

@Composable
fun LiveHistogramWidget(
    data: HistogramData,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    modifier: Modifier = Modifier
) {
    val width = if (expanded) 172.dp else 90.dp
    val height = if (expanded) 68.dp else 36.dp
    Surface(
        color = AuraTokens.DeepGlass,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            1.dp,
            if (data.isHighlightClipped) AuraTokens.RecordCrimson else AuraTokens.GlassBorder
        ),
        modifier = modifier
            .size(width, height)
            .clickable(onClick = onToggleExpand)
    ) {
        Box(modifier = Modifier.fillMaxSize().padding(4.dp)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                fun drawCurve(bins: FloatArray, color: Color) {
                    if (bins.isEmpty()) return
                    val stepX = size.width / (bins.size - 1).coerceAtLeast(1)
                    val path = Path().apply {
                        moveTo(0f, size.height)
                        bins.forEachIndexed { idx, v ->
                            lineTo(idx * stepX, size.height * (1f - v.coerceIn(0f, 1f)))
                        }
                        lineTo(size.width, size.height)
                        close()
                    }
                    drawPath(path, color.copy(alpha = 0.28f))
                    drawPath(path, color.copy(alpha = 0.85f), style = Stroke(width = 1.2.dp.toPx()))
                }
                drawCurve(data.red, Color(0xFFFF5A5F))
                drawCurve(data.green, Color(0xFF4CE08A))
                drawCurve(data.blue, Color(0xFF4CA8FF))
            }
            if (data.isHighlightClipped) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(6.dp)
                        .background(AuraTokens.RecordCrimson, CircleShape)
                )
            }
        }
    }
}

@Composable
fun LiveAudioVuMeter(levelDb: Float, modifier: Modifier = Modifier) {
    val norm = ((levelDb + 48f) / 48f).coerceIn(0f, 1f)
    Surface(
        color = AuraTokens.DeepGlass,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, AuraTokens.GlassBorder),
        modifier = modifier.width(90.dp).height(36.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 3.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("AUDIO", color = AuraTokens.MutedInk, fontSize = 7.5.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = "${levelDb.toInt()} dB",
                    color = if (levelDb > -6f) AuraTokens.RecordCrimson else AuraTokens.CrispOffWhite,
                    fontSize = 7.5.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
            repeat(2) {
                Canvas(modifier = Modifier.fillMaxWidth().height(4.dp)) {
                    val segs = 14
                    val gap = 2.dp.toPx()
                    val segW = (size.width - gap * (segs - 1)) / segs
                    val activeCount = (norm * segs).toInt()
                    for (i in 0 until segs) {
                        val segColor = when {
                            i >= 12 -> AuraTokens.RecordCrimson
                            i >= 9 -> AuraTokens.AmberHighlight
                            else -> AuraTokens.LevelEmerald
                        }
                        drawRect(
                            color = if (i < activeCount) segColor else Color.White.copy(alpha = 0.14f),
                            topLeft = Offset(i * (segW + gap), 0f),
                            size = Size(segW, size.height)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FalseColorLegendBar(modifier: Modifier = Modifier) {
    Surface(
        color = AuraTokens.DeepGlass,
        shape = CircleShape,
        border = BorderStroke(1.dp, AuraTokens.GlassBorder),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendDot(Color(0xFF762ABC), "<8")
            LegendDot(Color(0xFF2666EB), "SHD")
            LegendDot(Color(0xFF30D158), "42")
            LegendDot(Color(0xFFFF84BA), "SKIN")
            LegendDot(Color(0xFFFFD60A), "HI")
            LegendDot(Color(0xFFFF2D37), "CLIP")
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Box(modifier = Modifier.size(7.dp).background(color, CircleShape))
        Text(label, color = AuraTokens.CrispOffWhite, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun LiveDirectorHudCard(
    cue: DirectorCue?,
    coachMode: CoachFocusMode,
    isAutoCoach: Boolean,
    isSceneStableLock: Boolean,
    isAnalyzing: Boolean,
    isCollapsed: Boolean,
    errorMessage: String?,
    onSelectCoachMode: (CoachFocusMode) -> Unit,
    onToggleCollapse: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = cue != null || isAnalyzing || errorMessage != null || isAutoCoach,
        enter = fadeIn() + slideInVertically { -it / 3 },
        exit = fadeOut() + slideOutVertically { -it / 3 },
        modifier = modifier
    ) {
        Surface(
            color = AuraTokens.GlassSurface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(
                1.dp,
                if (isSceneStableLock) AuraTokens.LevelEmerald.copy(alpha = 0.55f) else AuraTokens.GlassBorder
            ),
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(animationSpec = AuraTokens.expressiveSpring())
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f).clickable(onClick = onToggleCollapse)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = if (isSceneStableLock) AuraTokens.LevelEmerald else AuraTokens.CyanAccent,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = if (isSceneStableLock) "LOCKED • ${coachMode.label}" else coachMode.badge,
                            color = if (isSceneStableLock) AuraTokens.LevelEmerald else AuraTokens.CyanAccent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                        if (isCollapsed && cue != null) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = cue.angleAction,
                                color = AuraTokens.CrispOffWhite,
                                fontSize = 10.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (isAnalyzing) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = AuraTokens.CyanAccent,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        Icon(
                            imageVector = if (isCollapsed) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowUp,
                            contentDescription = "Collapse Director",
                            tint = AuraTokens.MutedInk,
                            modifier = Modifier.size(18.dp).clickable(onClick = onToggleCollapse)
                        )
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss",
                            tint = AuraTokens.MutedInk,
                            modifier = Modifier.size(16.dp).clickable(onClick = onDismiss)
                        )
                    }
                }

                if (!isCollapsed) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        CoachFocusMode.entries.forEach { m ->
                            val active = m == coachMode
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (active) AuraTokens.CyanAccent else Color.White.copy(alpha = 0.08f))
                                    .clickable { onSelectCoachMode(m) }
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = m.label,
                                    color = if (active) AuraTokens.Obsidian else AuraTokens.CrispOffWhite,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    if (errorMessage != null) {
                        Text(errorMessage, color = AuraTokens.AmberHighlight, fontSize = 11.sp, lineHeight = 14.sp)
                    }

                    AnimatedContent(
                        targetState = cue,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "director_cue_transition"
                    ) { activeCue ->
                        if (activeCue != null) {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                HudCueRow(Icons.Rounded.Explore, AuraTokens.CyanAccent, activeCue.angleAction)
                                HudCueRow(Icons.Rounded.CropFree, AuraTokens.CrispOffWhite, activeCue.compositionNote)
                                HudCueRow(Icons.Rounded.WbSunny, AuraTokens.AmberHighlight, activeCue.lightingNote)
                                val extra = buildList {
                                    if (activeCue.recommendedSettings.videoMotion.isNotBlank()) {
                                        add("MOTION • ${activeCue.recommendedSettings.videoMotion}")
                                    }
                                    if (activeCue.recommendedSettings.recommendedLut.isNotBlank()) {
                                        add("LUT • ${activeCue.recommendedSettings.recommendedLut}")
                                    }
                                }.joinToString("  |  ")
                                if (extra.isNotBlank()) {
                                    Text(extra, color = AuraTokens.LevelEmerald, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        } else if (isAnalyzing) {
                            Text("Analyzing frame in ${coachMode.badge} mode...", color = AuraTokens.MutedInk, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HudCueRow(icon: ImageVector, tint: Color, text: String) {
    if (text.isBlank()) return
    Row(verticalAlignment = Alignment.Top) {
        Icon(icon, null, tint = tint, modifier = Modifier.padding(top = 2.dp).size(12.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, color = AuraTokens.CrispOffWhite, fontSize = 11.sp, lineHeight = 14.5.sp)
    }
}
