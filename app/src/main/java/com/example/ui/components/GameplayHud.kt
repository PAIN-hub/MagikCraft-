package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Cyclone
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardDoubleArrowUp
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ViewModule
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.model.CinematicKind
import com.example.game.model.DuelPhase
import com.example.game.model.GameMode
import com.example.game.model.HudSnapshot
import com.example.game.model.SandboxSpell
import com.example.ui.theme.ArcaneGold
import com.example.ui.theme.ArcaneGoldBright
import com.example.ui.theme.HudBorderGold
import com.example.ui.theme.HudGlassDark
import com.example.ui.theme.HudGlassElevated
import com.example.ui.theme.HudTextLight
import com.example.ui.theme.HudTextMuted
import com.example.ui.theme.SpellCleaveColor
import com.example.ui.theme.SpellExplosionColor
import com.example.ui.theme.SpellFireColor
import com.example.ui.theme.SpellFrostColor
import com.example.ui.theme.SpellLightningColor
import com.example.ui.theme.SpellSingularityColor
import com.example.ui.theme.SpellTimeColor
import com.example.ui.theme.SpellWallColor
import com.example.ui.theme.SpellWardColor
import com.example.ui.theme.SpellWindColor
import kotlin.math.min
import kotlin.math.sqrt

@Composable
fun GameplayHud(
    hud: HudSnapshot,
    onMove: (Float, Float) -> Unit,
    onLookDrag: (Float, Float) -> Unit,
    onJumpDown: () -> Unit,
    onJumpUp: () -> Unit,
    onDash: () -> Unit,
    onCastDown: () -> Unit,
    onCastUp: () -> Unit,
    onSelectSpell: (SandboxSpell) -> Unit,
    onDuelWard: () -> Unit,
    onDuelWall: () -> Unit,
    onDuelBlast: () -> Unit,
    onDuelFrostHeld: (Boolean) -> Unit,
    onCleaveLineCommitted: (Float, Float, Float, Float) -> Unit,
    onCancelCleaveFreeze: () -> Unit,
    onResetMeadow: () -> Unit,
    onOpenGuide: () -> Unit,
    onOpenPause: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        // 1. Full-screen elemental vignettes & impact flashes (non-interactive)
        ScreenVignetteLayer(hud)

        // 2. Right-side invisible touch-look drag pad (sits beneath right HUD buttons)
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxWidth(0.58f)
                .fillMaxHeight()
                .testTag("look_touch_pad")
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var prev = down.position
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            val delta = change.position - prev
                            prev = change.position
                            if (delta.x != 0f || delta.y != 0f) {
                                onLookDrag(delta.x, delta.y)
                            }
                        }
                    }
                }
        )

        // 3. Center Crosshair & Hit Marker
        CenterCrosshair(
            hud = hud,
            modifier = Modifier.align(Alignment.Center)
        )

        // 4. Center Round Banner & Combat Callout (INTERRUPTED!, REFLECTED!, VERTICAL DASH)
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(bottom = 110.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (hud.bannerText.isNotEmpty() && hud.duelPhase != DuelPhase.MATCH_OVER) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(HudGlassElevated)
                        .border(1.5.dp, ArcaneGold, RoundedCornerShape(14.dp))
                        .padding(horizontal = 24.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = hud.bannerText,
                        style = MaterialTheme.typography.displaySmall,
                        color = ArcaneGoldBright
                    )
                }
            }
            if (hud.calloutAlpha > 0.04f && hud.calloutText.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = hud.calloutText,
                    style = MaterialTheme.typography.titleMedium,
                    color = ArcaneGoldBright.copy(alpha = hud.calloutAlpha.coerceIn(0f, 1f)),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(HudGlassDark.copy(alpha = hud.calloutAlpha * 0.72f))
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                )
            }
        }

        // 5. Safe-area padded HUD controls
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            // Top Bar
            TopHudBar(
                hud = hud,
                onResetMeadow = onResetMeadow,
                onOpenGuide = onOpenGuide,
                onOpenPause = onOpenPause,
                modifier = Modifier.align(Alignment.TopCenter)
            )

            // Bottom-Left: Virtual Movement Joystick + Jump & Dash pills
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(bottom = if (hud.mode == GameMode.SANDBOX) 58.dp else 8.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                VirtualJoystick(
                    onMove = onMove,
                    modifier = Modifier.testTag("movement_joystick")
                )

                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Holdable Jump Button (Hold Jump + tap Dash = Vertical Dash!)
                    HoldActionButton(
                        label = "Jump",
                        icon = Icons.Default.KeyboardDoubleArrowUp,
                        accent = SpellWindColor,
                        size = 50.dp,
                        cooldownRatio = 0f,
                        contentDesc = stringResource(R.string.cd_jump),
                        testTag = "jump_button",
                        onPressDown = onJumpDown,
                        onPressUp = onJumpUp
                    )
                    // Dash Button
                    TapActionButton(
                        label = "Dash",
                        icon = Icons.Default.Air,
                        accent = ArcaneGoldBright,
                        size = 50.dp,
                        cooldownRatio = hud.dashCooldownRatio,
                        contentDesc = stringResource(R.string.cd_dash),
                        testTag = "dash_button",
                        onTap = onDash
                    )
                }
            }

            // Bottom-Right: Cast Orb + Duel Tactical Cluster
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(bottom = if (hud.mode == GameMode.SANDBOX) 58.dp else 6.dp)
            ) {
                if (hud.mode == GameMode.DUEL) {
                    DuelActionCluster(
                        hud = hud,
                        onCastDown = onCastDown,
                        onCastUp = onCastUp,
                        onLookDrag = onLookDrag,
                        onWard = onDuelWard,
                        onWall = onDuelWall,
                        onBlast = onDuelBlast,
                        onFrostHeld = onDuelFrostHeld
                    )
                } else {
                    CastOrbButton(
                        hud = hud,
                        onCastDown = onCastDown,
                        onCastUp = onCastUp,
                        onLookDrag = onLookDrag
                    )
                }
            }

            // Sandbox 9-Spell Bottom Hotbar
            if (hud.mode == GameMode.SANDBOX) {
                SandboxSpellHotbar(
                    selected = hud.selectedSpell,
                    onSelect = onSelectSpell,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }

        // 6. Interactive Spatial Cleave Freeze-Frame Drag-to-Slice Canvas
        if (hud.isCleaveFreeze) {
            CleaveDragOverlay(
                onLineCommitted = onCleaveLineCommitted,
                onCancel = onCancelCleaveFreeze
            )
        }

        // 7. Cinematic Widescreen Letterbox Bars, Spell Tier Chant & Blinding Impact Flash
        CinematicLetterboxAndFlash(hud = hud)
    }
}

