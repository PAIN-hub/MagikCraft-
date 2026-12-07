package com.example

import com.example.game.engine.WorldSimulation
import com.example.game.model.DuelPhase
import com.example.game.model.GameMode
import com.example.game.model.SandboxSpell
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun sandboxSpellsAndMeadowResetWork() {
        val sim = WorldSimulation(
            onSound = {},
            onHaptic = {},
            onDuelComplete = {}
        )
        sim.startMode(GameMode.SANDBOX)
        val initialBlocks = sim.blocks.size
        assertTrue("Hamlet should spawn destructible blocks", initialBlocks > 100)

        for (spell in SandboxSpell.entries) {
            sim.selectSandboxSpell(spell)
            sim.onCastDown()
            repeat(5) { sim.update(0.016f) }
            sim.onCastUp()
            sim.update(0.016f)
        }

        sim.resetCurrentWorld()
        assertEquals(initialBlocks, sim.blocks.size)
    }

    @Test
    fun duelModeCountdownVerticalDashWardAndWallWork() {
        val sim = WorldSimulation(
            onSound = {},
            onHaptic = {},
            onDuelComplete = {}
        )
        sim.startMode(GameMode.DUEL)
        assertEquals(DuelPhase.COUNTDOWN, sim.duelPhase)

        repeat(80) { sim.update(0.035f) }
        assertEquals(DuelPhase.FIGHTING, sim.duelPhase)

        sim.onJumpPressed()
        sim.onDashTriggered()
        sim.update(0.016f)
        assertTrue("Vertical dash should boost player upward", sim.playerVel.y > 10f)
        sim.onJumpReleased()

        sim.onDuelWardPressed()
        assertTrue(sim.wardTimer > 0f)

        val beforeWall = sim.blocks.size
        sim.onDuelWallPressed()
        assertTrue("Wall of Stone should raise masonry blocks", sim.blocks.size > beforeWall)
    }

    @Test
    fun cinematicSpellCastsWork() {
        val sim = WorldSimulation(
            onSound = {},
            onHaptic = {},
            onDuelComplete = {}
        )
        sim.startMode(GameMode.SANDBOX)

        // 1. Cinematic Explosion: hold stacks vertical sky rune circles -> release spawns sky pillar shockwave
        sim.selectSandboxSpell(SandboxSpell.EXPLOSION)
        sim.onCastDown()
        assertTrue(sim.explosionCharging)
        repeat(60) { sim.update(0.03f) }
        assertTrue("Holding Explosion should stack multiple sky rings", sim.explosionRings >= 3)
        sim.onCastUp()
        assertTrue("Releasing Explosion should spawn shockwave & sky pillar", sim.shockwaves.isNotEmpty())

        // 2. Cinematic Cleave: tap freezes time -> drag line slices & hangs -> shears blocks
        sim.selectSandboxSpell(SandboxSpell.CLEAVE)
        sim.onCastDown()
        assertTrue("Cleave should freeze time", sim.isCleaveFreeze)
        sim.onCleaveLineCommitted(-0.7f, -0.3f, 0.7f, 0.3f)
        assertTrue("Cleave should spawn 3D luminous cut plane", sim.cleavePlanes.isNotEmpty())
        repeat(20) { sim.update(0.03f) }

        // 3. Cinematic Singularity: hold grows void -> release triggers collapse shockwave
        sim.selectSandboxSpell(SandboxSpell.SINGULARITY)
        sim.onCastDown()
        assertTrue("Singularity should stay active while held", sim.heldSingularity != null)
        repeat(20) { sim.update(0.03f) }
        sim.onCastUp()
        assertTrue("Releasing Singularity should collapse held void", sim.heldSingularity == null)
    }
}
