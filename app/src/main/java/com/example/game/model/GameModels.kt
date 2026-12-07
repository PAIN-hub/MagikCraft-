package com.example.game.model

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.SpellCleaveColor
import com.example.ui.theme.SpellExplosionColor
import com.example.ui.theme.SpellFireColor
import com.example.ui.theme.SpellFrostColor
import com.example.ui.theme.SpellGrowthColor
import com.example.ui.theme.SpellLightningColor
import com.example.ui.theme.SpellSingularityColor
import com.example.ui.theme.SpellTimeColor
import com.example.ui.theme.SpellTornadoColor
import com.example.ui.theme.SpellWallColor
import com.example.ui.theme.SpellWardColor
import com.example.ui.theme.SpellWindColor

enum class GameMode {
    TITLE,
    SANDBOX,
    DUEL
}

enum class SandboxSpell(
    val index: Int,
    val displayName: String,
    val shortLabel: String,
    val gestureHint: String,
    val description: String,
    val accentColor: Color,
    val r: Float,
    val g: Float,
    val b: Float
) {
    FIRE(
        index = 1,
        displayName = "Fire",
        shortLabel = "Fire",
        gestureHint = "Hold Cast to charge, release to hurl",
        description = "Gathers a growing solar fireball that ignites structures, blasts masonry apart, and scorches the meadow.",
        accentColor = SpellFireColor,
        r = 1.0f, g = 0.42f, b = 0.14f
    ),
    FROST(
        index = 2,
        displayName = "Frost",
        shortLabel = "Frost",
        gestureHint = "Hold Cast to pour icy mist",
        description = "Streams crystalline frost that freezes the meadow stream, coats masonry in ice, and chills the earth.",
        accentColor = SpellFrostColor,
        r = 0.30f, g = 0.80f, b = 0.96f
    ),
    WIND(
        index = 3,
        displayName = "Wind",
        shortLabel = "Wind",
        gestureHint = "Hold Cast to unleash sweeping gusts",
        description = "Summons roaring pastoral gales that hurl debris skyward, sweep rubble across the hill, and fan embers.",
        accentColor = SpellWindColor,
        r = 0.62f, g = 0.90f, b = 0.78f
    ),
    GROWTH(
        index = 4,
        displayName = "Growth",
        shortLabel = "Growth",
        gestureHint = "Tap or hold Cast toward the ground",
        description = "Coaxes vibrant trees, blooming wildflower clusters, and lush emerald moss directly from the soil.",
        accentColor = SpellGrowthColor,
        r = 0.28f, g = 0.78f, b = 0.40f
    ),
    EXPLOSION(
        index = 5,
        displayName = "Explosion",
        shortLabel = "Blast",
        gestureHint = "Hold Cast to stack sky rune circles, release to detonate",
        description = "Stacks towering golden-crimson magic circles into the sky above your aim point. Release to unleash a blinding sky-to-earth detonation.",
        accentColor = SpellExplosionColor,
        r = 1.0f, g = 0.24f, b = 0.22f
    ),
    SINGULARITY(
        index = 6,
        displayName = "Singularity",
        shortLabel = "Void",
        gestureHint = "Hold Cast to draw hamlet inward, release to implode",
        description = "Opens a growing abyssal black hole that tears cottages and trees into a spinning orbit, then violently blasts them outward on release.",
        accentColor = SpellSingularityColor,
        r = 0.62f, g = 0.34f, b = 0.92f
    ),
    TORNADO(
        index = 7,
        displayName = "Tornado",
        shortLabel = "Vortex",
        gestureHint = "Tap Cast to summon a roving funnel",
        description = "Calls forth a spinning tempest that wanders the hamlet, lifting loose masonry into a whirling spire.",
        accentColor = SpellTornadoColor,
        r = 0.48f, g = 0.84f, b = 0.92f
    ),
    TIME(
        index = 8,
        displayName = "Time",
        shortLabel = "Time",
        gestureHint = "Hold Cast to freeze & rewind ruin",
        description = "Suspends airborne debris in golden stasis and winds shattered buildings and terrain scars back to wholeness.",
        accentColor = SpellTimeColor,
        r = 0.96f, g = 0.78f, b = 0.30f
    ),
    CLEAVE(
        index = 9,
        displayName = "Cleave",
        shortLabel = "Cleave",
        gestureHint = "Tap Cast to freeze time, drag a cut line across screen",
        description = "Freezes the world in crystalline stasis so you can slash a luminous line across towers and hills, cleanly shearing and sliding them apart.",
        accentColor = SpellCleaveColor,
        r = 1.0f, g = 0.92f, b = 0.65f
    )
}