@Composable
private fun CinematicLetterboxAndFlash(hud: HudSnapshot) {
    // Blinding solar-white impact flash on mega release
    if (hud.impactFlashAlpha > 0.01f) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFFFF8E8).copy(alpha = (hud.impactFlashAlpha * 0.88f).coerceIn(0f, 0.9f)))
        )
    }

    if (hud.cinematicIntensity > 0.02f) {
        val barHeight = (36f * hud.cinematicIntensity).dp
        val accent = when (hud.cinematicKind) {
            CinematicKind.EXPLOSION_CHARGE -> SpellFireColor
            CinematicKind.CLEAVE_FREEZE -> SpellCleaveColor
            CinematicKind.SINGULARITY_HOLD -> SpellSingularityColor
            CinematicKind.NONE -> ArcaneGoldBright
        }

        Box(modifier = Modifier.fillMaxSize()) {
            // Top widescreen cinema bar + gold hairline
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(barHeight)
                    .background(Color(0xE8090B0A))
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(1.5.dp)
                        .background(accent.copy(alpha = 0.78f * hud.cinematicIntensity))
                )
            }

            // Bottom widescreen cinema bar + gold hairline
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(barHeight)
                    .background(Color(0xE8090B0A))
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(1.5.dp)
                        .background(accent.copy(alpha = 0.78f * hud.cinematicIntensity))
                )
            }

            // Centered Engraved Spell Incantation Title & Tier Pips
            if (hud.cinematicTitle.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = barHeight + 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(HudGlassElevated)
                            .border(1.2.dp, accent.copy(alpha = 0.85f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 18.dp, vertical = 6.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = hud.cinematicTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = accent
                            )
                            if (hud.cinematicSubtitle.isNotEmpty()) {
                                Text(
                                    text = hud.cinematicSubtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = HudTextLight
                                )
                            }
                            if (hud.cinematicKind == CinematicKind.EXPLOSION_CHARGE) {
                                Spacer(Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    for (tier in 1..5) {
                                        val lit = tier <= hud.explosionRingsCount
                                        Box(
                                            modifier = Modifier
                                                .size(if (lit) 10.dp else 8.dp)
                                                .clip(CircleShape)
                                                .background(if (lit) ArcaneGoldBright else Color.White.copy(alpha = 0.2f))
                                                .border(1.dp, SpellFireColor, CircleShape)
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
private fun CleaveDragOverlay(
    onLineCommitted: (Float, Float, Float, Float) -> Unit,
    onCancel: () -> Unit
) {
    var startPt by remember { mutableStateOf<Offset?>(null) }
    var endPt by remember { mutableStateOf<Offset?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("cleave_drag_canvas")
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = true)
                    down.consume()
                    startPt = down.position
                    endPt = down.position
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        endPt = change.position
                        change.consume()
                    }
                    val s = startPt
                    val e = endPt
                    startPt = null
                    endPt = null
                    if (s != null && e != null && size.width > 0 && size.height > 0) {
                        val nx1 = (s.x / size.width) * 2f - 1f
                        val ny1 = (s.y / size.height) * 2f - 1f
                        val nx2 = (e.x / size.width) * 2f - 1f
                        val ny2 = (e.y / size.height) * 2f - 1f
                        onLineCommitted(nx1, ny1, nx2, ny2)
                    }
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Subtle crystalline spatial-freeze vignette
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, Color(0x558AD8FF)),
                    center = center,
                    radius = size.maxDimension * 0.62f
                )
            )
            val s = startPt
            val e = endPt
            if (s != null && e != null) {
                // Outer luminous golden-white glow aura
                drawLine(
                    color = SpellCleaveColor.copy(alpha = 0.45f),
                    start = s,
                    end = e,
                    strokeWidth = 14.dp.toPx(),
                    cap = StrokeCap.Round
                )
                // Inner razor-sharp blade core
                drawLine(
                    color = Color.White,
                    start = s,
                    end = e,
                    strokeWidth = 3.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawCircle(color = Color.White, radius = 6.dp.toPx(), center = s)
                drawCircle(color = SpellCleaveColor, radius = 9.dp.toPx(), center = e)
            }
        }

        // Cancel Freeze Pill (bottom-right above letterbox)
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(end = 18.dp, bottom = 46.dp)
                .height(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(HudGlassElevated)
                .border(1.dp, SpellCleaveColor, RoundedCornerShape(14.dp))
                .clickable(onClick = onCancel)
                .padding(horizontal = 16.dp)
                .testTag("cancel_cleave_button"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.btn_cancel_cleave),
                style = MaterialTheme.typography.labelLarge,
                color = HudTextLight
            )
        }
    }
}

