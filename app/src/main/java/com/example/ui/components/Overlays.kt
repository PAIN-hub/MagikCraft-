package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsKabaddi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.model.DuelAbilityInfo
import com.example.game.model.GameMode
import com.example.game.model.HudSnapshot
import com.example.game.model.SandboxSpell
import com.example.game.model.UserSettings
import com.example.ui.theme.ArcaneGold
import com.example.ui.theme.ArcaneGoldBright
import com.example.ui.theme.DeepInk
import com.example.ui.theme.ForestDeep
import com.example.ui.theme.HudBorderGold
import com.example.ui.theme.HudGlassDark
import com.example.ui.theme.HudGlassElevated
import com.example.ui.theme.HudTextLight
import com.example.ui.theme.HudTextMuted
import com.example.ui.theme.MeadowEmerald
import com.example.ui.theme.MutedInk
import com.example.ui.theme.ParchmentCard
import com.example.ui.theme.ParchmentLight
import com.example.ui.theme.ParchmentWarm
import com.example.ui.theme.SpellFireColor
import com.example.ui.theme.SpellGrowthColor

/**
 * Editorial Title Overlay floating cleanly over the live, sunlit 3D Painted Meadow.
 */
@Composable
fun TitleOverlay(
    settings: UserSettings,
    onEnterSandbox: () -> Unit,
    onStartDuel: () -> Unit,
    onOpenGuide: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xB8141E18),
                        Color(0x55141E18),
                        Color.Transparent
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 28.dp, vertical = 18.dp)
    ) {
        // Left Editorial Hero Column
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .widthIn(max = 420.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = ArcaneGoldBright,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "A PAINTED MEADOW SANDBOX",
                    style = MaterialTheme.typography.labelMedium,
                    color = ArcaneGoldBright
                )
            }

            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.displayLarge,
                color = ParchmentLight
            )

            Text(
                text = stringResource(R.string.subtitle_meadow),
                style = MaterialTheme.typography.bodyMedium,
                color = ParchmentWarm.copy(alpha = 0.92f)
            )

            Spacer(Modifier.height(4.dp))

            // Primary Mode Selection Cards
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ModeLaunchCard(
                    title = stringResource(R.string.btn_enter_meadow),
                    subtitle = stringResource(R.string.btn_meadow_desc),
                    icon = Icons.Default.Eco,
                    accent = SpellGrowthColor,
                    testTag = "enter_meadow_button",
                    onClick = onEnterSandbox,
                    modifier = Modifier.weight(1f)
                )
                ModeLaunchCard(
                    title = stringResource(R.string.btn_wizard_duel),
                    subtitle = if (settings.duelMatches > 0) {
                        "Wins: ${settings.duelWins} / ${settings.duelMatches}"
                    } else {
                        stringResource(R.string.btn_duel_desc)
                    },
                    icon = Icons.Default.Bolt,
                    accent = SpellFireColor,
                    testTag = "start_duel_button",
                    onClick = onStartDuel,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Top-Right Utility Pills (Field Guide & Settings)
        Row(
            modifier = Modifier.align(Alignment.TopEnd),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TitleUtilityButton(
                label = stringResource(R.string.btn_field_guide),
                icon = Icons.AutoMirrored.Filled.MenuBook,
                testTag = "title_guide_button",
                onClick = onOpenGuide
            )
            TitleUtilityButton(
                label = stringResource(R.string.btn_settings),
                icon = Icons.Default.Settings,
                testTag = "title_settings_button",
                onClick = onOpenSettings
            )
        }
    }
}

@Composable
private fun ModeLaunchCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(HudGlassElevated)
            .border(1.5.dp, accent.copy(alpha = 0.78f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(14.dp)
            .testTag(testTag),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.24f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = ParchmentLight
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = HudTextMuted,
            minLines = 2
        )
    }
}

@Composable
private fun TitleUtilityButton(
    label: String,
    icon: ImageVector,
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
            .padding(horizontal = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(icon, contentDescription = null, tint = ArcaneGoldBright, modifier = Modifier.size(19.dp))
        Text(label, style = MaterialTheme.typography.labelLarge, color = HudTextLight)
    }
}

/**
 * Illustrated Parchment Field Guide / Grimoire showing all 9 Sandbox Spells and Duel Tactics.
 */