enum class DuelAbilityInfo(
    val title: String,
    val controlHint: String,
    val description: String,
    val accentColor: Color
) {
    LIGHTNING(
        title = "Lightning",
        controlHint = "Quick Tap Cast",
        description = "Strikes instantly along your crosshair. Interrupts a rival mage while they gather a spell.",
        accentColor = SpellLightningColor
    ),
    FIREBALL(
        title = "Charged Fireball",
        controlHint = "Hold & Release Cast",
        description = "Charges energy in your staff; longer holds grow a larger, heavier-hitting fireball.",
        accentColor = SpellFireColor
    ),
    WARD(
        title = "Arcane Ward",
        controlHint = "Tap Ward Button",
        description = "Raises a shimmering barrier. Timing it just before impact reflects fireballs back at your rival.",
        accentColor = SpellWardColor
    ),
    WALL_OF_STONE(
        title = "Wall of Stone",
        controlHint = "Tap Wall Button",
        description = "Raises a solid destructible masonry barrier ahead of you for instant cover or high ground.",
        accentColor = SpellWallColor
    ),
    BLAST(
        title = "Ground Blast",
        controlHint = "Tap Blast Button",
        description = "Plants a short-fuse fire burst beneath your reticle to flush out a hiding opponent.",
        accentColor = SpellExplosionColor
    ),
    FROST(
        title = "Chilling Frost",
        controlHint = "Hold Frost Button",
        description = "Pours freezing mist forward that bites for damage and slows your rival's movement.",
        accentColor = SpellFrostColor
    ),
    VERTICAL_DASH(
        title = "Dash & Vertical Dash",
        controlHint = "Dash • or Hold Jump + Dash",
        description = "Dashes rapidly in your movement direction, or launches straight skyward when combined with Jump.",
        accentColor = SpellWindColor
    )
}

enum class DuelPhase {
    INACTIVE,
    COUNTDOWN,
    FIGHTING,
    ROUND_OVER,
    MATCH_OVER
}

enum class CinematicKind {
    NONE,
    EXPLOSION_CHARGE,
    CLEAVE_FREEZE,
    SINGULARITY_HOLD
}

enum class SoundCue {
    FIRE_CHARGE_RELEASE,
    EXPLOSION,
    EXPLOSION_BEAM,
    RUNE_RING_LOCK,
    LIGHTNING,
    FROST_PULSE,
    WIND_WHOOSH,
    GROWTH_CHIME,
    SINGULARITY_OPEN,
    SINGULARITY_BURST,
    TORNADO_HOWL,
    TIME_REWIND,
    CLEAVE_FREEZE,
    CLEAVE_SLASH,
    CLEAVE_SNAP,
    WARD_RAISE,
    WARD_PARRY,
    WALL_RISE,
    DASH,
    JUMP,
    HIT_CONFIRM,
    PLAYER_DAMAGED,
    WORLD_RESET,
    ROUND_GONG
}

enum class HapticCue {
    LIGHT_TICK,
    SPELL_SELECT,
    CHARGE_PULSE,
    LIGHTNING_SNAP,
    HEAVY_BLAST,
    CLEAVE_SLICE,
    WARD_PARRY,
    DAMAGE_THUD,
    DASH_BURST
}

data class UserSettings(
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val cinematicCastsEnabled: Boolean = true,
    val lookSensitivity: Float = 1.0f,
    val invertY: Boolean = false,
    val duelWins: Int = 0,
    val duelMatches: Int = 0
)

data class HudSnapshot(
    val mode: GameMode = GameMode.TITLE,
    val selectedSpell: SandboxSpell = SandboxSpell.FIRE,
    val chargeRatio: Float = 0f,
    val isCasting: Boolean = false,
    val isWardActive: Boolean = false,
    val isFrostChilled: Boolean = false,
    val isTimeRewinding: Boolean = false,
    val dashCooldownRatio: Float = 0f,
    val wardCooldownRatio: Float = 0f,
    val wallCooldownRatio: Float = 0f,
    val blastCooldownRatio: Float = 0f,
    val frostCooldownRatio: Float = 0f,
    val playerHp: Int = 100,
    val rivalHp: Int = 100,
    val playerRoundsWon: Int = 0,
    val rivalRoundsWon: Int = 0,
    val duelPhase: DuelPhase = DuelPhase.INACTIVE,
    val roundNumber: Int = 1,
    val bannerText: String = "",
    val calloutText: String = "",
    val calloutAlpha: Float = 0f,
    val hitFlashAlpha: Float = 0f,
    val parryFlashAlpha: Float = 0f,
    val hitMarkerAlpha: Float = 0f,
    val rivalCharging: Boolean = false,
    val playerWonMatch: Boolean = false,
    val activeBlocksCount: Int = 0,
    val cinematicKind: CinematicKind = CinematicKind.NONE,
    val cinematicIntensity: Float = 0f,
    val cinematicTitle: String = "",
    val cinematicSubtitle: String = "",
    val impactFlashAlpha: Float = 0f,
    val isCleaveFreeze: Boolean = false,
    val explosionRingsCount: Int = 0
)