@Composable
private fun ScreenVignetteLayer(hud: HudSnapshot) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        if (hud.hitFlashAlpha > 0.02f) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, SpellExplosionColor.copy(alpha = hud.hitFlashAlpha * 0.55f)),
                    center = center,
                    radius = size.maxDimension * 0.65f
                )
            )
        }
        if (hud.parryFlashAlpha > 0.02f) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, SpellWardColor.copy(alpha = hud.parryFlashAlpha * 0.45f)),
                    center = center,
                    radius = size.maxDimension * 0.6f
                )
            )
        }
        if (hud.isFrostChilled) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, SpellFrostColor.copy(alpha = 0.28f)),
                    center = center,
                    radius = size.maxDimension * 0.62f
                )
            )
        }
        if (hud.isTimeRewinding) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, SpellTimeColor.copy(alpha = 0.24f)),
                    center = center,
                    radius = size.maxDimension * 0.68f
                )
            )
        }
    }
}

@Composable
private fun CenterCrosshair(hud: HudSnapshot, modifier: Modifier = Modifier) {
    val accent = if (hud.mode == GameMode.SANDBOX) {
        hud.selectedSpell.accentColor
    } else if (hud.chargeRatio > 0.05f) {
        SpellFireColor
    } else {
        ArcaneGoldBright
    }

    Box(modifier = modifier.size(44.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension * 0.34f
            // Subtle outer ring
            drawCircle(
                color = Color.White.copy(alpha = 0.55f),
                radius = r,
                style = Stroke(width = 1.5.dp.toPx())
            )
            // Charge arc progress
            if (hud.chargeRatio > 0.02f) {
                drawArc(
                    color = accent,
                    startAngle = -90f,
                    sweepAngle = 360f * hud.chargeRatio,
                    useCenter = false,
                    topLeft = Offset(center.x - r, center.y - r),
                    size = Size(r * 2f, r * 2f),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
            }
            // Center dot
            drawCircle(color = accent, radius = 2.5.dp.toPx())

            // Crisp Hit-Marker ticks when landing Lightning or Fireball
            if (hud.hitMarkerAlpha > 0.04f) {
                val c = SpellLightningColor.copy(alpha = hud.hitMarkerAlpha)
                val inner = 6.dp.toPx()
                val outer = 14.dp.toPx()
                val sw = 2.2.dp.toPx()
                drawLine(c, Offset(center.x - outer, center.y - outer), Offset(center.x - inner, center.y - inner), sw)
                drawLine(c, Offset(center.x + outer, center.y - outer), Offset(center.x + inner, center.y - inner), sw)
                drawLine(c, Offset(center.x - outer, center.y + outer), Offset(center.x - inner, center.y + inner), sw)
                drawLine(c, Offset(center.x + outer, center.y + outer), Offset(center.x + inner, center.y + inner), sw)
            }
        }
    }
}

@Composable
private fun TopHudBar(
    hud: HudSnapshot,
    onResetMeadow: () -> Unit,
    onOpenGuide: () -> Unit,
    onOpenPause: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        if (hud.mode == GameMode.SANDBOX) {
            // Active Spell Badge & Gesture Prompt
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(HudGlassDark)
                    .border(1.dp, hud.selectedSpell.accentColor.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = spellIconFor(hud.selectedSpell),
                    contentDescription = null,
                    tint = hud.selectedSpell.accentColor,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = "${hud.selectedSpell.index}. ${hud.selectedSpell.displayName}",
                        style = MaterialTheme.typography.titleMedium,
                        color = HudTextLight
                    )
                    Text(
                        text = hud.selectedSpell.gestureHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = HudTextMuted
                    )
                }
            }
        } else {
            // Compact Duel Gesture Hint Pill
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(HudGlassDark)
                    .border(1.dp, HudBorderGold, RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = stringResource(R.string.hint_duel_cast),
                    style = MaterialTheme.typography.labelSmall,
                    color = ArcaneGoldBright
                )
                Text(
                    text = if (hud.rivalCharging) "Rival Charging! Tap Cast to Interrupt" else stringResource(R.string.hint_vertical_dash),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (hud.rivalCharging) SpellLightningColor else HudTextMuted
                )
            }
        }

        // Center Duel Scoreboard
        if (hud.mode == GameMode.DUEL) {
            DuelScoreboard(hud = hud)
        }

        // Top-Right Quick Actions
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (hud.mode == GameMode.SANDBOX) {
                SmallHudPillButton(
                    icon = Icons.Default.Refresh,
                    label = stringResource(R.string.btn_reset_meadow),
                    contentDesc = stringResource(R.string.cd_reset_world),
                    testTag = "reset_meadow_button",
                    onClick = onResetMeadow
                )
            }
            SmallHudPillButton(
                icon = Icons.AutoMirrored.Filled.MenuBook,
                label = null,
                contentDesc = stringResource(R.string.cd_field_guide),
                testTag = "hud_guide_button",
                onClick = onOpenGuide
            )
            SmallHudPillButton(
                icon = Icons.Default.Menu,
                label = null,
                contentDesc = stringResource(R.string.cd_pause),
                testTag = "hud_pause_button",
                onClick = onOpenPause
            )
        }
    }
}

