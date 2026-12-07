package com.example.game.engine

import com.example.game.model.DuelPhase
import com.example.game.model.GameMode
import com.example.game.model.HapticCue
import com.example.game.model.HudSnapshot
import com.example.game.model.SandboxSpell
import com.example.game.model.SoundCue
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Thread-safe 60 FPS core simulation engine for Small Magic.
 * Handles:
 *  - Player FPS movement, jump, horizontal dash, and Jump+Dash vertical dash
 *  - All 9 Sandbox spells (Fire, Frost, Wind, Growth, Explosion, Singularity, Tornado, Time, Cleave)
 *  - Best-of-3 1v1 Wizard Duel mode (tap Lightning interrupt, hold Fireball, Ward reflect, Wall of Stone, Blast, Frost)
 *  - Destructible stone-by-stone block physics & terrain deformation
 */
class WorldSimulation(
    private val onSound: (SoundCue) -> Unit,
    private val onHaptic: (HapticCue) -> Unit,
    private val onDuelComplete: (playerWon: Boolean) -> Unit
) {
    val stateLock = Any()

    val terrain = TerrainField()
    val blocks = ArrayList<DestructibleBlock>(260)
    val projectiles = ArrayList<ProjectileEntity>(32)
    val fields = ArrayList<FieldEntity>(16)
    val lightningBolts = ArrayList<LightningBoltFx>(12)
    val shockwaves = ArrayList<ShockwaveBurstFx>(8)
    val cleavePlanes = ArrayList<CleavePlaneFx>(6)
    val particles = Array(220) { ParticleFx() }
    val rival = RivalWizard()

    // Mode, pause & cinematic settings
    @Volatile var mode: GameMode = GameMode.TITLE
    @Volatile var paused: Boolean = false
    @Volatile var selectedSpell: SandboxSpell = SandboxSpell.FIRE
    @Volatile var cinematicCastsEnabled: Boolean = true

    // Camera & Player state
    val playerPos = Vec3(0f, 1.8f, 14f)
    val playerVel = Vec3()
    var playerYaw: Float = 0f // 0 looks toward -Z
    var playerPitch: Float = -0.05f
    var playerGrounded: Boolean = true
    var playerHp: Int = 100
    var walkBobTime: Float = 0f
    var staffRecoil: Float = 0f
    var cameraShake: Float = 0f
    var worldTime: Float = 0f
    var windmillAngle: Float = 0f
    var timeStasisAlpha: Float = 0f

    // Player inputs (written from UI thread, read in simulation)
    @Volatile var moveInputX: Float = 0f
    @Volatile var moveInputY: Float = 0f
    @Volatile var jumpHeld: Boolean = false
    private var pendingJump = false
    private var pendingDash = false

    // Casting & cooldown state
    private var castHeld = false
    private var castHoldTime = 0f
    private var frostBtnHeld = false
    private var continuousTickTimer = 0f
    private var chargePulseTimer = 0f

    var wardTimer: Float = 0f
    var playerFrostTimer: Float = 0f
    var dashCooldown: Float = 0f
    var wardCooldown: Float = 0f
    var wallCooldown: Float = 0f
    var blastCooldown: Float = 0f
    var frostCooldown: Float = 0f
    private var dashBurstTimer: Float = 0f

    // Duel match state
    var duelPhase: DuelPhase = DuelPhase.INACTIVE
    var roundNumber: Int = 1
    var playerRoundsWon: Int = 0
    var rivalRoundsWon: Int = 0
    var duelPhaseTimer: Float = 0f
    var bannerText: String = ""
    var calloutText: String = ""
    var calloutAlpha: Float = 0f
    var hitFlashAlpha: Float = 0f
    var parryFlashAlpha: Float = 0f
    var hitMarkerAlpha: Float = 0f
    var playerWonMatch: Boolean = false

    // Cinematic Spell Cast State (Explosion sky rings, Cleave freeze-drag, Singularity hold)
    var explosionCharging: Boolean = false
    val explosionTargetPos = Vec3()
    var explosionRings: Int = 0
    private var explosionChargeSec: Float = 0f

    var isCleaveFreeze: Boolean = false
    private var pendingCleaveHangTimer: Float = 0f
    private val pendingCleaveOrigin = Vec3()
    private val pendingCleaveForward = Vec3()
    private val pendingCleavePlaneNormal = Vec3()
    private val pendingCleaveSlideDir = Vec3()

    var heldSingularity: FieldEntity? = null

    var cinematicFovOffset: Float = 0f
    var cinematicIntensity: Float = 0f
    var skyCrimsonDrama: Float = 0f
    var skyCosmicDrama: Float = 0f
    var skyCleaveFreeze: Float = 0f
    var impactFlashAlpha: Float = 0f
    private var hitStopTimer: Float = 0f

    private var particleCursor = 0

    init {
        synchronized(stateLock) {
            rebuildWorld(GameMode.TITLE)
        }
    }

    fun startMode(newMode: GameMode) {
        synchronized(stateLock) {
            paused = false
            rebuildWorld(newMode)
        }
    }

    fun resetCurrentWorld() {
        synchronized(stateLock) {
            if (mode == GameMode.SANDBOX) {
                terrain.resetInstant()
                blocks.clear()
                blocks.addAll(HamletBuilder.buildHamlet(terrain, duelArenaLayout = false))
                projectiles.clear()
                fields.clear()
                lightningBolts.clear()
                clearParticles()
                timeStasisAlpha = 0f
                onSound(SoundCue.WORLD_RESET)
                onHaptic(HapticCue.LIGHT_TICK)
                triggerCallout("MEADOW RESTORED")
            } else if (mode == GameMode.DUEL) {
                rebuildWorld(GameMode.DUEL)
            }
        }
    }

    private fun rebuildWorld(targetMode: GameMode) {
        mode = targetMode
        terrain.resetInstant()
        blocks.clear()
        blocks.addAll(HamletBuilder.buildHamlet(terrain, duelArenaLayout = (targetMode == GameMode.DUEL)))
        projectiles.clear()
        fields.clear()
        lightningBolts.clear()
        shockwaves.clear()
        cleavePlanes.clear()
        clearParticles()
        clearCinematicState()

        castHeld = false
        castHoldTime = 0f
        frostBtnHeld = false
        wardTimer = 0f
        playerFrostTimer = 0f
        dashCooldown = 0f
        wardCooldown = 0f
        wallCooldown = 0f
        blastCooldown = 0f
        frostCooldown = 0f
        timeStasisAlpha = 0f
        cameraShake = 0f
        hitFlashAlpha = 0f
        parryFlashAlpha = 0f
        hitMarkerAlpha = 0f
        calloutAlpha = 0f

        val spawnZ = if (targetMode == GameMode.DUEL) 13.5f else 15.5f
        val groundY = terrain.sampleHeight(0f, spawnZ)
        playerPos.set(0f, groundY + 1.85f, spawnZ)
        playerVel.set(0f, 0f, 0f)
        playerYaw = 0f
        playerPitch = -0.04f
        playerHp = 100

        if (targetMode == GameMode.DUEL) {
            roundNumber = 1
            playerRoundsWon = 0
            rivalRoundsWon = 0
            playerWonMatch = false
            setupDuelRound()
        } else {
            duelPhase = DuelPhase.INACTIVE
            rival.active = false
            bannerText = ""
        }
    }

    private fun setupDuelRound() {
        terrain.resetInstant()
        blocks.clear()
        blocks.addAll(HamletBuilder.buildHamlet(terrain, duelArenaLayout = true))
        projectiles.clear()
        fields.clear()
        lightningBolts.clear()
        clearParticles()

        val pGround = terrain.sampleHeight(0f, 13.5f)
        playerPos.set(0f, pGround + 1.85f, 13.5f)
        playerVel.set(0f, 0f, 0f)
        playerYaw = 0f
        playerPitch = -0.02f
        playerHp = 100
        wardTimer = 0f
        playerFrostTimer = 0f
        dashCooldown = 0f
        wardCooldown = 0f
        wallCooldown = 0f
        blastCooldown = 0f
        frostCooldown = 0f
        castHeld = false
        castHoldTime = 0f
        frostBtnHeld = false

        val rGround = terrain.sampleHeight(0f, -16f)
        rival.resetForRound(rGround)

        duelPhase = DuelPhase.COUNTDOWN
        duelPhaseTimer = 2.4f
        bannerText = "ROUND $roundNumber"
        onSound(SoundCue.ROUND_GONG)
    }

    // ---- Input Controls called from Compose UI ----

    fun selectSandboxSpell(spell: SandboxSpell) {
        synchronized(stateLock) {
            selectedSpell = spell
            castHeld = false
            castHoldTime = 0f
            clearCinematicState()
            staffRecoil = 0.25f
            onHaptic(HapticCue.SPELL_SELECT)
        }
    }

    fun applyLookDelta(dx: Float, dy: Float, sensitivity: Float, invertY: Boolean) {
        synchronized(stateLock) {
            if (mode == GameMode.TITLE || paused || isCleaveFreeze) return
            val scale = 0.0042f * sensitivity
            playerYaw += dx * scale
            val pitchSign = if (invertY) 1f else -1f
            playerPitch = clampf(playerPitch + dy * scale * pitchSign, -1.28f, 1.28f)
        }
    }

    fun onJumpPressed() {
        synchronized(stateLock) {
            jumpHeld = true
            pendingJump = true
        }
    }

    fun onJumpReleased() {
        synchronized(stateLock) {
            jumpHeld = false
        }
    }

    fun onDashTriggered() {
        synchronized(stateLock) {
            pendingDash = true
        }
    }

    fun onCastDown() {
        synchronized(stateLock) {
            if (mode == GameMode.TITLE || paused) return
            if (mode == GameMode.DUEL && duelPhase != DuelPhase.FIGHTING) return

            // If currently in Cleave Freeze, tapping Cast performs an instant dramatic slash!
            if (isCleaveFreeze) {
                commitCleaveLineInternal(-0.65f, -0.35f, 0.65f, 0.35f)
                return
            }

            castHeld = true
            castHoldTime = 0f
            continuousTickTimer = 0f
            chargePulseTimer = 0f

            if (mode == GameMode.SANDBOX) {
                when (selectedSpell) {
                    SandboxSpell.EXPLOSION -> {
                        if (cinematicCastsEnabled) {
                            explosionCharging = true
                            explosionRings = 1
                            explosionChargeSec = 0f
                            explosionTargetPos.set(aimPoint(28f))
                            onSound(SoundCue.RUNE_RING_LOCK)
                            onHaptic(HapticCue.CHARGE_PULSE)
                        } else {
                            castExplosionRune(fromPlayer = true)
                        }
                    }
                    SandboxSpell.SINGULARITY -> {
                        if (cinematicCastsEnabled) {
                            startHeldSingularity()
                        } else {
                            castSingularity()
                        }
                    }
                    SandboxSpell.TORNADO -> castTornado()
                    SandboxSpell.CLEAVE -> {
                        if (cinematicCastsEnabled) {
                            isCleaveFreeze = true
                            castHeld = false
                            onSound(SoundCue.CLEAVE_FREEZE)
                            onHaptic(HapticCue.LIGHT_TICK)
                        } else {
                            castCleave()
                        }
                    }
                    SandboxSpell.GROWTH -> castGrowth()
                    else -> Unit
                }
            }
        }
    }

    fun onCastUp() {
        synchronized(stateLock) {
            if (!castHeld) return
            val held = castHoldTime
            castHeld = false
            castHoldTime = 0f

            if (mode == GameMode.SANDBOX) {
                when (selectedSpell) {
                    SandboxSpell.FIRE -> {
                        val charge = clampf(held / 1.1f, 0.15f, 1f)
                        launchFireball(fromPlayer = true, charge = charge)
                    }
                    SandboxSpell.EXPLOSION -> {
                        if (explosionCharging) {
                            releaseCinematicExplosion()
                        }
                    }
                    SandboxSpell.SINGULARITY -> {
                        if (heldSingularity != null) {
                            releaseHeldSingularity()
                        }
                    }
                    else -> Unit
                }
            } else if (mode == GameMode.DUEL && duelPhase == DuelPhase.FIGHTING) {
                if (held < 0.23f) {
                    castLightning(fromPlayer = true)
                } else {
                    val charge = clampf((held - 0.18f) / 1.0f, 0.2f, 1f)
                    launchFireball(fromPlayer = true, charge = charge)
                }
            }
        }
    }

    /**
     * Called from Compose overlay when the user drags a luminous cut line during Cleave freeze-time.
     * Coordinates are normalized [-1..1] across screen width (x) and height (y, +down).
     */
    fun onCleaveLineCommitted(nx1: Float, ny1: Float, nx2: Float, ny2: Float) {
        synchronized(stateLock) {
            if (!isCleaveFreeze) return
            commitCleaveLineInternal(nx1, ny1, nx2, ny2)
        }
    }

    fun cancelCleaveFreeze() {
        synchronized(stateLock) {
            isCleaveFreeze = false
        }
    }

    fun onDuelWardPressed() {
        synchronized(stateLock) {
            if (mode != GameMode.DUEL || duelPhase != DuelPhase.FIGHTING || paused) return
            if (wardCooldown > 0f) return
            wardTimer = 1.05f
            wardCooldown = 2.6f
            staffRecoil = 0.45f
            onSound(SoundCue.WARD_RAISE)
            onHaptic(HapticCue.LIGHT_TICK)
        }
    }

    fun onDuelWallPressed() {
        synchronized(stateLock) {
            if (mode != GameMode.DUEL || duelPhase != DuelPhase.FIGHTING || paused) return
            if (wallCooldown > 0f) return
            wallCooldown = 4.5f
            raiseWallOfStone(
                origin = playerPos,
                yaw = playerYaw,
                distance = 4.2f
            )
            staffRecoil = 0.55f
            onSound(SoundCue.WALL_RISE)
            onHaptic(HapticCue.HEAVY_BLAST)
        }
    }

    fun onDuelBlastPressed() {
        synchronized(stateLock) {
            if (mode != GameMode.DUEL || duelPhase != DuelPhase.FIGHTING || paused) return
            if (blastCooldown > 0f) return
            blastCooldown = 4.2f
            castExplosionRune(fromPlayer = true)
        }
    }

    fun onDuelFrostHeld(held: Boolean) {
        synchronized(stateLock) {
            frostBtnHeld = held
        }
    }

    // ---- Main 60 FPS Simulation Step ----

    fun update(rawDt: Float) {
        val dt = clampf(rawDt, 0.001f, 0.045f)
        synchronized(stateLock) {
            worldTime += dt
            if (paused) return

            // Smooth title camera circling the sunlit hamlet
            if (mode == GameMode.TITLE) {
                windmillAngle += dt * 0.72f
                updateWindmillSails()
                val orbit = worldTime * 0.14f
                val radius = 21f
                val cx = sin(orbit) * radius
                val cz = cos(orbit) * radius
                val cy = terrain.sampleHeight(cx, cz) + 7.2f + sin(worldTime * 0.4f) * 0.6f
                playerPos.set(cx, cy, cz)
                val targetX = -2f
                val targetZ = -6f
                playerYaw = atan2(targetX - cx, -(targetZ - cz))
                playerPitch = -0.22f
                return
            }

            // Decay visual & cinematic timers
            staffRecoil = max(0f, staffRecoil - dt * 2.8f)
            cameraShake = max(0f, cameraShake - dt * 3.1f)
            hitFlashAlpha = max(0f, hitFlashAlpha - dt * 2.2f)
            parryFlashAlpha = max(0f, parryFlashAlpha - dt * 2.4f)
            hitMarkerAlpha = max(0f, hitMarkerAlpha - dt * 3.2f)
            calloutAlpha = max(0f, calloutAlpha - dt * 1.15f)
            impactFlashAlpha = max(0f, impactFlashAlpha - dt * 2.5f)
            wardTimer = max(0f, wardTimer - dt)
            playerFrostTimer = max(0f, playerFrostTimer - dt)
            dashCooldown = max(0f, dashCooldown - dt)
            wardCooldown = max(0f, wardCooldown - dt)
            wallCooldown = max(0f, wallCooldown - dt)
            blastCooldown = max(0f, blastCooldown - dt)
            frostCooldown = max(0f, frostCooldown - dt)
            dashBurstTimer = max(0f, dashBurstTimer - dt)

            // Update cinematic drama interpolation (letterbox, sky drama, dynamic FOV)
            val cinematicActive = explosionCharging || isCleaveFreeze || heldSingularity != null || pendingCleaveHangTimer > 0f
            cinematicIntensity = lerpf(cinematicIntensity, if (cinematicActive) 1f else 0f, clampf(dt * 7.5f, 0f, 1f))
            skyCrimsonDrama = lerpf(skyCrimsonDrama, if (explosionCharging) clampf(explosionRings / 5f, 0.25f, 1f) else 0f, clampf(dt * 4.5f, 0f, 1f))
            skyCosmicDrama = lerpf(skyCosmicDrama, if (heldSingularity != null) 0.9f else 0f, clampf(dt * 4.5f, 0f, 1f))
            skyCleaveFreeze = lerpf(skyCleaveFreeze, if (isCleaveFreeze || pendingCleaveHangTimer > 0f) 1f else 0f, clampf(dt * 8.5f, 0f, 1f))

            val targetFov = when {
                explosionCharging -> -2.5f - explosionRings * 1.55f
                heldSingularity != null -> -6.5f
                isCleaveFreeze -> -5.0f
                else -> 0f
            }
            cinematicFovOffset = lerpf(cinematicFovOffset, targetFov, clampf(dt * 5.2f, 0f, 1f))

            updateCinematicEffects(dt)

            // Brief anime hit-stop freeze frame on mega impacts
            if (hitStopTimer > 0f) {
                hitStopTimer = max(0f, hitStopTimer - dt)
                return
            }

            // Cleave freeze-time suspends the physical world cleanly so you can draw your cut!
            if (isCleaveFreeze) {
                return
            }

            // Delayed Cleave hang pause before sliced halves shear & slide dramatically apart!
            if (pendingCleaveHangTimer > 0f) {
                pendingCleaveHangTimer -= dt
                if (pendingCleaveHangTimer <= 0f) {
                    executeDelayedCleaveShear()
                }
                return
            }

            // Time spell golden stasis & rewind check
            val isRewinding = (mode == GameMode.SANDBOX && castHeld && selectedSpell == SandboxSpell.TIME)
            timeStasisAlpha = lerpf(timeStasisAlpha, if (isRewinding) 1f else 0f, clampf(dt * 6f, 0f, 1f))
            if (!isRewinding) {
                windmillAngle += dt * 0.85f
            }

            // Handle Duel Round Phase State Machine
            if (mode == GameMode.DUEL) {
                updateDuelPhase(dt)
            }

            // Update Player Movement
            updatePlayer(dt)

            // Handle held/continuous casting
            updateHeldCasting(dt, isRewinding)

            // Update Rival Wizard AI in Duel mode
            if (mode == GameMode.DUEL && rival.active) {
                updateRivalAi(dt)
            }

            // Update Active Spell Fields, Projectiles, Destructible Blocks & Particles
            val physicsDt = if (isRewinding) dt * 0.12f else dt
            updateFields(physicsDt)
            updateProjectiles(physicsDt)
            updateBlocks(physicsDt, isRewinding)
            updateLightningBolts(dt)
            updateParticles(physicsDt)
        }
    }

    private fun updateDuelPhase(dt: Float) {
        when (duelPhase) {
            DuelPhase.COUNTDOWN -> {
                duelPhaseTimer -= dt
                bannerText = when {
                    duelPhaseTimer > 1.6f -> "ROUND $roundNumber"
                    duelPhaseTimer > 0.9f -> "READY"
                    duelPhaseTimer > 0.2f -> "CAST!"
                    else -> ""
                }
                if (duelPhaseTimer <= 0f) {
                    duelPhase = DuelPhase.FIGHTING
                    bannerText = ""
                    onSound(SoundCue.ROUND_GONG)
                }
            }
            DuelPhase.FIGHTING -> {
                if (rival.hp <= 0) {
                    playerRoundsWon++
                    onSound(SoundCue.ROUND_GONG)
                    if (playerRoundsWon >= 2) {
                        duelPhase = DuelPhase.MATCH_OVER
                        playerWonMatch = true
                        bannerText = "VICTORY"
                        onDuelComplete(true)
                    } else {
                        duelPhase = DuelPhase.ROUND_OVER
                        duelPhaseTimer = 2.4f
                        bannerText = "ROUND WON"
                    }
                } else if (playerHp <= 0) {
                    rivalRoundsWon++
                    onSound(SoundCue.ROUND_GONG)
                    if (rivalRoundsWon >= 2) {
                        duelPhase = DuelPhase.MATCH_OVER
                        playerWonMatch = false
                        bannerText = "DEFEATED"
                        onDuelComplete(false)
                    } else {
                        duelPhase = DuelPhase.ROUND_OVER
                        duelPhaseTimer = 2.4f
                        bannerText = "RIVAL TAKES ROUND"
                    }
                }
            }
            DuelPhase.ROUND_OVER -> {
                duelPhaseTimer -= dt
                if (duelPhaseTimer <= 0f) {
                    roundNumber++
                    setupDuelRound()
                }
            }
            else -> Unit
        }
    }

    private fun updatePlayer(dt: Float) {
        val fwd = Vec3(sin(playerYaw), 0f, -cos(playerYaw))
        val right = rightFromYaw(playerYaw)

        val moveX = right.x * moveInputX + fwd.x * moveInputY
        val moveZ = right.z * moveInputX + fwd.z * moveInputY
        val moveMag = sqrt(moveX * moveX + moveZ * moveZ)

        val chillMult = if (playerFrostTimer > 0f || terrain.isFrozenAt(playerPos.x, playerPos.z)) 0.56f else 1f
        val maxSpeed = 8.4f * chillMult

        if (dashBurstTimer <= 0f) {
            val targetVx = if (moveMag > 0.05f) (moveX / max(1f, moveMag)) * maxSpeed else 0f
            val targetVz = if (moveMag > 0.05f) (moveZ / max(1f, moveMag)) * maxSpeed else 0f
            val accel = if (playerGrounded) 11f else 4.2f
            playerVel.x = lerpf(playerVel.x, targetVx, clampf(dt * accel, 0f, 1f))
            playerVel.z = lerpf(playerVel.z, targetVz, clampf(dt * accel, 0f, 1f))
        }

        // Jump
        if (pendingJump) {
            pendingJump = false
            if (playerGrounded) {
                playerVel.y = 8.6f
                playerGrounded = false
                onSound(SoundCue.JUMP)
            }
        }

        // Dash & Vertical Dash (Jump held + Dash -> launch straight skyward!)
        if (pendingDash) {
            pendingDash = false
            if (dashCooldown <= 0f) {
                dashCooldown = 1.35f
                dashBurstTimer = 0.24f
                if (jumpHeld) {
                    // Authentic Small Magic Vertical Dash!
                    playerVel.y = 14.8f
                    playerGrounded = false
                    triggerCallout("VERTICAL DASH")
                } else {
                    val dirX = if (moveMag > 0.1f) moveX / moveMag else fwd.x
                    val dirZ = if (moveMag > 0.1f) moveZ / moveMag else fwd.z
                    playerVel.x = dirX * 21.5f
                    playerVel.z = dirZ * 21.5f
                    if (playerGrounded) playerVel.y = 3.2f
                }
                onSound(SoundCue.DASH)
                onHaptic(HapticCue.DASH_BURST)
                spawnBurst(Vec3(playerPos.x, playerPos.y - 1.1f, playerPos.z), 10, 0.72f, 0.94f, 0.88f, 4.5f)
            }
        }

        // Gravity & integrate
        playerVel.y -= 21.5f * dt
        playerPos.x = clampf(playerPos.x + playerVel.x * dt, -38f, 38f)
        playerPos.z = clampf(playerPos.z + playerVel.z * dt, -38f, 38f)
        playerPos.y += playerVel.y * dt

        // Ground collision (including standing atop Stone Walls!)
        var floorY = terrain.sampleHeight(playerPos.x, playerPos.z)
        val feetY = playerPos.y - 1.85f
        for (b in blocks) {
            if (!b.alive) continue
            val halfX = b.scale.x * 0.55f + 0.35f
            val halfZ = b.scale.z * 0.55f + 0.35f
            if (abs(playerPos.x - b.pos.x) < halfX && abs(playerPos.z - b.pos.z) < halfZ) {
                val topY = b.pos.y + b.scale.y * 0.5f
                if (feetY >= topY - 0.65f && playerVel.y <= 0.5f) {
                    if (topY > floorY) floorY = topY
                } else if (feetY < topY - 0.65f && playerPos.y > b.pos.y - b.scale.y * 0.5f) {
                    // Gentle push-out horizontally from walls
                    val dx = playerPos.x - b.pos.x
                    val dz = playerPos.z - b.pos.z
                    if (abs(dx) > abs(dz)) {
                        playerPos.x = b.pos.x + (if (dx >= 0f) halfX else -halfX)
                    } else {
                        playerPos.z = b.pos.z + (if (dz >= 0f) halfZ else -halfZ)
                    }
                }
            }
        }

        if (playerPos.y <= floorY + 1.85f) {
            playerPos.y = floorY + 1.85f
            playerVel.y = 0f
            playerGrounded = true
        } else {
            playerGrounded = false
        }

        if (playerGrounded && moveMag > 0.1f) {
            walkBobTime += dt * (7.5f * chillMult)
        }
    }

    private fun updateHeldCasting(dt: Float, isRewinding: Boolean) {
        if (castHeld) {
            castHoldTime += dt
            continuousTickTimer += dt

            // Subtle rising charge haptic for Fireball
            val chargingFire = (mode == GameMode.SANDBOX && selectedSpell == SandboxSpell.FIRE) ||
                (mode == GameMode.DUEL && duelPhase == DuelPhase.FIGHTING && castHoldTime > 0.23f)
            if (chargingFire) {
                chargePulseTimer += dt
                if (chargePulseTimer > 0.28f) {
                    chargePulseTimer = 0f
                    onHaptic(HapticCue.CHARGE_PULSE)
                }
            }

            if (mode == GameMode.SANDBOX) {
                when (selectedSpell) {
                    SandboxSpell.EXPLOSION -> if (explosionCharging) {
                        explosionChargeSec += dt
                        // Smoothly track aim point across meadow while charging
                        val aimed = aimPoint(28f)
                        explosionTargetPos.x = lerpf(explosionTargetPos.x, aimed.x, clampf(dt * 9f, 0f, 1f))
                        explosionTargetPos.y = lerpf(explosionTargetPos.y, aimed.y, clampf(dt * 9f, 0f, 1f))
                        explosionTargetPos.z = lerpf(explosionTargetPos.z, aimed.z, clampf(dt * 9f, 0f, 1f))

                        val targetRings = (1 + (explosionChargeSec / 0.44f).toInt()).coerceIn(1, 5)
                        if (targetRings > explosionRings) {
                            explosionRings = targetRings
                            onSound(SoundCue.RUNE_RING_LOCK)
                            onHaptic(HapticCue.CHARGE_PULSE)
                            cameraShake = max(cameraShake, 0.12f + explosionRings * 0.04f)
                        }
                        if (Random.nextFloat() < 0.72f) {
                            val a = Random.nextFloat() * 6.28f
                            val rad = 1.5f + Random.nextFloat() * (2.2f + explosionRings * 0.7f)
                            spawnParticle(
                                pos = Vec3(explosionTargetPos.x + cos(a) * rad, explosionTargetPos.y + 0.25f, explosionTargetPos.z + sin(a) * rad),
                                vel = Vec3(-cos(a) * 1.6f, 6.5f + explosionRings * 1.4f, -sin(a) * 1.6f),
                                size = 0.24f,
                                r = 1.0f, g = 0.68f, b = 0.22f,
                                gravity = 1.2f,
                                maxAge = 0.75f
                            )
                        }
                    }
                    SandboxSpell.SINGULARITY -> {
                        val s = heldSingularity
                        if (s != null && s.alive) {
                            val fwd = forwardFromYawPitch(playerYaw, playerPitch)
                            val desired = playerPos + fwd * 12.5f
                            desired.y = max(desired.y, terrain.sampleHeight(desired.x, desired.z) + 3.4f)
                            s.pos.x = lerpf(s.pos.x, desired.x, clampf(dt * 5.5f, 0f, 1f))
                            s.pos.y = lerpf(s.pos.y, desired.y, clampf(dt * 5.5f, 0f, 1f))
                            s.pos.z = lerpf(s.pos.z, desired.z, clampf(dt * 5.5f, 0f, 1f))
                            s.radius = clampf(10.5f + castHoldTime * 3.8f, 10.5f, 22f)
                            s.maxAge = s.age + 1.0f // Keep alive while held
                            cameraShake = max(cameraShake, 0.14f)
                        }
                    }
                    SandboxSpell.FROST -> if (continuousTickTimer >= 0.08f) {
                        continuousTickTimer = 0f
                        channelFrost(fromPlayer = true)
                    }
                    SandboxSpell.WIND -> if (continuousTickTimer >= 0.08f) {
                        continuousTickTimer = 0f
                        channelWind()
                    }
                    SandboxSpell.GROWTH -> if (continuousTickTimer >= 0.36f) {
                        continuousTickTimer = 0f
                        castGrowth()
                    }
                    SandboxSpell.TIME -> {
                        terrain.rewindStep(dt)
                        if (continuousTickTimer >= 0.22f) {
                            continuousTickTimer = 0f
                            onSound(SoundCue.TIME_REWIND)
                            spawnBurst(aimPoint(6f), 6, 0.98f, 0.84f, 0.36f, 2.2f)
                        }
                    }
                    else -> Unit
                }
            }
        }

        // Duel Frost dedicated button
        if (mode == GameMode.DUEL && duelPhase == DuelPhase.FIGHTING && frostBtnHeld && frostCooldown <= 0f) {
            continuousTickTimer += dt
            if (continuousTickTimer >= 0.09f) {
                continuousTickTimer = 0f
                channelFrost(fromPlayer = true)
            }
        }
    }

    // ---- Spells Implementation ----

    private fun staffMuzzlePos(): Vec3 {
        val fwd = forwardFromYawPitch(playerYaw, playerPitch)
        val right = rightFromYaw(playerYaw)
        return playerPos + fwd * 1.15f + right * 0.42f + Vec3(0f, -0.18f, 0f)
    }

    private fun aimPoint(maxDist: Float): Vec3 {
        val fwd = forwardFromYawPitch(playerYaw, playerPitch)
        var t = 1.2f
        while (t <= maxDist) {
            val p = playerPos + fwd * t
            val gy = terrain.sampleHeight(p.x, p.z)
            if (p.y <= gy + 0.15f) {
                return Vec3(p.x, gy, p.z)
            }
            for (b in blocks) {
                if (b.alive && p.distSqTo(b.pos) < b.radius() * b.radius()) {
                    return p
                }
            }
            t += 0.65f
        }
        val end = playerPos + fwd * maxDist
        return Vec3(end.x, max(end.y, terrain.sampleHeight(end.x, end.z)), end.z)
    }

    private fun launchFireball(fromPlayer: Boolean, charge: Float) {
        val origin: Vec3
        val dir: Vec3
        if (fromPlayer) {
            origin = staffMuzzlePos()
            dir = forwardFromYawPitch(playerYaw, playerPitch)
            staffRecoil = 0.55f + charge * 0.35f
            onSound(SoundCue.FIRE_CHARGE_RELEASE)
            onHaptic(HapticCue.LIGHT_TICK)
        } else {
            origin = Vec3(rival.pos.x, rival.pos.y + 1.5f, rival.pos.z)
            val target = Vec3(playerPos.x, playerPos.y - 0.25f, playerPos.z)
            dir = (target - origin).normalized()
            onSound(SoundCue.FIRE_CHARGE_RELEASE)
        }
        val speed = 22f + charge * 13f
        val radius = 0.38f + charge * 0.55f
        val dmg = (15f + charge * 21f).toInt()
        projectiles.add(
            ProjectileEntity(
                kind = ProjectileKind.FIREBALL,
                pos = origin,
                vel = dir * speed,
                radius = radius,
                damage = dmg,
                fromPlayer = fromPlayer,
                power = 0.7f + charge * 1.25f
            )
        )
        spawnBurst(origin, 10, 1.0f, 0.52f, 0.16f, 4.5f)
    }

    private fun castLightning(fromPlayer: Boolean) {
        val start: Vec3
        val end: Vec3
        if (fromPlayer) {
            start = staffMuzzlePos()
            val fwd = forwardFromYawPitch(playerYaw, playerPitch)
            var hitRival = false
            var hitPoint = aimPoint(34f)

            // Generous ray-sphere check against Rival Wizard
            if (rival.active) {
                val rCenter = Vec3(rival.pos.x, rival.pos.y + 1.2f, rival.pos.z)
                val toRival = rCenter - playerPos
                val proj = toRival.dot(fwd)
                if (proj > 0.5f && proj < 34f) {
                    val closest = playerPos + fwd * proj
                    if (closest.distTo(rCenter) < 1.85f) {
                        hitPoint = rCenter
                        hitRival = true
                    }
                }
            }
            end = hitPoint
            staffRecoil = 0.6f
            onSound(SoundCue.LIGHTNING)
            onHaptic(HapticCue.LIGHTNING_SNAP)

            if (hitRival) {
                if (rival.wardTimer > 0f) {
                    triggerCallout("WARDED!")
                    spawnBurst(end, 14, 0.45f, 0.90f, 1.0f, 5f)
                } else {
                    val wasCharging = rival.action == RivalAiAction.CHARGING_FIRE
                    rival.hp = max(0, rival.hp - 13)
                    rival.hitFlashTimer = 0.3f
                    hitMarkerAlpha = 1f
                    onSound(SoundCue.HIT_CONFIRM)
                    if (wasCharging) {
                        rival.action = RivalAiAction.STUNNED
                        rival.actionTimer = 0.95f
                        triggerCallout("INTERRUPTED!")
                    }
                    spawnBurst(end, 18, 1.0f, 0.92f, 0.45f, 6.5f)
                }
            } else {
                // Shock nearby blocks at impact
                applyRadialImpulse(end, radius = 3.2f, strength = 10f, ignite = false)
                spawnBurst(end, 12, 1.0f, 0.92f, 0.45f, 5f)
            }
        } else {
            start = Vec3(rival.pos.x, rival.pos.y + 1.55f, rival.pos.z)
            val jitter = Vec3((Random.nextFloat() - 0.5f) * 1.1f, (Random.nextFloat() - 0.5f) * 0.6f, (Random.nextFloat() - 0.5f) * 1.1f)
            end = playerPos + jitter
            onSound(SoundCue.LIGHTNING)
            if (end.distTo(playerPos) < 1.35f) {
                damagePlayer(10, canParry = false)
            }
        }

        // Generate jagged lightning bolt vertices
        val pts = ArrayList<Vec3>(9)
        for (i in 0..8) {
            val t = i / 8f
            val px = lerpf(start.x, end.x, t)
            val py = lerpf(start.y, end.y, t)
            val pz = lerpf(start.z, end.z, t)
            val amp = if (i == 0 || i == 8) 0f else 0.48f
            pts.add(
                Vec3(
                    px + (Random.nextFloat() - 0.5f) * amp,
                    py + (Random.nextFloat() - 0.5f) * amp,
                    pz + (Random.nextFloat() - 0.5f) * amp
                )
            )
        }
        lightningBolts.add(LightningBoltFx(pts, 1.0f, 0.93f, 0.46f))
    }

    private fun channelFrost(fromPlayer: Boolean) {
        val origin = if (fromPlayer) staffMuzzlePos() else Vec3(rival.pos.x, rival.pos.y + 1.35f, rival.pos.z)
        val dir = if (fromPlayer) {
            forwardFromYawPitch(playerYaw, playerPitch)
        } else {
            (playerPos - origin).normalized()
        }

        if (fromPlayer) {
            onSound(SoundCue.FROST_PULSE)
            staffRecoil = max(staffRecoil, 0.14f)
        }

        // Spray icy particles forward
        for (i in 0 until 5) {
            val spread = Vec3(
                (Random.nextFloat() - 0.5f) * 2.2f,
                (Random.nextFloat() - 0.5f) * 1.6f,
                (Random.nextFloat() - 0.5f) * 2.2f
            )
            spawnParticle(
                pos = origin + dir * 0.4f,
                vel = dir * 13.5f + spread,
                size = 0.28f + Random.nextFloat() * 0.22f,
                r = 0.55f, g = 0.90f, b = 1.0f,
                gravity = -2.0f,
                maxAge = 0.55f
            )
        }

        // Freeze terrain & blocks along cone
        val hitPt = if (fromPlayer) aimPoint(12f) else (origin + dir * 7.5f)
        terrain.applyFrost(hitPt.x, hitPt.z, radius = 3.4f, amount = 0.34f)

        for (b in blocks) {
            if (!b.alive) continue
            if (b.pos.distSqTo(hitPt) < 13f) {
                b.frostTimer = 7.0f
                b.burnTimer = max(0f, b.burnTimer - 3f)
            }
        }

        if (fromPlayer && rival.active) {
            val rCenter = Vec3(rival.pos.x, rival.pos.y + 1.1f, rival.pos.z)
            if (rCenter.distTo(origin) < 12.5f && (rCenter - origin).normalized().dot(dir) > 0.78f) {
                rival.frostTimer = 2.6f
                rival.hp = max(0, rival.hp - 2)
                hitMarkerAlpha = 0.7f
            }
        } else if (!fromPlayer) {
            if (playerPos.distTo(origin) < 11f) {
                playerFrostTimer = 2.4f
                damagePlayer(2, canParry = false)
            }
        }
    }

    private fun channelWind() {
        val origin = staffMuzzlePos()
        val dir = forwardFromYawPitch(playerYaw, playerPitch)
        staffRecoil = max(staffRecoil, 0.2f)
        onSound(SoundCue.WIND_WHOOSH)

        for (i in 0 until 6) {
            val spread = Vec3(
                (Random.nextFloat() - 0.5f) * 3.5f,
                (Random.nextFloat() - 0.5f) * 2.5f,
                (Random.nextFloat() - 0.5f) * 3.5f
            )
            spawnParticle(
                pos = origin + dir * 0.9f,
                vel = dir * 21f + spread,
                size = 0.22f,
                r = 0.84f, g = 0.97f, b = 0.91f,
                gravity = 0.5f,
                maxAge = 0.45f
            )
        }

        for (b in blocks) {
            if (!b.alive) continue
            val toB = b.pos - playerPos
            val dist = toB.length()
            if (dist in 1.0f..17.0f) {
                val align = toB.dot(dir) / dist
                if (align > 0.72f) {
                    val force = (1f - dist / 17f) * 16.5f / max(0.5f, b.mass)
                    b.disturbed = true
                    b.vel.x += dir.x * force * 0.28f
                    b.vel.y += (dir.y + 0.45f) * force * 0.25f
                    b.vel.z += dir.z * force * 0.28f
                    b.angVelX += (Random.nextFloat() - 0.5f) * 3.2f
                    b.angVelZ += (Random.nextFloat() - 0.5f) * 3.2f
                }
            }
        }
    }

    private fun castGrowth() {
        val target = aimPoint(20f)
        terrain.applyBloom(target.x, target.z, radius = 4.2f)
        staffRecoil = 0.35f
        onSound(SoundCue.GROWTH_CHIME)
        onHaptic(HapticCue.LIGHT_TICK)

        // Cap grown blocks so frame rate stays locked at 60 FPS
        val grownCount = blocks.count { it.isGrown && it.alive }
        if (grownCount < 48) {
            HamletBuilder.addTree(
                out = blocks,
                terrain = terrain,
                wx = target.x + (Random.nextFloat() - 0.5f) * 1.4f,
                wz = target.z + (Random.nextFloat() - 0.5f) * 1.4f,
                scaleFactor = 0.72f + Random.nextFloat() * 0.55f,
                isPine = Random.nextBoolean(),
                isGrown = true
            )
        }
        spawnBurst(Vec3(target.x, target.y + 0.8f, target.z), 16, 0.32f, 0.88f, 0.42f, 5.2f)
    }

    private fun castExplosionRune(fromPlayer: Boolean) {
        val target = if (fromPlayer) {
            aimPoint(22f)
        } else {
            val gy = terrain.sampleHeight(playerPos.x, playerPos.z)
            Vec3(playerPos.x, gy, playerPos.z)
        }
        fields.add(
            FieldEntity(
                kind = FieldKind.EXPLOSION_FUSE,
                pos = Vec3(target.x, target.y + 0.14f, target.z),
                radius = 4.8f,
                maxAge = 0.72f,
                fromPlayer = fromPlayer
            )
        )
        if (fromPlayer) {
            staffRecoil = 0.48f
            onHaptic(HapticCue.LIGHT_TICK)
        }
        onSound(SoundCue.WARD_RAISE)
    }

    private fun castSingularity() {
        val fwd = forwardFromYawPitch(playerYaw, playerPitch)
        val spot = playerPos + fwd * 11.5f
        spot.y = max(spot.y, terrain.sampleHeight(spot.x, spot.z) + 3.2f)
        fields.add(
            FieldEntity(
                kind = FieldKind.SINGULARITY,
                pos = spot,
                radius = 12.5f,
                maxAge = 4.6f,
                fromPlayer = true
            )
        )
        staffRecoil = 0.62f
        onSound(SoundCue.SINGULARITY_OPEN)
        onHaptic(HapticCue.HEAVY_BLAST)
    }

    private fun castTornado() {
        val spot = aimPoint(14f)
        val fwd = Vec3(sin(playerYaw), 0f, -cos(playerYaw))
        fields.add(
            FieldEntity(
                kind = FieldKind.TORNADO,
                pos = Vec3(spot.x, spot.y, spot.z),
                vel = fwd * 3.2f,
                radius = 8.5f,
                maxAge = 6.2f,
                fromPlayer = true
            )
        )
        staffRecoil = 0.55f
        onSound(SoundCue.TORNADO_HOWL)
        onHaptic(HapticCue.CHARGE_PULSE)
    }

    private fun castCleave() {
        val origin = staffMuzzlePos()
        val dir = forwardFromYawPitch(playerYaw, playerPitch)
        projectiles.add(
            ProjectileEntity(
                kind = ProjectileKind.CLEAVE_ARC,
                pos = origin + dir * 0.8f,
                vel = dir * 34f,
                radius = 3.2f,
                damage = 0,
                fromPlayer = true,
                yaw = playerYaw,
                lifetime = 0.85f
            )
        )
        terrain.applyCleaveLine(playerPos.x, playerPos.z, dir.x, dir.z, maxLen = 26f)
        staffRecoil = 0.85f
        cameraShake = max(cameraShake, 0.45f)
        onSound(SoundCue.CLEAVE_SLASH)
        onHaptic(HapticCue.CLEAVE_SLICE)
        spawnBurst(origin + dir * 2.2f, 16, 1.0f, 0.94f, 0.68f, 6.0f)
    }

    private fun raiseWallOfStone(origin: Vec3, yaw: Float, distance: Float) {
        val fwd = Vec3(sin(yaw), 0f, -cos(yaw))
        val right = rightFromYaw(yaw)
        val center = Vec3(origin.x + fwd.x * distance, 0f, origin.z + fwd.z * distance)
        val baseY = terrain.sampleHeight(center.x, center.z)

        for (col in -1..1) {
            for (row in 0..1) {
                val wx = center.x + right.x * (col * 1.45f)
                val wz = center.z + right.z * (col * 1.45f)
                val wy = baseY + 0.72f + row * 1.38f
                val b = DestructibleBlock(
                    homePos = Vec3(wx, wy, wz),
                    scale = Vec3(1.42f, 1.36f, 0.88f),
                    baseR = 0.76f, baseG = 0.72f, baseB = 0.64f,
                    mass = 1.6f,
                    isTemporaryWall = true
                )
                b.rotY = -yaw * (180f / PI.toFloat())
                blocks.add(b)
            }
        }
        spawnBurst(Vec3(center.x, baseY + 0.6f, center.z), 14, 0.80f, 0.75f, 0.64f, 4.5f)
    }

    // ---- Reactive AI Rival Wizard ----

    private fun updateRivalAi(dt: Float) {
        rival.hitFlashTimer = max(0f, rival.hitFlashTimer - dt)
        rival.wardTimer = max(0f, rival.wardTimer - dt)
        rival.frostTimer = max(0f, rival.frostTimer - dt)
        rival.dashCooldown = max(0f, rival.dashCooldown - dt)
        rival.wallCooldown = max(0f, rival.wallCooldown - dt)
        rival.wardCooldown = max(0f, rival.wardCooldown - dt)

        val toPlayer = Vec3(playerPos.x - rival.pos.x, 0f, playerPos.z - rival.pos.z)
        val dist = max(0.01f, toPlayer.length())
        rival.yaw = atan2(toPlayer.x, -toPlayer.z)

        if (duelPhase != DuelPhase.FIGHTING) return

        rival.bobPhase += dt * 5f
        val chillMult = if (rival.frostTimer > 0f) 0.48f else 1f

        // React defensively to incoming player fireballs (Ward or Dash!)
        for (p in projectiles) {
            if (p.alive && p.fromPlayer && p.kind == ProjectileKind.FIREBALL) {
                val d = p.pos.distTo(Vec3(rival.pos.x, rival.pos.y + 1.2f, rival.pos.z))
                if (d < 7.5f && rival.wardCooldown <= 0f && rival.action != RivalAiAction.STUNNED) {
                    rival.wardTimer = 0.65f
                    rival.wardCooldown = 4.6f
                    onSound(SoundCue.WARD_RAISE)
                } else if (d < 10.5f && rival.dashCooldown <= 0f && rival.action != RivalAiAction.STUNNED) {
                    rival.dashCooldown = 3.2f
                    rival.strafeDir = -rival.strafeDir
                    val perpX = -toPlayer.z / dist
                    val perpZ = toPlayer.x / dist
                    rival.vel.x = perpX * rival.strafeDir * 14f
                    rival.vel.z = perpZ * rival.strafeDir * 14f
                    onSound(SoundCue.DASH)
                }
            }
        }

        // State machine
        when (rival.action) {
            RivalAiAction.STUNNED -> {
                rival.actionTimer -= dt
                if (rival.actionTimer <= 0f) {
                    rival.action = RivalAiAction.STRAFE
                    rival.decisionCooldown = 0.55f
                }
            }
            RivalAiAction.CHARGING_FIRE -> {
                rival.actionTimer += dt
                if (rival.actionTimer >= rival.chargeDuration) {
                    launchFireball(fromPlayer = false, charge = 0.72f)
                    rival.action = RivalAiAction.STRAFE
                    rival.decisionCooldown = 0.9f + Random.nextFloat() * 0.6f
                }
            }
            RivalAiAction.CHANNELING_FROST -> {
                rival.actionTimer -= dt
                if ((rival.actionTimer * 10f).toInt() % 2 == 0) {
                    channelFrost(fromPlayer = false)
                }
                if (rival.actionTimer <= 0f) {
                    rival.action = RivalAiAction.STRAFE
                    rival.decisionCooldown = 1.0f
                }
            }
            RivalAiAction.STRAFE -> {
                val perpX = -toPlayer.z / dist
                val perpZ = toPlayer.x / dist
                val desiredDist = 13.5f
                val radial = clampf((dist - desiredDist) * 0.25f, -1f, 1f)
                val speed = 5.4f * chillMult
                val targetVx = (perpX * rival.strafeDir * 0.8f + (toPlayer.x / dist) * radial) * speed
                val targetVz = (perpZ * rival.strafeDir * 0.8f + (toPlayer.z / dist) * radial) * speed
                rival.vel.x = lerpf(rival.vel.x, targetVx, clampf(dt * 5f, 0f, 1f))
                rival.vel.z = lerpf(rival.vel.z, targetVz, clampf(dt * 5f, 0f, 1f))

                rival.decisionCooldown -= dt
                if (rival.decisionCooldown <= 0f) {
                    if (Random.nextFloat() < 0.35f) rival.strafeDir = -rival.strafeDir
                    val roll = Random.nextFloat()
                    when {
                        roll < 0.42f -> {
                            rival.action = RivalAiAction.CHARGING_FIRE
                            rival.actionTimer = 0f
                            rival.chargeDuration = 0.95f + Random.nextFloat() * 0.4f
                        }
                        roll < 0.60f -> {
                            castLightning(fromPlayer = false)
                            rival.decisionCooldown = 1.15f
                        }
                        roll < 0.76f -> {
                            castExplosionRune(fromPlayer = false)
                            rival.decisionCooldown = 1.35f
                        }
                        roll < 0.88f && dist < 11.5f -> {
                            rival.action = RivalAiAction.CHANNELING_FROST
                            rival.actionTimer = 0.75f
                        }
                        rival.wallCooldown <= 0f -> {
                            rival.wallCooldown = 6.5f
                            raiseWallOfStone(rival.pos, rival.yaw, distance = 3.8f)
                            onSound(SoundCue.WALL_RISE)
                            rival.decisionCooldown = 1.1f
                        }
                        else -> {
                            rival.decisionCooldown = 0.75f
                        }
                    }
                }
            }
        }

        // Apply rival movement & clamp inside meadow duel ring
        rival.pos.x = clampf(rival.pos.x + rival.vel.x * dt, -22f, 22f)
        rival.pos.z = clampf(rival.pos.z + rival.vel.z * dt, -22f, 22f)
        rival.pos.y = terrain.sampleHeight(rival.pos.x, rival.pos.z)
        rival.vel.x *= (1f - dt * 1.4f)
        rival.vel.z *= (1f - dt * 1.4f)
    }

    // ---- Physics & Spell Entity Updates ----

    private fun updateFields(dt: Float) {
        val it = fields.iterator()
        while (it.hasNext()) {
            val f = it.next()
            f.age += dt
            when (f.kind) {
                FieldKind.EXPLOSION_FUSE -> {
                    if (f.age >= f.maxAge) {
                        detonateExplosion(f.pos, radius = f.radius, strength = 22f, damage = 26, fromPlayer = f.fromPlayer)
                        f.alive = false
                    }
                }
                FieldKind.SINGULARITY -> {
                    // Vacuum blocks & debris into swirling orbit!
                    for (b in blocks) {
                        if (!b.alive) continue
                        val toCore = f.pos - b.pos
                        val d = toCore.length()
                        if (d in 0.4f..f.radius) {
                            b.disturbed = true
                            val pull = (1f - d / f.radius) * 32f * dt / max(0.55f, b.mass)
                            val nx = toCore.x / d
                            val ny = toCore.y / d
                            val nz = toCore.z / d
                            // Inward pull + tangential swirl
                            b.vel.x += (nx * pull - nz * pull * 0.45f)
                            b.vel.y += (ny * pull + 4.5f * dt)
                            b.vel.z += (nz * pull + nx * pull * 0.45f)
                            b.angVelY += 4f * dt
                        }
                    }
                    if (Random.nextFloat() < 0.7f) {
                        val a = Random.nextFloat() * 6.28f
                        val r = 2.5f + Random.nextFloat() * 3.5f
                        val pPos = Vec3(f.pos.x + cos(a) * r, f.pos.y + (Random.nextFloat() - 0.5f) * 2.5f, f.pos.z + sin(a) * r)
                        spawnParticle(pPos, (f.pos - pPos) * 1.6f, 0.24f, 0.72f, 0.35f, 1.0f, 0f, 0.5f)
                    }
                    if (f.age >= f.maxAge) {
                        // Violent outward implosion burst!
                        applyRadialImpulse(f.pos, radius = f.radius, strength = 24f, ignite = false)
                        cameraShake = max(cameraShake, 0.6f)
                        onSound(SoundCue.EXPLOSION)
                        onHaptic(HapticCue.HEAVY_BLAST)
                        spawnBurst(f.pos, 26, 0.78f, 0.44f, 1.0f, 12f)
                        f.alive = false
                    }
                }
                FieldKind.TORNADO -> {
                    // Wander across the sunlit meadow lifting blocks into a spiraling column
                    f.pos.x = clampf(f.pos.x + (f.vel.x + sin(worldTime * 1.7f) * 1.8f) * dt, -28f, 28f)
                    f.pos.z = clampf(f.pos.z + (f.vel.z + cos(worldTime * 1.3f) * 1.8f) * dt, -28f, 28f)
                    f.pos.y = terrain.sampleHeight(f.pos.x, f.pos.z)

                    for (b in blocks) {
                        if (!b.alive) continue
                        val dx = f.pos.x - b.pos.x
                        val dz = f.pos.z - b.pos.z
                        val hDist = sqrt(dx * dx + dz * dz)
                        if (hDist < f.radius && b.pos.y < f.pos.y + 14f) {
                            b.disturbed = true
                            val inv = 1f / max(0.35f, hDist)
                            val pull = (1f - hDist / f.radius) * 22f * dt
                            val swirl = 26f * dt
                            b.vel.x += (dx * inv * pull - dz * inv * swirl)
                            b.vel.z += (dz * inv * pull + dx * inv * swirl)
                            b.vel.y += 18.5f * dt
                            b.angVelX += 3f * dt
                            b.angVelZ += 3f * dt
                        }
                    }
                    if (Random.nextFloat() < 0.8f) {
                        val a = worldTime * 9f + Random.nextFloat() * 6.28f
                        val h = Random.nextFloat() * 8.5f
                        val r = 0.7f + h * 0.38f
                        spawnParticle(
                            Vec3(f.pos.x + cos(a) * r, f.pos.y + h, f.pos.z + sin(a) * r),
                            Vec3(-sin(a) * 5f, 3.5f, cos(a) * 5f),
                            0.28f, 0.78f, 0.94f, 0.96f, 0f, 0.45f
                        )
                    }
                    if (f.age >= f.maxAge) f.alive = false
                }
            }
            if (!f.alive) it.remove()
        }
    }

    private fun updateProjectiles(dt: Float) {
        val it = projectiles.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.lifetime -= dt
            if (p.lifetime <= 0f) {
                p.alive = false
                it.remove()
                continue
            }

            if (p.kind == ProjectileKind.FIREBALL) {
                p.vel.y -= 3.2f * dt
            }
            p.pos.x += p.vel.x * dt
            p.pos.y += p.vel.y * dt
            p.pos.z += p.vel.z * dt

            if (p.kind == ProjectileKind.FIREBALL) {
                if (Random.nextFloat() < 0.75f) {
                    spawnParticle(
                        p.pos.copyVec(),
                        Vec3((Random.nextFloat() - 0.5f) * 2f, 1.5f, (Random.nextFloat() - 0.5f) * 2f),
                        p.radius * 0.55f, 1.0f, 0.52f, 0.14f, 1.2f, 0.35f
                    )
                }

                // Check Player Ward Reflection or Hit!
                if (!p.fromPlayer && p.pos.distTo(playerPos) < p.radius + 1.35f) {
                    if (wardTimer > 0f) {
                        if (wardTimer > 0.55f) {
                            // PERFECT PARRY: reflect fireball straight back at the rival!
                            p.fromPlayer = true
                            val backDir = (Vec3(rival.pos.x, rival.pos.y + 1.3f, rival.pos.z) - p.pos).normalized()
                            p.vel.set(backDir * (p.vel.length() * 1.4f))
                            p.damage = (p.damage * 1.25f).toInt()
                            p.lifetime = 3.5f
                            parryFlashAlpha = 1f
                            triggerCallout("REFLECTED!")
                            onSound(SoundCue.WARD_PARRY)
                            onHaptic(HapticCue.WARD_PARRY)
                            spawnBurst(p.pos, 20, 0.52f, 0.94f, 1.0f, 7f)
                            continue
                        } else {
                            // Standard Ward Block
                            parryFlashAlpha = 0.55f
                            triggerCallout("BLOCKED")
                            onSound(SoundCue.WARD_PARRY)
                            spawnBurst(p.pos, 14, 0.52f, 0.94f, 1.0f, 5f)
                            p.alive = false
                        }
                    } else {
                        damagePlayer(p.damage, canParry = false)
                        detonateExplosion(p.pos, radius = 3.6f * p.power, strength = 13f * p.power, damage = 0, fromPlayer = false)
                        p.alive = false
                    }
                }

                // Check Rival Hit!
                if (p.alive && p.fromPlayer && rival.active) {
                    val rCenter = Vec3(rival.pos.x, rival.pos.y + 1.2f, rival.pos.z)
                    if (p.pos.distTo(rCenter) < p.radius + 1.35f) {
                        if (rival.wardTimer > 0f) {
                            p.fromPlayer = false
                            val back = (playerPos - p.pos).normalized()
                            p.vel.set(back * 24f)
                            p.lifetime = 3.2f
                            rival.wardTimer = 0f
                            triggerCallout("RIVAL PARRIED!")
                            onSound(SoundCue.WARD_PARRY)
                            continue
                        } else {
                            rival.hp = max(0, rival.hp - p.damage)
                            rival.hitFlashTimer = 0.35f
                            hitMarkerAlpha = 1f
                            onSound(SoundCue.HIT_CONFIRM)
                            detonateExplosion(p.pos, radius = 4.2f * p.power, strength = 14f * p.power, damage = 0, fromPlayer = true)
                            p.alive = false
                        }
                    }
                }

                // Terrain & Block collision
                val gy = terrain.sampleHeight(p.pos.x, p.pos.z)
                if (p.alive && p.pos.y <= gy + p.radius * 0.6f) {
                    detonateExplosion(p.pos, radius = 4.2f * p.power, strength = 15f * p.power, damage = p.damage / 2, fromPlayer = p.fromPlayer)
                    p.alive = false
                }
                if (p.alive) {
                    for (b in blocks) {
                        if (!b.alive) continue
                        if (p.pos.distTo(b.pos) < p.radius + b.radius()) {
                            detonateExplosion(p.pos, radius = 4.5f * p.power, strength = 16f * p.power, damage = p.damage / 2, fromPlayer = p.fromPlayer)
                            p.alive = false
                            break
                        }
                    }
                }
            } else if (p.kind == ProjectileKind.CLEAVE_ARC) {
                // Razor crescent slices cleanly through blocks, pushing halves left & right!
                val right = rightFromYaw(p.yaw)
                for (b in blocks) {
                    if (!b.alive) continue
                    if (p.pos.distTo(b.pos) < p.radius + b.radius()) {
                        b.disturbed = true
                        val side = if ((b.pos - p.pos).dot(right) >= 0f) 1f else -1f
                        b.vel.x += right.x * side * 12.5f
                        b.vel.z += right.z * side * 12.5f
                        b.vel.y += 6.2f
                        b.angVelX += (Random.nextFloat() - 0.5f) * 8f
                        b.angVelZ += side * 6f
                        spawnBurst(b.pos, 4, 1.0f, 0.94f, 0.66f, 4.5f)
                    }
                }
            }

            if (!p.alive) it.remove()
        }
    }

    private fun detonateExplosion(
        center: Vec3,
        radius: Float,
        strength: Float,
        damage: Int,
        fromPlayer: Boolean
    ) {
        terrain.applyCrater(center.x, center.z, radius = radius * 0.72f, depth = 0.85f, scorchAmount = 0.85f)
        applyRadialImpulse(center, radius = radius * 1.3f, strength = strength, ignite = true)
        spawnBurst(center, 24, 1.0f, 0.50f, 0.14f, 10.5f)
        spawnBurst(center, 12, 1.0f, 0.88f, 0.35f, 6.5f)

        val distPlayer = center.distTo(playerPos)
        if (distPlayer < 22f) {
            cameraShake = max(cameraShake, clampf(1f - distPlayer / 22f, 0.15f, 0.85f))
        }
        if (damage > 0 && !fromPlayer && distPlayer < radius) {
            val scale = clampf(1f - distPlayer / radius, 0.3f, 1f)
            damagePlayer((damage * scale).toInt(), canParry = false)
        }
        if (damage > 0 && fromPlayer && rival.active) {
            val distRival = center.distTo(Vec3(rival.pos.x, rival.pos.y + 1.1f, rival.pos.z))
            if (distRival < radius) {
                val scale = clampf(1f - distRival / radius, 0.3f, 1f)
                rival.hp = max(0, rival.hp - (damage * scale).toInt())
                rival.hitFlashTimer = 0.3f
                hitMarkerAlpha = 1f
                onSound(SoundCue.HIT_CONFIRM)
            }
        }
        onSound(SoundCue.EXPLOSION)
        onHaptic(HapticCue.HEAVY_BLAST)
    }

    private fun applyRadialImpulse(center: Vec3, radius: Float, strength: Float, ignite: Boolean) {
        for (b in blocks) {
            if (!b.alive) continue
            val delta = b.pos - center
            val dist = delta.length()
            if (dist < radius) {
                b.disturbed = true
                val falloff = 1f - dist / radius
                val dir = if (dist > 0.05f) delta * (1f / dist) else Vec3(0f, 1f, 0f)
                val imp = strength * falloff / max(0.55f, b.mass)
                b.vel.x += dir.x * imp
                b.vel.y += (dir.y * imp + 5.8f * falloff)
                b.vel.z += dir.z * imp
                b.angVelX += (Random.nextFloat() - 0.5f) * 9f * falloff
                b.angVelY += (Random.nextFloat() - 0.5f) * 9f * falloff
                b.angVelZ += (Random.nextFloat() - 0.5f) * 9f * falloff
                if (ignite) {
                    b.burnTimer = max(b.burnTimer, 5.5f * falloff)
                    b.frostTimer = 0f
                }
            }
        }
    }

    private fun damagePlayer(amount: Int, canParry: Boolean) {
        if (mode != GameMode.DUEL || duelPhase != DuelPhase.FIGHTING) return
        if (canParry && wardTimer > 0f) return
        playerHp = max(0, playerHp - amount)
        hitFlashAlpha = 0.85f
        cameraShake = max(cameraShake, 0.42f)
        onSound(SoundCue.PLAYER_DAMAGED)
        onHaptic(HapticCue.DAMAGE_THUD)
    }

    private fun updateWindmillSails() {
        for (b in blocks) {
            if (b.isWindmillSail && !b.disturbed && b.sailHubPos != null) {
                val a = windmillAngle + b.sailAngleOffset
                b.pos.x = b.sailHubPos.x + cos(a) * 2.15f
                b.pos.y = b.sailHubPos.y + sin(a) * 2.15f
                b.pos.z = b.sailHubPos.z + 0.22f
                b.rotZ = a * (180f / PI.toFloat())
            }
        }
    }

    private fun updateBlocks(dt: Float, isRewinding: Boolean) {
        updateWindmillSails()
        val iter = blocks.iterator()
        while (iter.hasNext()) {
            val b = iter.next()
            if (b.isTemporaryWall) {
                b.tempLifetime -= dt
                if (b.tempLifetime <= 0f) {
                    b.alive = false
                    iter.remove()
                    continue
                }
            }

            if (b.burnTimer > 0f) {
                b.burnTimer = max(0f, b.burnTimer - dt)
                if (Random.nextFloat() < 0.08f) {
                    spawnParticle(
                        Vec3(b.pos.x, b.pos.y + b.scale.y * 0.4f, b.pos.z),
                        Vec3((Random.nextFloat() - 0.5f) * 1.2f, 2.8f, (Random.nextFloat() - 0.5f) * 1.2f),
                        0.22f, 1.0f, 0.48f, 0.12f, 0.5f, 0.55f
                    )
                }
            }
            if (b.frostTimer > 0f) {
                b.frostTimer = max(0f, b.frostTimer - dt)
            }

            if (isRewinding && b.disturbed) {
                // Golden Time spell winds broken masonry cleanly back into original architecture!
                val t = clampf(dt * 28f, 0f, 0.22f)
                b.pos.x = lerpf(b.pos.x, b.homePos.x, t)
                b.pos.y = lerpf(b.pos.y, b.homePos.y, t)
                b.pos.z = lerpf(b.pos.z, b.homePos.z, t)
                b.rotX = lerpf(b.rotX, 0f, t)
                b.rotY = lerpf(b.rotY, 0f, t)
                b.rotZ = lerpf(b.rotZ, 0f, t)
                b.vel.set(0f, 0f, 0f)
                b.angVelX = 0f; b.angVelY = 0f; b.angVelZ = 0f
                b.burnTimer = max(0f, b.burnTimer - dt * 15f)
                b.frostTimer = max(0f, b.frostTimer - dt * 15f)
                if (b.pos.distTo(b.homePos) < 0.08f && abs(b.rotX) < 2f && abs(b.rotZ) < 2f) {
                    b.resetToHome()
                }
                continue
            }

            if (b.disturbed) {
                b.vel.y -= 20.5f * dt
                b.pos.x = clampf(b.pos.x + b.vel.x * dt, -42f, 42f)
                b.pos.y += b.vel.y * dt
                b.pos.z = clampf(b.pos.z + b.vel.z * dt, -42f, 42f)

                b.rotX += b.angVelX * 57.29f * dt
                b.rotY += b.angVelY * 57.29f * dt
                b.rotZ += b.angVelZ * 57.29f * dt

                val gy = terrain.sampleHeight(b.pos.x, b.pos.z)
                val halfH = b.scale.y * 0.48f
                if (b.pos.y < gy + halfH) {
                    b.pos.y = gy + halfH
                    if (b.vel.y < -2.2f) {
                        b.vel.y = -b.vel.y * 0.28f
                    } else {
                        b.vel.y = 0f
                    }
                    b.vel.x *= 0.80f
                    b.vel.z *= 0.80f
                    b.angVelX *= 0.78f
                    b.angVelY *= 0.78f
                    b.angVelZ *= 0.78f
                }
            }
        }
    }

    private fun updateLightningBolts(dt: Float) {
        val it = lightningBolts.iterator()
        while (it.hasNext()) {
            val bolt = it.next()
            bolt.age += dt
            if (bolt.age >= bolt.maxAge) it.remove()
        }
    }

    private fun spawnParticle(
        pos: Vec3,
        vel: Vec3,
        size: Float,
        r: Float,
        g: Float,
        b: Float,
        gravity: Float,
        maxAge: Float
    ) {
        val p = particles[particleCursor]
        particleCursor = (particleCursor + 1) % particles.size
        p.pos.set(pos)
        p.vel.set(vel)
        p.size = size
        p.r = r; p.g = g; p.b = b
        p.alpha = 1f
        p.gravity = gravity
        p.age = 0f
        p.maxAge = maxAge
        p.alive = true
    }

    private fun spawnBurst(center: Vec3, count: Int, r: Float, g: Float, b: Float, speed: Float) {
        for (i in 0 until count) {
            val vx = (Random.nextFloat() - 0.5f) * 2f
            val vy = Random.nextFloat() * 1.4f + 0.2f
            val vz = (Random.nextFloat() - 0.5f) * 2f
            val dir = Vec3(vx, vy, vz).normalized()
            spawnParticle(
                pos = center.copyVec(),
                vel = dir * (speed * (0.45f + Random.nextFloat() * 0.75f)),
                size = 0.18f + Random.nextFloat() * 0.26f,
                r = r, g = g, b = b,
                gravity = -8.5f,
                maxAge = 0.42f + Random.nextFloat() * 0.45f
            )
        }
    }

    private fun updateParticles(dt: Float) {
        for (p in particles) {
            if (!p.alive) continue
            p.age += dt
            if (p.age >= p.maxAge) {
                p.alive = false
                continue
            }
            p.vel.y += p.gravity * dt
            p.pos.x += p.vel.x * dt
            p.pos.y += p.vel.y * dt
            p.pos.z += p.vel.z * dt
            p.alpha = clampf(1f - p.age / p.maxAge, 0f, 1f)
        }
    }

    private fun clearCinematicState() {
        explosionCharging = false
        explosionRings = 0
        explosionChargeSec = 0f
        isCleaveFreeze = false
        pendingCleaveHangTimer = 0f
        heldSingularity = null
        cinematicIntensity = 0f
        cinematicFovOffset = 0f
        skyCrimsonDrama = 0f
        skyCosmicDrama = 0f
        skyCleaveFreeze = 0f
        impactFlashAlpha = 0f
        hitStopTimer = 0f
    }

    private fun updateCinematicEffects(dt: Float) {
        val sIt = shockwaves.iterator()
        while (sIt.hasNext()) {
            val sw = sIt.next()
            sw.age += dt
            if (sw.age >= sw.maxAge) sIt.remove()
        }
        val cIt = cleavePlanes.iterator()
        while (cIt.hasNext()) {
            val cp = cIt.next()
            cp.age += dt
            if (cp.age >= cp.maxAge) cIt.remove()
        }
    }

    private fun releaseCinematicExplosion() {
        val rings = explosionRings.coerceIn(1, 5)
        val target = explosionTargetPos.copyVec()
        explosionCharging = false
        explosionRings = 0
        explosionChargeSec = 0f

        val blastRadius = 4.6f + rings * 1.55f
        val blastStrength = 17f + rings * 5.4f
        val craterDepth = 0.85f + rings * 0.34f

        terrain.applyCrater(target.x, target.z, radius = blastRadius * 0.82f, depth = craterDepth, scorchAmount = 0.95f)
        applyRadialImpulse(target, radius = blastRadius * 1.45f, strength = blastStrength, ignite = true)

        shockwaves.add(
            ShockwaveBurstFx(
                pos = Vec3(target.x, target.y + 0.25f, target.z),
                maxRadius = blastRadius * 1.75f,
                hasSkyPillar = true,
                r = 1.0f, g = 0.56f, b = 0.16f,
                maxAge = 1.05f
            )
        )
        spawnBurst(target, 38, 1.0f, 0.55f, 0.15f, 13f + rings * 1.8f)
        spawnBurst(Vec3(target.x, target.y + 2.5f, target.z), 24, 1.0f, 0.90f, 0.42f, 10f)

        impactFlashAlpha = clampf(0.55f + rings * 0.09f, 0.55f, 0.98f)
        cinematicFovOffset = 9.5f + rings * 1.4f
        cameraShake = 0.72f + rings * 0.12f
        hitStopTimer = if (rings >= 3) 0.085f else 0.045f
        staffRecoil = 1.0f

        triggerCallout(if (rings >= 5) "EX-PLO-SION!!" else "EXPLOSION • TIER $rings")
        onSound(SoundCue.EXPLOSION_BEAM)
        onHaptic(HapticCue.HEAVY_BLAST)
    }

    private fun startHeldSingularity() {
        val fwd = forwardFromYawPitch(playerYaw, playerPitch)
        val spot = playerPos + fwd * 12.5f
        spot.y = max(spot.y, terrain.sampleHeight(spot.x, spot.z) + 3.4f)
        val field = FieldEntity(
            kind = FieldKind.SINGULARITY,
            pos = spot,
            radius = 11.5f,
            maxAge = 60f,
            fromPlayer = true
        )
        fields.add(field)
        heldSingularity = field
        staffRecoil = 0.5f
        onSound(SoundCue.SINGULARITY_OPEN)
        onHaptic(HapticCue.CHARGE_PULSE)
    }

    private fun releaseHeldSingularity() {
        val s = heldSingularity ?: return
        heldSingularity = null
        s.alive = false
        fields.remove(s)

        val blastRadius = s.radius * 1.15f
        applyRadialImpulse(s.pos, radius = blastRadius, strength = 28f, ignite = false)
        shockwaves.add(
            ShockwaveBurstFx(
                pos = s.pos.copyVec(),
                maxRadius = blastRadius * 1.15f,
                hasSkyPillar = false,
                r = 0.76f, g = 0.40f, b = 1.0f,
                maxAge = 0.85f
            )
        )
        spawnBurst(s.pos, 34, 0.78f, 0.44f, 1.0f, 14f)
        spawnBurst(s.pos, 18, 1.0f, 0.88f, 0.42f, 10f)

        impactFlashAlpha = 0.84f
        cinematicFovOffset = 10.5f
        cameraShake = 0.88f
        hitStopTimer = 0.075f
        staffRecoil = 0.95f
        triggerCallout("SINGULARITY COLLAPSE")
        onSound(SoundCue.SINGULARITY_BURST)
        onHaptic(HapticCue.HEAVY_BLAST)
    }

    private fun commitCleaveLineInternal(nx1: Float, ny1: Float, nx2: Float, ny2: Float) {
        isCleaveFreeze = false
        val dx = nx2 - nx1
        val dy = -(ny2 - ny1) // +Y up in 3D space
        val len = sqrt(dx * dx + dy * dy)
        val screenDirX = if (len > 0.04f) dx / len else 0.86f
        val screenDirY = if (len > 0.04f) dy / len else 0.50f
        val rollRad = atan2(screenDirY, screenDirX)

        val fwd = forwardFromYawPitch(playerYaw, playerPitch)
        val right = rightFromYaw(playerYaw)
        val up = right.cross(fwd).normalized()

        // World-space vector along the drawn cut line & perpendicular cut plane normal
        val cutLineDir = (right * screenDirX + up * screenDirY).normalized()
        val planeNormal = cutLineDir.cross(fwd).normalized()

        pendingCleaveOrigin.set(playerPos + fwd * 1.5f)
        pendingCleaveForward.set(fwd)
        pendingCleavePlaneNormal.set(planeNormal)
        pendingCleaveSlideDir.set((cutLineDir * 0.75f + planeNormal * 0.65f + Vec3(0f, 0.42f, 0f)).normalized())

        // Spawn glowing 3D spatial cut sheet right across camera sightline!
        cleavePlanes.add(
            CleavePlaneFx(
                pos = playerPos + fwd * 10.5f,
                yawDeg = -playerYaw * (180f / PI.toFloat()),
                pitchDeg = playerPitch * (180f / PI.toFloat()),
                rollDeg = rollRad * (180f / PI.toFloat()),
                maxAge = 0.82f
            )
        )

        // Carve ravine through meadow along cut direction
        terrain.applyCleaveLine(playerPos.x, playerPos.z, fwd.x, fwd.z, maxLen = 30f)

        // Dramatic hang pause so the golden cut blade shines across the frozen world before shearing!
        pendingCleaveHangTimer = 0.30f
        impactFlashAlpha = 0.86f
        cinematicFovOffset = 8.0f
        staffRecoil = 0.95f
        triggerCallout("SPATIAL CLEAVE")
        onSound(SoundCue.CLEAVE_SLASH)
        onHaptic(HapticCue.CLEAVE_SLICE)
    }

    private fun executeDelayedCleaveShear() {
        var sliced = 0
        for (b in blocks) {
            if (!b.alive) continue
            val rel = b.pos - pendingCleaveOrigin
            val along = rel.dot(pendingCleaveForward)
            if (along in 0.5f..32f) {
                val signedDist = rel.dot(pendingCleavePlaneNormal)
                if (abs(signedDist) < 5.5f) {
                    b.disturbed = true
                    if (signedDist >= 0f) {
                        // Top/upper half lifts slightly and slides smoothly off the cut!
                        b.vel.x += pendingCleaveSlideDir.x * 11.5f
                        b.vel.y += 4.8f + pendingCleaveSlideDir.y * 4.5f
                        b.vel.z += pendingCleaveSlideDir.z * 11.5f
                        b.angVelX += (Random.nextFloat() - 0.5f) * 3.8f
                        b.angVelZ += 3.2f
                    } else {
                        // Lower half kicks softly in the opposite direction
                        b.vel.x -= pendingCleavePlaneNormal.x * 3.6f
                        b.vel.z -= pendingCleavePlaneNormal.z * 3.6f
                        b.vel.y += 1.6f
                    }
                    if (sliced < 24) {
                        spawnBurst(b.pos, 3, 1.0f, 0.95f, 0.70f, 4.5f)
                    }
                    sliced++
                }
            }
        }
        cameraShake = 0.62f
        onSound(SoundCue.CLEAVE_SNAP)
        onHaptic(HapticCue.HEAVY_BLAST)
    }

    private fun clearParticles() {
        for (p in particles) p.alive = false
    }

    private fun triggerCallout(text: String) {
        calloutText = text
        calloutAlpha = 1.0f
    }

    fun currentChargeRatio(): Float {
        if (explosionCharging) return clampf(explosionRings / 5f, 0.2f, 1f)
        if (heldSingularity != null) return clampf(castHoldTime / 2.2f, 0.2f, 1f)
        if (!castHeld) return 0f
        return when (mode) {
            GameMode.SANDBOX -> if (selectedSpell == SandboxSpell.FIRE) clampf(castHoldTime / 1.1f, 0f, 1f) else 0f
            GameMode.DUEL -> if (castHoldTime > 0.23f) clampf((castHoldTime - 0.18f) / 1.0f, 0f, 1f) else 0f
            GameMode.TITLE -> 0f
        }
    }

    fun snapshotHud(): HudSnapshot = synchronized(stateLock) {
        val cinKind = when {
            explosionCharging -> com.example.game.model.CinematicKind.EXPLOSION_CHARGE
            isCleaveFreeze -> com.example.game.model.CinematicKind.CLEAVE_FREEZE
            heldSingularity != null -> com.example.game.model.CinematicKind.SINGULARITY_HOLD
            else -> com.example.game.model.CinematicKind.NONE
        }
        val roman = arrayOf("", "I", "II", "III", "IV", "V")
        val cinTitle = when (cinKind) {
            com.example.game.model.CinematicKind.EXPLOSION_CHARGE ->
                "EXPLOSION • CIRCLE ${roman[explosionRings.coerceIn(1, 5)]}"
            com.example.game.model.CinematicKind.CLEAVE_FREEZE ->
                "SPATIAL CLEAVE"
            com.example.game.model.CinematicKind.SINGULARITY_HOLD ->
                "SINGULARITY • EVENT HORIZON"
            com.example.game.model.CinematicKind.NONE -> ""
        }
        val cinSubtitle = when (cinKind) {
            com.example.game.model.CinematicKind.EXPLOSION_CHARGE ->
                if (explosionRings >= 5) "Maximum radiance reached — Release Cast!" else "Hold Cast to stack sky rune circles • Release to unleash"
            com.example.game.model.CinematicKind.CLEAVE_FREEZE ->
                "Time frozen — Drag across your target to slice"
            com.example.game.model.CinematicKind.SINGULARITY_HOLD ->
                "Drawing hamlet inward — Release Cast to collapse!"
            com.example.game.model.CinematicKind.NONE -> ""
        }

        HudSnapshot(
            mode = mode,
            selectedSpell = selectedSpell,
            chargeRatio = currentChargeRatio(),
            isCasting = castHeld || frostBtnHeld || explosionCharging || heldSingularity != null,
            isWardActive = wardTimer > 0f,
            isFrostChilled = playerFrostTimer > 0f,
            isTimeRewinding = timeStasisAlpha > 0.15f,
            dashCooldownRatio = clampf(dashCooldown / 1.35f, 0f, 1f),
            wardCooldownRatio = clampf(wardCooldown / 2.6f, 0f, 1f),
            wallCooldownRatio = clampf(wallCooldown / 4.5f, 0f, 1f),
            blastCooldownRatio = clampf(blastCooldown / 4.2f, 0f, 1f),
            frostCooldownRatio = clampf(frostCooldown / 1.0f, 0f, 1f),
            playerHp = playerHp,
            rivalHp = rival.hp,
            playerRoundsWon = playerRoundsWon,
            rivalRoundsWon = rivalRoundsWon,
            duelPhase = duelPhase,
            roundNumber = roundNumber,
            bannerText = bannerText,
            calloutText = calloutText,
            calloutAlpha = calloutAlpha,
            hitFlashAlpha = hitFlashAlpha,
            parryFlashAlpha = parryFlashAlpha,
            hitMarkerAlpha = hitMarkerAlpha,
            rivalCharging = rival.action == RivalAiAction.CHARGING_FIRE,
            playerWonMatch = playerWonMatch,
            activeBlocksCount = blocks.size,
            cinematicKind = cinKind,
            cinematicIntensity = cinematicIntensity,
            cinematicTitle = cinTitle,
            cinematicSubtitle = cinSubtitle,
            impactFlashAlpha = impactFlashAlpha,
            isCleaveFreeze = isCleaveFreeze,
            explosionRingsCount = explosionRings
        )
    }
}