@Composable
fun FieldGuideModal(onDismiss: () -> Unit) {
    var selectedTab by remember { mutableIntStateOf(0) }

    ModalBackdrop(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .fillMaxHeight(0.88f)
                .widthIn(max = 680.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(ParchmentLight)
                .border(2.dp, ArcaneGold, RoundedCornerShape(20.dp))
        ) {
            // Storybook Painted Meadow Banner Header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(106.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_meadow_banner_1796573143817),
                    contentDescription = stringResource(R.string.cd_meadow_banner),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0x55181D1A), Color(0xCC181D1A))
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column {
                        Text(
                            text = "WIZARD'S FIELD GUIDE",
                            style = MaterialTheme.typography.headlineMedium,
                            color = ParchmentLight
                        )
                        Text(
                            text = "Spells, mobile gestures & duel counterplay",
                            style = MaterialTheme.typography.labelMedium,
                            color = ArcaneGoldBright
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(HudGlassDark)
                            .testTag("close_guide_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.btn_close), tint = ParchmentLight)
                    }
                }
            }

            // Tab Switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ParchmentWarm)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GuideTabChip(
                    label = "9 Sandbox Spells",
                    selected = selectedTab == 0,
                    testTag = "guide_tab_sandbox",
                    onClick = { selectedTab = 0 },
                    modifier = Modifier.weight(1f)
                )
                GuideTabChip(
                    label = "1v1 Duel Kit & Counterplay",
                    selected = selectedTab == 1,
                    testTag = "guide_tab_duel",
                    onClick = { selectedTab = 1 },
                    modifier = Modifier.weight(1f)
                )
            }

            // Scrollable Spell Entries
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (selectedTab == 0) {
                    items(SandboxSpell.entries) { spell ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(ParchmentWarm)
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(ForestDeep),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(spellIconFor(spell), contentDescription = null, tint = spell.accentColor, modifier = Modifier.size(22.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("${spell.index}. ${spell.displayName}", style = MaterialTheme.typography.titleMedium, color = DeepInk)
                                    Text(spell.gestureHint, style = MaterialTheme.typography.labelSmall, color = MeadowEmerald)
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(spell.description, style = MaterialTheme.typography.bodyMedium, color = MutedInk)
                            }
                        }
                    }
                } else {
                    items(DuelAbilityInfo.entries) { ability ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(ParchmentWarm)
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(ability.accentColor)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(ability.title, style = MaterialTheme.typography.titleMedium, color = DeepInk)
                                    Text(ability.controlHint, style = MaterialTheme.typography.labelSmall, color = MeadowEmerald)
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(ability.description, style = MaterialTheme.typography.bodyMedium, color = MutedInk)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideTabChip(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) ForestDeep else ParchmentCard)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) ArcaneGoldBright else DeepInk
        )
    }
}