@Composable
private fun DuelScoreboard(hud: HudSnapshot) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(HudGlassDark)
            .border(1.dp, HudBorderGold, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Player HP & Pips
        Column(horizontalAlignment = Alignment.End) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                RoundPips(won = hud.playerRoundsWon, color = ArcaneGoldBright)
                Text(stringResource(R.string.label_you), style = MaterialTheme.typography.labelMedium, color = HudTextLight)
            }
            Spacer(Modifier.height(3.dp))
            HealthBar(hp = hud.playerHp, fill = Color(0xFF45C467), width = 96.dp)
        }

        Text(
            text = "R${hud.roundNumber}",
            style = MaterialTheme.typography.titleMedium,
            color = ArcaneGoldBright
        )

        // Rival HP & Pips
        Column(horizontalAlignment = Alignment.Start) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(stringResource(R.string.label_rival), style = MaterialTheme.typography.labelMedium, color = HudTextLight)
                RoundPips(won = hud.rivalRoundsWon, color = SpellExplosionColor)
            }
            Spacer(Modifier.height(3.dp))
            HealthBar(hp = hud.rivalHp, fill = SpellFireColor, width = 96.dp)
        }
    }
}

@Composable
private fun RoundPips(won: Int, color: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        for (i in 1..2) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (won >= i) color else Color.White.copy(alpha = 0.22f))
            )
        }
    }
}

