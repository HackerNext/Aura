package com.aura.director.ui.components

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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aura.director.data.DirectorCue
import com.aura.director.sensor.HorizonState
import com.aura.director.ui.theme.AuraTokens

@Composable
fun RuleOfThirdsOverlay(visible: Boolean) {
    if (!visible) return
    Canvas(modifier = Modifier.fillMaxSize()) {
        val stroke = 1.dp.toPx()
        val color = Color.White.copy(alpha = 0.22f)
        val thirdW = size.width / 3f
        val thirdH = size.height / 3f
        for (i in 1..2) {
            drawLine(color, Offset(thirdW * i, 0f), Offset(thirdW * i, size.height), stroke)
            drawLine(color, Offset(0f, thirdH * i), Offset(size.width, thirdH * i), stroke)
        }
    }
}

@Composable
fun GyroHorizonOverlay(visible: Boolean, horizon: HorizonState) {
    if (!visible) return
    Canvas(modifier = Modifier.fillMaxSize()) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val lineHalf = 54.dp.toPx()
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
            drawLine(
                color = color,
                start = Offset(cx - lineHalf, cy),
                end = Offset(cx - gap, cy),
                strokeWidth = 2.2.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = color,
                start = Offset(cx + gap, cy),
                end = Offset(cx + lineHalf, cy),
                strokeWidth = 2.2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun LiveDirectorHudCard(
    cue: DirectorCue?,
    isAnalyzing: Boolean,
    errorMessage: String?,
    engineLabel: String,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = cue != null || isAnalyzing || errorMessage != null,
        enter = fadeIn() + slideInVertically { -it / 3 },
        exit = fadeOut() + slideOutVertically { -it / 3 },
        modifier = modifier
    ) {
        Surface(
            color = AuraTokens.GlassSurface,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, AuraTokens.GlassBorder),
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(animationSpec = AuraTokens.expressiveSpring())
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = AuraTokens.CyanAccent,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "AURA DIRECTOR",
                            color = AuraTokens.CyanAccent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        )
                    }
                    if (isAnalyzing) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = AuraTokens.CyanAccent,
                            modifier = Modifier.size(14.dp)
                        )
                    } else {
                        Text(
                            text = engineLabel,
                            color = AuraTokens.MutedInk,
                            fontSize = 10.sp
                        )
                    }
                }

                if (errorMessage != null) {
                    Text(
                        text = errorMessage,
                        color = AuraTokens.AmberHighlight,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                }

                AnimatedContent(
                    targetState = cue,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "director_cue_transition"
                ) { activeCue ->
                    if (activeCue != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            HudCueRow(
                                icon = Icons.Rounded.Explore,
                                tint = AuraTokens.CyanAccent,
                                text = activeCue.angleAction
                            )
                            HudCueRow(
                                icon = Icons.Rounded.CropFree,
                                tint = AuraTokens.CrispOffWhite,
                                text = activeCue.compositionNote
                            )
                            HudCueRow(
                                icon = Icons.Rounded.WbSunny,
                                tint = AuraTokens.AmberHighlight,
                                text = activeCue.lightingNote
                            )
                            if (activeCue.recommendedSettings.videoMotion.isNotBlank()) {
                                Text(
                                    text = "MOTION • ${activeCue.recommendedSettings.videoMotion}",
                                    color = AuraTokens.LevelEmerald,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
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
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(15.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            color = AuraTokens.CrispOffWhite,
            fontSize = 12.5.sp,
            lineHeight = 17.sp
        )
    }
}