@Composable
fun SettingsModal(
    settings: UserSettings,
    onSoundToggle: (Boolean) -> Unit,
    onHapticsToggle: (Boolean) -> Unit,
    onCinematicToggle: (Boolean) -> Unit,
    onSensitivityChange: (Float) -> Unit,
    onInvertYToggle: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBackdrop(onDismiss = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.68f)
                .widthIn(max = 520.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(ParchmentLight)
                .border(2.dp, ArcaneGold, RoundedCornerShape(20.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.btn_settings), style = MaterialTheme.typography.headlineMedium, color = DeepInk)
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp).testTag("close_settings_button")
                ) {
                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.btn_close), tint = DeepInk)
                }
            }

            HorizontalDivider(color = ArcaneGold.copy(alpha = 0.4f))

            SettingsSwitchRow(
                title = stringResource(R.string.label_sound),
                checked = settings.soundEnabled,
                testTag = "sound_toggle",
                onCheckedChange = onSoundToggle
            )
            SettingsSwitchRow(
                title = stringResource(R.string.label_haptics),
                checked = settings.hapticsEnabled,
                testTag = "haptics_toggle",
                onCheckedChange = onHapticsToggle
            )
            SettingsSwitchRow(
                title = stringResource(R.string.label_cinematic_casts),
                checked = settings.cinematicCastsEnabled,
                testTag = "cinematic_casts_toggle",
                onCheckedChange = onCinematicToggle
            )
            SettingsSwitchRow(
                title = stringResource(R.string.label_invert_y),
                checked = settings.invertY,
                testTag = "invert_y_toggle",
                onCheckedChange = onInvertYToggle
            )

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(stringResource(R.string.label_sensitivity), style = MaterialTheme.typography.titleSmall, color = DeepInk)
                    Text(
                        text = "${(settings.lookSensitivity * 100).toInt()}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = MeadowEmerald
                    )
                }
                Slider(
                    value = settings.lookSensitivity,
                    onValueChange = onSensitivityChange,
                    valueRange = 0.45f..2.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = ForestDeep,
                        activeTrackColor = MeadowEmerald
                    ),
                    modifier = Modifier.testTag("sensitivity_slider")
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ParchmentWarm)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.label_duel_record), style = MaterialTheme.typography.titleSmall, color = DeepInk)
                Text(
                    text = "${settings.duelWins} Wins • ${settings.duelMatches} Duels",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MeadowEmerald
                )
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = DeepInk)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ParchmentLight,
                checkedTrackColor = MeadowEmerald
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
fun PauseModal(
    mode: GameMode,
    onResume: () -> Unit,
    onReset: () -> Unit,
    onSwitchMode: () -> Unit,
    onOpenSettings: () -> Unit,
    onReturnTitle: () -> Unit
) {
    ModalBackdrop(onDismiss = onResume) {
        Column(
            modifier = Modifier
                .widthIn(min = 320.dp, max = 420.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(ParchmentLight)
                .border(2.dp, ArcaneGold, RoundedCornerShape(20.dp))
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (mode == GameMode.DUEL) "DUEL PAUSED" else "MEADOW MENU",
                style = MaterialTheme.typography.headlineMedium,
                color = DeepInk
            )
            HorizontalDivider(color = ArcaneGold.copy(alpha = 0.4f))

            Button(
                onClick = onResume,
                colors = ButtonDefaults.buttonColors(containerColor = ForestDeep, contentColor = ArcaneGoldBright),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_resume_button")
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.btn_resume))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onReset,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("pause_reset_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (mode == GameMode.DUEL) "Restart" else "Reset")
                }
                OutlinedButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("pause_settings_button")
                ) {
                    Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.btn_settings))
                }
            }

            OutlinedButton(
                onClick = onSwitchMode,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_switch_mode_button")
            ) {
                Icon(Icons.Default.SportsKabaddi, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    if (mode == GameMode.SANDBOX) stringResource(R.string.btn_switch_duel)
                    else stringResource(R.string.btn_switch_sandbox)
                )
            }

            OutlinedButton(
                onClick = onReturnTitle,
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pause_title_button")
            ) {
                Text(stringResource(R.string.btn_return_title))
            }
        }
    }
}

@Composable
fun DuelResultOverlay(
    hud: HudSnapshot,
    onRematch: () -> Unit,
    onEnterSandbox: () -> Unit,
    onReturnTitle: () -> Unit
) {
    ModalBackdrop(onDismiss = {}) {
        Column(
            modifier = Modifier
                .widthIn(min = 340.dp, max = 440.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(ParchmentLight)
                .border(2.5.dp, ArcaneGold, RoundedCornerShape(22.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (hud.playerWonMatch) stringResource(R.string.banner_victory) else stringResource(R.string.banner_defeat),
                style = MaterialTheme.typography.headlineMedium,
                color = if (hud.playerWonMatch) MeadowEmerald else SpellFireColor
            )
            Text(
                text = "Final Score: You ${hud.playerRoundsWon} — ${hud.rivalRoundsWon} Rival",
                style = MaterialTheme.typography.titleSmall,
                color = MutedInk
            )
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onRematch,
                colors = ButtonDefaults.buttonColors(containerColor = ForestDeep, contentColor = ArcaneGoldBright),
                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("duel_rematch_button")
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.btn_rematch))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onEnterSandbox,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("duel_to_sandbox_button")
                ) {
                    Text("Meadow")
                }
                OutlinedButton(
                    onClick = onReturnTitle,
                    modifier = Modifier.weight(1f).height(48.dp).testTag("duel_to_title_button")
                ) {
                    Text("Title")
                }
            }
        }
    }
}

@Composable
private fun ModalBackdrop(
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xA60E1411))
            .clickable(onClick = onDismiss)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Box(modifier = Modifier.clickable(enabled = false, onClick = {})) {
            content()
        }
    }
}