@Composable
private fun HealthBar(hp: Int, fill: Color, width: Dp) {
    val ratio = (hp / 100f).coerceIn(0f, 1f)
    Box(
        modifier = Modifier
            .width(width)
            .height(8.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(Color.White.copy(alpha = 0.16f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(ratio)
                .clip(RoundedCornerShape(4.dp))
                .background(fill)
        )
    }
}

@Composable
private fun SmallHudPillButton(
    icon: ImageVector,
    label: String?,
    contentDesc: String,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(HudGlassDark)
            .border(1.dp, HudBorderGold, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = if (label != null) 12.dp else 13.dp)
            .testTag(testTag)
            .semantics { contentDescription = contentDesc },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, contentDescription = null, tint = ArcaneGoldBright, modifier = Modifier.size(20.dp))
        if (label != null) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = HudTextLight)
        }
    }
}

@Composable
private fun VirtualJoystick(
    onMove: (Float, Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    val cd = stringResource(R.string.cd_joystick)

    Box(
        modifier = modifier
            .size(126.dp)
            .semantics { contentDescription = cd }
            .pointerInput(Unit) {
                val maxRadius = size.width * 0.36f
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val center = Offset(size.width / 2f, size.height / 2f)

                    fun updateFrom(pos: Offset) {
                        val dx = pos.x - center.x
                        val dy = pos.y - center.y
                        val dist = sqrt(dx * dx + dy * dy)
                        val clamped = if (dist > maxRadius && dist > 1e-3f) {
                            Offset(dx / dist * maxRadius, dy / dist * maxRadius)
                        } else {
                            Offset(dx, dy)
                        }
                        knobOffset = clamped
                        // +Y forward in simulation is -Y on screen!
                        onMove(clamped.x / maxRadius, -clamped.y / maxRadius)
                    }

                    updateFrom(down.position)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        change.consume()
                        updateFrom(change.position)
                    }
                    knobOffset = Offset.Zero
                    onMove(0f, 0f)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val outerR = min(size.width, size.height) * 0.46f
            drawCircle(color = HudGlassDark, radius = outerR)
            drawCircle(
                color = HudBorderGold,
                radius = outerR,
                style = Stroke(width = 1.5.dp.toPx())
            )
            val knobCenter = center + knobOffset
            drawCircle(
                color = ArcaneGoldBright.copy(alpha = 0.85f),
                radius = 22.dp.toPx(),
                center = knobCenter
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.45f),
                radius = 12.dp.toPx(),
                center = knobCenter
            )
        }
    }
}

@Composable
private fun CastOrbButton(
    hud: HudSnapshot,
    onCastDown: () -> Unit,
    onCastUp: () -> Unit,
    onLookDrag: (Float, Float) -> Unit
) {
    val accent = if (hud.mode == GameMode.SANDBOX) {
        hud.selectedSpell.accentColor
    } else if (hud.chargeRatio > 0.05f) {
        SpellFireColor
    } else {
        SpellLightningColor
    }
    val icon = if (hud.mode == GameMode.SANDBOX) {
        spellIconFor(hud.selectedSpell)
    } else if (hud.chargeRatio > 0.05f) {
        Icons.Default.LocalFireDepartment
    } else {
        Icons.Default.Bolt
    }
    val cd = stringResource(R.string.cd_cast_spell)

    Box(
        modifier = Modifier
            .size(82.dp)
            .testTag("cast_orb_button")
            .semantics { contentDescription = cd }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    onCastDown()
                    var prev = down.position
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val delta = change.position - prev
                        prev = change.position
                        if (delta.x != 0f || delta.y != 0f) {
                            onLookDrag(delta.x, delta.y)
                        }
                        change.consume()
                    }
                    onCastUp()
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = size.minDimension * 0.46f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = if (hud.isCasting) 0.65f else 0.35f), HudGlassElevated)
                ),
                radius = r
            )
            drawCircle(
                color = accent,
                radius = r,
                style = Stroke(width = 2.5.dp.toPx())
            )
            if (hud.chargeRatio > 0.02f) {
                drawArc(
                    color = Color.White,
                    startAngle = -90f,
                    sweepAngle = 360f * hud.chargeRatio,
                    useCenter = false,
                    topLeft = Offset(center.x - r, center.y - r),
                    size = Size(r * 2f, r * 2f),
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
            Text(
                text = if (hud.mode == GameMode.SANDBOX) "CAST" else if (hud.chargeRatio > 0.05f) "FIRE" else "CAST",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White
            )
        }
    }
}

@Composable
private fun DuelActionCluster(
    hud: HudSnapshot,
    onCastDown: () -> Unit,
    onCastUp: () -> Unit,
    onLookDrag: (Float, Float) -> Unit,
    onWard: () -> Unit,
    onWall: () -> Unit,
    onBlast: () -> Unit,
    onFrostHeld: (Boolean) -> Unit
) {
    Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Upper tactical row: Wall of Stone + Ground Blast
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TapActionButton(
                label = "Wall",
                icon = Icons.Default.ViewModule,
                accent = SpellWallColor,
                size = 54.dp,
                cooldownRatio = hud.wallCooldownRatio,
                contentDesc = stringResource(R.string.cd_wall),
                testTag = "duel_wall_button",
                onTap = onWall
            )
            TapActionButton(
                label = "Blast",
                icon = Icons.Default.Whatshot,
                accent = SpellExplosionColor,
                size = 54.dp,
                cooldownRatio = hud.blastCooldownRatio,
                contentDesc = stringResource(R.string.cd_blast),
                testTag = "duel_blast_button",
                onTap = onBlast
            )
        }

        // Lower primary row: Frost (hold) + Ward (parry) + Cast Orb
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HoldActionButton(
                label = "Frost",
                icon = Icons.Default.AcUnit,
                accent = SpellFrostColor,
                size = 54.dp,
                cooldownRatio = hud.frostCooldownRatio,
                contentDesc = stringResource(R.string.cd_frost),
                testTag = "duel_frost_button",
                onPressDown = { onFrostHeld(true) },
                onPressUp = { onFrostHeld(false) },
                onDrag = onLookDrag
            )
            TapActionButton(
                label = "Ward",
                icon = Icons.Default.Shield,
                accent = if (hud.isWardActive) Color.White else SpellWardColor,
                size = 58.dp,
                cooldownRatio = hud.wardCooldownRatio,
                contentDesc = stringResource(R.string.cd_ward),
                testTag = "duel_ward_button",
                onTap = onWard
            )
            CastOrbButton(
                hud = hud,
                onCastDown = onCastDown,
                onCastUp = onCastUp,
                onLookDrag = onLookDrag
            )
        }
    }
}

@Composable
private fun TapActionButton(
    label: String,
    icon: ImageVector,
    accent: Color,
    size: Dp,
    cooldownRatio: Float,
    contentDesc: String,
    testTag: String,
    onTap: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(HudGlassDark)
            .clickable(onClick = onTap)
            .testTag(testTag)
            .semantics { contentDescription = contentDesc },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = this.size.minDimension * 0.47f
            drawCircle(
                color = if (cooldownRatio > 0.01f) Color.White.copy(alpha = 0.2f) else accent,
                radius = r,
                style = Stroke(width = 2.dp.toPx())
            )
            if (cooldownRatio > 0.01f) {
                drawArc(
                    color = Color.Black.copy(alpha = 0.55f),
                    startAngle = -90f,
                    sweepAngle = 360f * cooldownRatio,
                    useCenter = true
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (cooldownRatio > 0.01f) HudTextMuted else accent,
                modifier = Modifier.size(20.dp)
            )
            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = HudTextLight)
        }
    }
}

@Composable
private fun HoldActionButton(
    label: String,
    icon: ImageVector,
    accent: Color,
    size: Dp,
    cooldownRatio: Float,
    contentDesc: String,
    testTag: String,
    onPressDown: () -> Unit,
    onPressUp: () -> Unit,
    onDrag: ((Float, Float) -> Unit)? = null
) {
    var pressed by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(if (pressed) accent.copy(alpha = 0.42f) else HudGlassDark)
            .border(2.dp, accent, CircleShape)
            .testTag(testTag)
            .semantics { contentDescription = contentDesc }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    pressed = true
                    onPressDown()
                    var prev = down.position
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        if (onDrag != null) {
                            val d = change.position - prev
                            prev = change.position
                            if (d.x != 0f || d.y != 0f) onDrag(d.x, d.y)
                        }
                        change.consume()
                    }
                    pressed = false
                    onPressUp()
                }
            },
        contentAlignment = Alignment.Center
    ) {
        if (cooldownRatio > 0.01f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawArc(
                    color = Color.Black.copy(alpha = 0.52f),
                    startAngle = -90f,
                    sweepAngle = 360f * cooldownRatio,
                    useCenter = true
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = null, tint = if (pressed) Color.White else accent, modifier = Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = HudTextLight)
        }
    }
}

@Composable
private fun SandboxSpellHotbar(
    selected: SandboxSpell,
    onSelect: (SandboxSpell) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(HudGlassDark)
            .border(1.dp, HudBorderGold, RoundedCornerShape(16.dp))
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SandboxSpell.entries.forEach { spell ->
            val isSelected = (spell == selected)
            Column(
                modifier = Modifier
                    .size(width = 56.dp, height = 48.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(
                        if (isSelected) spell.accentColor.copy(alpha = 0.28f) else Color.Transparent
                    )
                    .border(
                        width = if (isSelected) 1.5.dp else 0.dp,
                        color = if (isSelected) ArcaneGoldBright else Color.Transparent,
                        shape = RoundedCornerShape(11.dp)
                    )
                    .clickable { onSelect(spell) }
                    .testTag("spell_slot_${spell.index}")
                    .semantics { contentDescription = "Select ${spell.displayName} spell" },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = spellIconFor(spell),
                    contentDescription = null,
                    tint = if (isSelected) Color.White else spell.accentColor,
                    modifier = Modifier.size(19.dp)
                )
                Text(
                    text = spell.shortLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.5.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (isSelected) Color.White else HudTextMuted,
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }
        }
    }
}

fun spellIconFor(spell: SandboxSpell): ImageVector = when (spell) {
    SandboxSpell.FIRE -> Icons.Default.LocalFireDepartment
    SandboxSpell.FROST -> Icons.Default.AcUnit
    SandboxSpell.WIND -> Icons.Default.Air
    SandboxSpell.GROWTH -> Icons.Default.Eco
    SandboxSpell.EXPLOSION -> Icons.Default.Whatshot
    SandboxSpell.SINGULARITY -> Icons.Default.Public
    SandboxSpell.TORNADO -> Icons.Default.Cyclone
    SandboxSpell.TIME -> Icons.Default.History
    SandboxSpell.CLEAVE -> Icons.Default.ContentCut
}
