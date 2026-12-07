package com.example.game.gl

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.game.engine.BlockShape
import com.example.game.engine.FieldKind
import com.example.game.engine.ProjectileKind
import com.example.game.engine.RivalAiAction
import com.example.game.engine.Vec3
import com.example.game.engine.WorldSimulation
import com.example.game.engine.forwardFromYawPitch
import com.example.game.engine.lerpf
import com.example.game.model.GameMode
import com.example.game.model.HudSnapshot
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Native OpenGL ES 3.0 renderer for Small Magic's sunlit painted meadow,
 * destructible hamlet, arcane spell effects, rival mage, and first-person wizard staff.
 */
class SmallMagicRenderer(
    private val sim: WorldSimulation,
    private val onHudSnapshot: (HudSnapshot) -> Unit
) : GLSurfaceView.Renderer {

    private var skyProgram = 0
    private var terrainProgram = 0
    private var litProgram = 0
    private var fxProgram = 0

    private lateinit var cubeMesh: StaticMesh
    private lateinit var sphereMesh: StaticMesh
    private lateinit var coneMesh: StaticMesh
    private lateinit var ringMesh: StaticMesh
    private lateinit var mountainMesh: StaticMesh

    private val terrainVbo = IntArray(1)
    private val terrainIbo = IntArray(1)
    private lateinit var terrainVertexBuf: FloatBuffer

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val viewProjMatrix = FloatArray(16)
    private val viewProjNoTrans = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val staffProjMatrix = FloatArray(16)
    private val identityMatrix = FloatArray(16)

    // Warm afternoon sun positioned behind the distant mountain ridge
    private val sunDir = floatArrayOf(0.55f, 0.70f, -0.46f)
    private var viewportAspect = 1.77f

    private var lastFrameNanos = 0L
    private var hudAccumSec = 0f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glClearColor(0.57f, 0.77f, 0.92f, 1.0f)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthFunc(GLES30.GL_LEQUAL)
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)

        skyProgram = GlShaders.compileProgram(GlShaders.SKY_VERT, GlShaders.SKY_FRAG)
        terrainProgram = GlShaders.compileProgram(GlShaders.TERRAIN_VERT, GlShaders.TERRAIN_FRAG)
        litProgram = GlShaders.compileProgram(GlShaders.LIT_VERT, GlShaders.LIT_FRAG)
        fxProgram = GlShaders.compileProgram(GlShaders.FX_VERT, GlShaders.FX_FRAG)

        cubeMesh = GlMeshFactory.createCube()
        sphereMesh = GlMeshFactory.createSphere()
        coneMesh = GlMeshFactory.createCone()
        ringMesh = GlMeshFactory.createRing()
        mountainMesh = GlMeshFactory.createMountainRing()

        // Create dynamic terrain VBO & static IBO
        GLES30.glGenBuffers(1, terrainVbo, 0)
        GLES30.glGenBuffers(1, terrainIbo, 0)

        synchronized(sim.stateLock) {
            sim.terrain.rebuildVertexBuffer()
            val vData = sim.terrain.vertexData
            terrainVertexBuf = ByteBuffer.allocateDirect(vData.size * 4)
                .order(ByteOrder.nativeOrder()).asFloatBuffer()
            terrainVertexBuf.put(vData).position(0)
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, terrainVbo[0])
            GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, vData.size * 4, terrainVertexBuf, GLES30.GL_DYNAMIC_DRAW)

            val iData = sim.terrain.indexData
            val ib: ShortBuffer = ByteBuffer.allocateDirect(iData.size * 2)
                .order(ByteOrder.nativeOrder()).asShortBuffer().put(iData)
            ib.position(0)
            GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, terrainIbo[0])
            GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, iData.size * 2, ib, GLES30.GL_STATIC_DRAW)
        }

        Matrix.setIdentityM(identityMatrix, 0)
        lastFrameNanos = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
        viewportAspect = width.toFloat() / max(1, height).toFloat()
        Matrix.perspectiveM(projMatrix, 0, 68f, viewportAspect, 0.15f, 160f)
        Matrix.perspectiveM(staffProjMatrix, 0, 58f, viewportAspect, 0.05f, 12f)
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNanos) / 1_000_000_000.0).toFloat()
        lastFrameNanos = now

        sim.update(dt)

        hudAccumSec += dt
        if (hudAccumSec >= 0.033f) {
            hudAccumSec = 0f
            onHudSnapshot(sim.snapshotHud())
        }

        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        synchronized(sim.stateLock) {
            // Re-upload meadow terrain mesh when deformed or tinted
            if (sim.terrain.dirtyMesh) {
                sim.terrain.rebuildVertexBuffer()
                terrainVertexBuf.clear()
                terrainVertexBuf.put(sim.terrain.vertexData).position(0)
                GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, terrainVbo[0])
                GLES30.glBufferSubData(GLES30.GL_ARRAY_BUFFER, 0, sim.terrain.vertexData.size * 4, terrainVertexBuf)
            }

            // Build camera view matrix with subtle walk bob & impact camera shake
            val bobY = if (sim.mode != GameMode.TITLE) sin(sim.walkBobTime) * 0.055f else 0f
            val shakeAmt = sim.cameraShake * 0.16f
            val camX = sim.playerPos.x + (Random.nextFloat() - 0.5f) * shakeAmt
            val camY = sim.playerPos.y + bobY + (Random.nextFloat() - 0.5f) * shakeAmt
            val camZ = sim.playerPos.z + (Random.nextFloat() - 0.5f) * shakeAmt

            // Dynamic FOV punch/zoom during cinematic spell casting
            val fov = (68f + sim.cinematicFovOffset).coerceIn(52f, 84f)
            Matrix.perspectiveM(projMatrix, 0, fov, viewportAspect, 0.15f, 160f)

            val fwd = forwardFromYawPitch(sim.playerYaw, sim.playerPitch)
            Matrix.setLookAtM(
                viewMatrix, 0,
                camX, camY, camZ,
                camX + fwd.x, camY + fwd.y, camZ + fwd.z,
                0f, 1f, 0f
            )
            Matrix.multiplyMM(viewProjMatrix, 0, projMatrix, 0, viewMatrix, 0)

            // Rotation-only view-projection for infinite sky dome
            val viewNoTrans = viewMatrix.copyOf()
            viewNoTrans[12] = 0f; viewNoTrans[13] = 0f; viewNoTrans[14] = 0f
            Matrix.multiplyMM(viewProjNoTrans, 0, projMatrix, 0, viewNoTrans, 0)

            // Compute blended sky/meadow dramatic atmosphere color
            val dramaMix = maxOf(sim.skyCrimsonDrama, sim.skyCosmicDrama, sim.skyCleaveFreeze)
            val dramaR: Float
            val dramaG: Float
            val dramaB: Float
            when {
                sim.skyCleaveFreeze >= sim.skyCrimsonDrama && sim.skyCleaveFreeze >= sim.skyCosmicDrama -> {
                    dramaR = 0.72f; dramaG = 0.86f; dramaB = 1.05f
                }
                sim.skyCosmicDrama >= sim.skyCrimsonDrama -> {
                    dramaR = 0.54f; dramaG = 0.36f; dramaB = 0.88f
                }
                else -> {
                    dramaR = 1.05f; dramaG = 0.44f; dramaB = 0.24f
                }
            }

            drawSkyDome(sim.worldTime, sim.timeStasisAlpha, dramaR, dramaG, dramaB, dramaMix)
            drawMountains(camX, camY, camZ)
            drawTerrain(camX, camY, camZ, sim.timeStasisAlpha, dramaR, dramaG, dramaB, dramaMix)
            drawBlocks(camX, camY, camZ)
            if (sim.rival.active) {
                drawRivalWizard(camX, camY, camZ)
            }
            drawSpellEntities()
            drawCinematicSpellFx()
            drawParticles()
            if (sim.mode != GameMode.TITLE) {
                drawFirstPersonStaff()
            }
        }
    }

    private fun drawSkyDome(
        time: Float,
        stasis: Float,
        dramaR: Float,
        dramaG: Float,
        dramaB: Float,
        dramaMix: Float
    ) {
        GLES30.glDepthMask(false)
        GLES30.glUseProgram(skyProgram)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(skyProgram, "uViewProjNoTrans"), 1, false, viewProjNoTrans, 0)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(skyProgram, "uTime"), time)
        GLES30.glUniform3fv(GLES30.glGetUniformLocation(skyProgram, "uSunDir"), 1, sunDir, 0)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(skyProgram, "uTimeStasis"), stasis)
        GLES30.glUniform3f(GLES30.glGetUniformLocation(skyProgram, "uDramaTint"), dramaR, dramaG, dramaB)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(skyProgram, "uDramaMix"), dramaMix)
        cubeMesh.bindAndDraw(posLoc = 0, normLoc = -1)
        GLES30.glDepthMask(true)
    }

    private fun drawMountains(camX: Float, camY: Float, camZ: Float) {
        GLES30.glUseProgram(litProgram)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, 0f, -1.5f, 0f)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(litProgram, "uModel"), 1, false, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(litProgram, "uViewProj"), 1, false, viewProjMatrix, 0)
        // Pale sunlit lavender-blue distant mountains
        GLES30.glUniform4f(GLES30.glGetUniformLocation(litProgram, "uColor"), 0.65f, 0.72f, 0.85f, 1.0f)
        GLES30.glUniform3fv(GLES30.glGetUniformLocation(litProgram, "uSunDir"), 1, sunDir, 0)
        GLES30.glUniform3f(GLES30.glGetUniformLocation(litProgram, "uCameraPos"), camX, camY, camZ)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(litProgram, "uFogScale"), 0.42f)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(litProgram, "uEmissive"), 0.15f)
        mountainMesh.bindAndDraw()
    }

    private fun drawTerrain(
        camX: Float,
        camY: Float,
        camZ: Float,
        stasis: Float,
        dramaR: Float,
        dramaG: Float,
        dramaB: Float,
        dramaMix: Float
    ) {
        GLES30.glUseProgram(terrainProgram)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(terrainProgram, "uViewProj"), 1, false, viewProjMatrix, 0)
        GLES30.glUniform3fv(GLES30.glGetUniformLocation(terrainProgram, "uSunDir"), 1, sunDir, 0)
        GLES30.glUniform3f(GLES30.glGetUniformLocation(terrainProgram, "uCameraPos"), camX, camY, camZ)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(terrainProgram, "uTimeStasis"), stasis)
        GLES30.glUniform3f(GLES30.glGetUniformLocation(terrainProgram, "uDramaTint"), dramaR, dramaG, dramaB)
        GLES30.glUniform1f(GLES30.glGetUniformLocation(terrainProgram, "uDramaMix"), dramaMix)

        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, terrainVbo[0])
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, terrainIbo[0])
        val stride = 9 * 4
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, stride, 0)
        GLES30.glEnableVertexAttribArray(1)
        GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, stride, 12)
        GLES30.glEnableVertexAttribArray(2)
        GLES30.glVertexAttribPointer(2, 3, GLES30.GL_FLOAT, false, stride, 24)
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, sim.terrain.indexData.size, GLES30.GL_UNSIGNED_SHORT, 0)
        GLES30.glDisableVertexAttribArray(2)
    }

    private fun drawBlocks(camX: Float, camY: Float, camZ: Float) {
        GLES30.glUseProgram(litProgram)
        val uModel = GLES30.glGetUniformLocation(litProgram, "uModel")
        val uViewProj = GLES30.glGetUniformLocation(litProgram, "uViewProj")
        val uColor = GLES30.glGetUniformLocation(litProgram, "uColor")
        val uSun = GLES30.glGetUniformLocation(litProgram, "uSunDir")
        val uCam = GLES30.glGetUniformLocation(litProgram, "uCameraPos")
        val uFog = GLES30.glGetUniformLocation(litProgram, "uFogScale")
        val uEmissive = GLES30.glGetUniformLocation(litProgram, "uEmissive")

        GLES30.glUniformMatrix4fv(uViewProj, 1, false, viewProjMatrix, 0)
        GLES30.glUniform3fv(uSun, 1, sunDir, 0)
        GLES30.glUniform3f(uCam, camX, camY, camZ)
        GLES30.glUniform1f(uFog, 1.0f)

        for (b in sim.blocks) {
            if (!b.alive) continue
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, b.pos.x, b.pos.y, b.pos.z)
            if (b.rotY != 0f) Matrix.rotateM(modelMatrix, 0, b.rotY, 0f, 1f, 0f)
            if (b.rotX != 0f) Matrix.rotateM(modelMatrix, 0, b.rotX, 1f, 0f, 0f)
            if (b.rotZ != 0f) Matrix.rotateM(modelMatrix, 0, b.rotZ, 0f, 0f, 1f)
            Matrix.scaleM(modelMatrix, 0, b.scale.x, b.scale.y, b.scale.z)

            var r = b.baseR
            var g = b.baseG
            var bl = b.baseB
            var emissive = 0f

            if (b.burnTimer > 0f) {
                val glow = 0.5f + 0.5f * sin(sim.worldTime * 11f)
                r = lerpf(r, 1.0f, 0.55f)
                g = lerpf(g, 0.34f + glow * 0.22f, 0.65f)
                bl = lerpf(bl, 0.10f, 0.75f)
                emissive = 0.28f
            } else if (b.frostTimer > 0f) {
                r = lerpf(r, 0.70f, 0.72f)
                g = lerpf(g, 0.90f, 0.72f)
                bl = lerpf(bl, 1.0f, 0.78f)
                emissive = 0.12f
            }

            GLES30.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
            GLES30.glUniform4f(uColor, r, g, bl, 1.0f)
            GLES30.glUniform1f(uEmissive, emissive)

            when (b.shape) {
                BlockShape.CUBE -> cubeMesh.bindAndDraw()
                BlockShape.SPHERE -> sphereMesh.bindAndDraw()
                BlockShape.CONE -> coneMesh.bindAndDraw()
            }
        }
    }

    private fun drawRivalWizard(camX: Float, camY: Float, camZ: Float) {
        val rv = sim.rival
        val bob = sin(rv.bobPhase) * 0.08f
        val yawDeg = -rv.yaw * (180f / PI.toFloat())
        val flash = rv.hitFlashTimer > 0f
        val chilled = rv.frostTimer > 0f

        GLES30.glUseProgram(litProgram)
        val uModel = GLES30.glGetUniformLocation(litProgram, "uModel")
        val uViewProj = GLES30.glGetUniformLocation(litProgram, "uViewProj")
        val uColor = GLES30.glGetUniformLocation(litProgram, "uColor")
        val uSun = GLES30.glGetUniformLocation(litProgram, "uSunDir")
        val uCam = GLES30.glGetUniformLocation(litProgram, "uCameraPos")
        val uFog = GLES30.glGetUniformLocation(litProgram, "uFogScale")
        val uEmissive = GLES30.glGetUniformLocation(litProgram, "uEmissive")

        GLES30.glUniformMatrix4fv(uViewProj, 1, false, viewProjMatrix, 0)
        GLES30.glUniform3fv(uSun, 1, sunDir, 0)
        GLES30.glUniform3f(uCam, camX, camY, camZ)
        GLES30.glUniform1f(uFog, 0.85f)

        val robeR = when {
            flash -> 1.0f
            chilled -> 0.56f
            rv.action == RivalAiAction.STUNNED -> 0.95f
            else -> 0.25f
        }
        val robeG = when {
            flash -> 0.36f
            chilled -> 0.84f
            rv.action == RivalAiAction.STUNNED -> 0.86f
            else -> 0.20f
        }
        val robeB = when {
            flash -> 0.28f
            chilled -> 0.98f
            rv.action == RivalAiAction.STUNNED -> 0.38f
            else -> 0.44f
        }

        // Robe cone body
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, rv.pos.x, rv.pos.y + 1.05f + bob, rv.pos.z)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, 1.25f, 2.05f, 1.25f)
        GLES30.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
        GLES30.glUniform4f(uColor, robeR, robeG, robeB, 1.0f)
        GLES30.glUniform1f(uEmissive, if (flash) 0.6f else 0.05f)
        coneMesh.bindAndDraw()

        // Head sphere
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, rv.pos.x, rv.pos.y + 2.08f + bob, rv.pos.z)
        Matrix.scaleM(modelMatrix, 0, 0.62f, 0.62f, 0.62f)
        GLES30.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
        GLES30.glUniform4f(uColor, 0.94f, 0.85f, 0.74f, 1.0f)
        GLES30.glUniform1f(uEmissive, 0f)
        sphereMesh.bindAndDraw()

        // Pointed wizard hat
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, rv.pos.x, rv.pos.y + 2.75f + bob, rv.pos.z)
        Matrix.rotateM(modelMatrix, 0, yawDeg, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, -10f, 1f, 0f, 0f)
        Matrix.scaleM(modelMatrix, 0, 1.15f, 1.15f, 1.15f)
        GLES30.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
        GLES30.glUniform4f(uColor, 0.22f, 0.16f, 0.38f, 1.0f)
        coneMesh.bindAndDraw()

        // Rival's wooden staff
        val sideX = cos(rv.yaw) * 0.72f
        val sideZ = sin(rv.yaw) * 0.72f
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, rv.pos.x + sideX, rv.pos.y + 1.25f + bob, rv.pos.z + sideZ)
        Matrix.scaleM(modelMatrix, 0, 0.12f, 2.35f, 0.12f)
        GLES30.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
        GLES30.glUniform4f(uColor, 0.44f, 0.28f, 0.15f, 1.0f)
        cubeMesh.bindAndDraw()

        // Telegraphed Spell Charge Orb (signals player to tap Lightning or time Ward!)
        val charge = rv.chargeRatio()
        if (charge > 0.02f) {
            val orbScale = 0.45f + charge * 1.15f
            drawEmissiveSphere(
                Vec3(rv.pos.x + sideX, rv.pos.y + 2.55f + bob, rv.pos.z + sideZ),
                orbScale, 1.0f, 0.48f, 0.14f, 0.92f
            )
            drawEmissiveRing(
                Vec3(rv.pos.x + sideX, rv.pos.y + 2.55f + bob, rv.pos.z + sideZ),
                orbScale * 1.85f, sim.worldTime * 140f, 1.0f, 0.85f, 0.32f, 0.72f
            )
        }

        // Rival Arcane Ward Bubble
        if (rv.wardTimer > 0f) {
            GLES30.glDepthMask(false)
            drawEmissiveSphere(
                Vec3(rv.pos.x, rv.pos.y + 1.35f, rv.pos.z),
                3.2f, 0.44f, 0.90f, 1.0f, 0.30f
            )
            GLES30.glDepthMask(true)
        }
    }

    private fun drawSpellEntities() {
        GLES30.glUseProgram(fxProgram)
        val uModel = GLES30.glGetUniformLocation(fxProgram, "uModel")
        val uViewProj = GLES30.glGetUniformLocation(fxProgram, "uViewProj")
        val uColor = GLES30.glGetUniformLocation(fxProgram, "uColor")
        val uPulse = GLES30.glGetUniformLocation(fxProgram, "uPulse")
        GLES30.glUniformMatrix4fv(uViewProj, 1, false, viewProjMatrix, 0)
        val pulse = 0.5f + 0.5f * sin(sim.worldTime * 14f)
        GLES30.glUniform1f(uPulse, pulse)

        // Projectiles (Fireballs & Cleave Crescent Arcs)
        for (p in sim.projectiles) {
            if (!p.alive) continue
            if (p.kind == ProjectileKind.FIREBALL) {
                drawEmissiveSphere(p.pos, p.radius * 1.3f, 1.0f, 0.90f, 0.48f, 0.98f)
                GLES30.glDepthMask(false)
                drawEmissiveSphere(p.pos, p.radius * 2.15f, 1.0f, 0.36f, 0.10f, 0.48f)
                GLES30.glDepthMask(true)
            } else if (p.kind == ProjectileKind.CLEAVE_ARC) {
                GLES30.glDepthMask(false)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, p.pos.x, p.pos.y, p.pos.z)
                Matrix.rotateM(modelMatrix, 0, -p.yaw * (180f / PI.toFloat()), 0f, 1f, 0f)
                Matrix.scaleM(modelMatrix, 0, 0.22f, 7.2f, 4.8f)
                GLES30.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
                GLES30.glUniform4f(uColor, 1.0f, 0.95f, 0.72f, 0.88f)
                cubeMesh.bindAndDraw()
                GLES30.glDepthMask(true)
            }
        }

        // Persistent Fields (Explosion Fuses, Singularities, Tornados)
        for (f in sim.fields) {
            if (!f.alive) continue
            val t = f.age / max(0.01f, f.maxAge)
            when (f.kind) {
                FieldKind.EXPLOSION_FUSE -> {
                    GLES30.glDepthMask(false)
                    val ringScale = f.radius * (0.45f + t * 1.55f)
                    drawEmissiveRing(f.pos, ringScale, sim.worldTime * 160f, 1.0f, 0.32f, 0.16f, 0.85f)
                    drawEmissiveRing(f.pos, ringScale * 0.6f, -sim.worldTime * 220f, 1.0f, 0.86f, 0.32f, 0.90f)
                    GLES30.glDepthMask(true)
                }
                FieldKind.SINGULARITY -> {
                    // Jet-black abyssal core
                    drawEmissiveSphere(f.pos, 2.2f, 0.05f, 0.02f, 0.10f, 1.0f)
                    GLES30.glDepthMask(false)
                    // Violet & gold swirling accretion disks
                    drawEmissiveRing(f.pos, 5.2f, sim.worldTime * 240f, 0.66f, 0.30f, 0.98f, 0.85f)
                    Matrix.setIdentityM(modelMatrix, 0)
                    Matrix.translateM(modelMatrix, 0, f.pos.x, f.pos.y, f.pos.z)
                    Matrix.rotateM(modelMatrix, 0, 58f, 1f, 0f, 0.4f)
                    Matrix.rotateM(modelMatrix, 0, -sim.worldTime * 210f, 0f, 1f, 0f)
                    Matrix.scaleM(modelMatrix, 0, 4.1f, 4.1f, 4.1f)
                    GLES30.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
                    GLES30.glUniform4f(uColor, 0.98f, 0.80f, 0.36f, 0.75f)
                    ringMesh.bindAndDraw()
                    GLES30.glDepthMask(true)
                }
                FieldKind.TORNADO -> {
                    GLES30.glDepthMask(false)
                    for (layer in 0 until 6) {
                        val h = 0.6f + layer * 1.55f
                        val scale = 1.4f + layer * 0.95f
                        val wobX = sin(sim.worldTime * 7f + layer) * 0.35f
                        val wobZ = cos(sim.worldTime * 7f + layer) * 0.35f
                        drawEmissiveRing(
                            Vec3(f.pos.x + wobX, f.pos.y + h, f.pos.z + wobZ),
                            scale,
                            sim.worldTime * (260f + layer * 35f),
                            0.74f, 0.92f, 0.96f, 0.56f
                        )
                    }
                    GLES30.glDepthMask(true)
                }
            }
        }

        // Jagged 3D Lightning Bolts
        GLES30.glDepthMask(false)
        for (bolt in sim.lightningBolts) {
            val alpha = max(0f, 1f - bolt.age / bolt.maxAge)
            for (i in 0 until bolt.points.size - 1) {
                drawBeamSegment(bolt.points[i], bolt.points[i + 1], 0.14f, bolt.r, bolt.g, bolt.b, alpha)
            }
        }
        GLES30.glDepthMask(true)
    }

    /**
     * Renders signature Small Magic Cinematic Spell VFX:
     *  - Stacked towering golden-crimson sky rune circles & gathering beam for Explosion
     *  - Colossal detonation sky pillar, expanding fire dome, and ground shockwave rings
     *  - Razor-thin luminous 3D Spatial Cleave sheet at the exact dragged cut angle
     */
    private fun drawCinematicSpellFx() {
        GLES30.glDepthMask(false)
        GLES30.glUseProgram(fxProgram)
        val uModel = GLES30.glGetUniformLocation(fxProgram, "uModel")
        val uViewProj = GLES30.glGetUniformLocation(fxProgram, "uViewProj")
        val uColor = GLES30.glGetUniformLocation(fxProgram, "uColor")
        val uPulse = GLES30.glGetUniformLocation(fxProgram, "uPulse")
        GLES30.glUniformMatrix4fv(uViewProj, 1, false, viewProjMatrix, 0)
        GLES30.glUniform1f(uPulse, 0.5f + 0.5f * sin(sim.worldTime * 16f))

        // 1. Towering Stacked Sky Magic Circles while charging Explosion!
        if (sim.explosionCharging && sim.explosionRings > 0) {
            val tgt = sim.explosionTargetPos
            val rings = sim.explosionRings
            val baseRad = 4.6f + rings * 1.4f

            // Ground target sigil reticle (double counter-rotating crimson & gold circles)
            drawEmissiveRing(Vec3(tgt.x, tgt.y + 0.16f, tgt.z), baseRad * 2.1f, sim.worldTime * 80f, 1.0f, 0.28f, 0.14f, 0.88f)
            drawEmissiveRing(Vec3(tgt.x, tgt.y + 0.20f, tgt.z), baseRad * 1.45f, -sim.worldTime * 130f, 1.0f, 0.86f, 0.34f, 0.92f)

            // Vertical column of gigantic glowing rune circles ascending into the sky!
            for (tier in 1..rings) {
                val h = 2.6f + tier * 3.2f
                val rOuter = (4.8f + tier * 2.2f) * (1f + 0.04f * sin(sim.worldTime * 8f + tier))
                val spin = sim.worldTime * (65f + tier * 26f) * if (tier % 2 == 0) 1f else -1f
                drawEmissiveRing(Vec3(tgt.x, tgt.y + h, tgt.z), rOuter, spin, 1.0f, 0.42f + tier * 0.08f, 0.16f, 0.82f)
                drawEmissiveRing(Vec3(tgt.x, tgt.y + h + 0.12f, tgt.z), rOuter * 0.72f, -spin * 1.4f, 1.0f, 0.92f, 0.44f, 0.88f)
            }

            // Radiant gathering energy beam descending from the highest sky circle to the ground
            val beamHeight = 3.2f + rings * 3.3f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, tgt.x, tgt.y + beamHeight * 0.5f, tgt.z)
            val beamThick = 0.28f + rings * 0.16f
            Matrix.scaleM(modelMatrix, 0, beamThick, beamHeight, beamThick)
            GLES30.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
            GLES30.glUniform4f(uColor, 1.0f, 0.88f, 0.46f, 0.56f)
            cubeMesh.bindAndDraw()
        }

        // 2. Detonation Sky-Pillar Beam, Expanding Fire Dome & Shockwave Rings
        for (sw in sim.shockwaves) {
            val t = (sw.age / max(0.01f, sw.maxAge)).coerceIn(0f, 1f)
            val fade = (1f - t) * (1f - t)
            val curRad = sw.maxRadius * (0.2f + t * 1.35f)

            // Expanding horizontal shockwave ring
            drawEmissiveRing(Vec3(sw.pos.x, sw.pos.y + 0.35f, sw.pos.z), curRad * 2f, sim.worldTime * 120f, sw.r, sw.g, sw.b, fade * 0.92f)

            // Glowing expanding core dome
            val domeScale = sw.maxRadius * (0.35f + t * 0.85f)
            drawEmissiveSphere(Vec3(sw.pos.x, sw.pos.y + domeScale * 0.28f, sw.pos.z), domeScale, sw.r, sw.g, sw.b, fade * 0.62f)
            drawEmissiveSphere(Vec3(sw.pos.x, sw.pos.y + domeScale * 0.25f, sw.pos.z), domeScale * 0.62f, 1.0f, 0.96f, 0.78f, fade * 0.75f)

            if (sw.hasSkyPillar) {
                // Towering sky-to-earth golden-crimson pillar of light!
                val pillarW = sw.maxRadius * 0.34f * (1f - t * 0.65f)
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, sw.pos.x, sw.pos.y + 18f, sw.pos.z)
                Matrix.scaleM(modelMatrix, 0, pillarW, 38f, pillarW)
                GLES30.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
                GLES30.glUniform4f(uColor, 1.0f, 0.86f, 0.44f, fade * 0.72f)
                cubeMesh.bindAndDraw()
            }
        }

        // 3. Razor-Thin 3D Spatial Cleave Cut Sheet
        for (cp in sim.cleavePlanes) {
            val t = (cp.age / max(0.01f, cp.maxAge)).coerceIn(0f, 1f)
            val fade = 1f - t * t
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, cp.pos.x, cp.pos.y, cp.pos.z)
            Matrix.rotateM(modelMatrix, 0, cp.yawDeg, 0f, 1f, 0f)
            Matrix.rotateM(modelMatrix, 0, cp.pitchDeg, 1f, 0f, 0f)
            Matrix.rotateM(modelMatrix, 0, cp.rollDeg, 0f, 0f, 1f)
            Matrix.scaleM(modelMatrix, 0, 24f, 0.16f + (1f - t) * 0.28f, 22f)
            GLES30.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
            GLES30.glUniform4f(uColor, 1.0f, 0.97f, 0.82f, fade * 0.92f)
            cubeMesh.bindAndDraw()
        }

        GLES30.glDepthMask(true)
    }

    private fun drawParticles() {
        GLES30.glDepthMask(false)
        GLES30.glUseProgram(fxProgram)
        val uModel = GLES30.glGetUniformLocation(fxProgram, "uModel")
        val uViewProj = GLES30.glGetUniformLocation(fxProgram, "uViewProj")
        val uColor = GLES30.glGetUniformLocation(fxProgram, "uColor")
        val uPulse = GLES30.glGetUniformLocation(fxProgram, "uPulse")
        GLES30.glUniformMatrix4fv(uViewProj, 1, false, viewProjMatrix, 0)
        GLES30.glUniform1f(uPulse, 0.4f)

        for (p in sim.particles) {
            if (!p.alive) continue
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, p.pos.x, p.pos.y, p.pos.z)
            Matrix.scaleM(modelMatrix, 0, p.size, p.size, p.size)
            GLES30.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
            GLES30.glUniform4f(uColor, p.r, p.g, p.b, p.alpha * 0.88f)
            cubeMesh.bindAndDraw()
        }
        GLES30.glDepthMask(true)
    }

    /**
     * Renders the signature Small Magic first-person carved wooden staff,
     * glowing elemental crystal tip, levitating charge orb, and rotating runic spell circle!
     */
    private fun drawFirstPersonStaff() {
        GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)

        val bobX = cos(sim.walkBobTime) * 0.025f
        val bobY = sin(sim.walkBobTime * 2f) * 0.022f
        val recoil = sim.staffRecoil
        val charge = sim.currentChargeRatio()

        // Active elemental color for the staff crystal & runic circle
        val r: Float
        val g: Float
        val b: Float
        if (sim.mode == GameMode.SANDBOX) {
            r = sim.selectedSpell.r; g = sim.selectedSpell.g; b = sim.selectedSpell.b
        } else {
            if (charge > 0.05f) {
                r = 1.0f; g = 0.45f; b = 0.14f
            } else {
                r = 1.0f; g = 0.88f; b = 0.36f
            }
        }

        // Staff wooden shaft in view space (bottom-right)
        GLES30.glUseProgram(litProgram)
        val uModel = GLES30.glGetUniformLocation(litProgram, "uModel")
        val uViewProj = GLES30.glGetUniformLocation(litProgram, "uViewProj")
        val uColor = GLES30.glGetUniformLocation(litProgram, "uColor")
        val uSun = GLES30.glGetUniformLocation(litProgram, "uSunDir")
        val uCam = GLES30.glGetUniformLocation(litProgram, "uCameraPos")
        val uFog = GLES30.glGetUniformLocation(litProgram, "uFogScale")
        val uEmissive = GLES30.glGetUniformLocation(litProgram, "uEmissive")

        GLES30.glUniformMatrix4fv(uViewProj, 1, false, staffProjMatrix, 0)
        GLES30.glUniform3f(uSun, 0.3f, 0.8f, 0.5f)
        GLES30.glUniform3f(uCam, 0f, 0f, 0f)
        GLES30.glUniform1f(uFog, 0f)

        val baseX = 0.58f + bobX
        val baseY = -0.58f + bobY + recoil * 0.08f + charge * 0.09f
        val baseZ = -1.18f + recoil * 0.14f

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, baseX, baseY, baseZ)
        Matrix.rotateM(modelMatrix, 0, -18f + recoil * 28f, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, 14f, 0f, 0f, 1f)
        Matrix.scaleM(modelMatrix, 0, 0.075f, 0.92f, 0.075f)
        GLES30.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
        GLES30.glUniform4f(uColor, 0.45f, 0.29f, 0.16f, 1.0f)
        GLES30.glUniform1f(uEmissive, 0f)
        cubeMesh.bindAndDraw()

        // Golden staff collar
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, baseX - 0.09f, baseY + 0.39f, baseZ - 0.11f)
        Matrix.rotateM(modelMatrix, 0, -18f + recoil * 28f, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, 14f, 0f, 0f, 1f)
        Matrix.scaleM(modelMatrix, 0, 0.115f, 0.08f, 0.115f)
        GLES30.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
        GLES30.glUniform4f(uColor, 0.88f, 0.68f, 0.24f, 1.0f)
        GLES30.glUniform1f(uEmissive, 0.22f)
        cubeMesh.bindAndDraw()

        // Floating arcane crystal & charging orb
        GLES30.glUseProgram(fxProgram)
        val fxModel = GLES30.glGetUniformLocation(fxProgram, "uModel")
        val fxVP = GLES30.glGetUniformLocation(fxProgram, "uViewProj")
        val fxColor = GLES30.glGetUniformLocation(fxProgram, "uColor")
        val fxPulse = GLES30.glGetUniformLocation(fxProgram, "uPulse")
        GLES30.glUniformMatrix4fv(fxVP, 1, false, staffProjMatrix, 0)
        GLES30.glUniform1f(fxPulse, 0.5f + 0.5f * sin(sim.worldTime * 8f))

        val tipX = baseX - 0.12f
        val tipY = baseY + 0.54f
        val tipZ = baseZ - 0.14f
        val crystalScale = 0.13f + charge * 0.22f

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, tipX, tipY, tipZ)
        Matrix.rotateM(modelMatrix, 0, sim.worldTime * 90f, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, crystalScale, crystalScale * 1.35f, crystalScale)
        GLES30.glUniformMatrix4fv(fxModel, 1, false, modelMatrix, 0)
        GLES30.glUniform4f(fxColor, r, g, b, 0.96f)
        sphereMesh.bindAndDraw()

        // Rotating 3D Runic Casting Circle ahead of the staff tip!
        GLES30.glDepthMask(false)
        val ringScale = 0.28f + charge * 0.36f + recoil * 0.22f
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, tipX - 0.04f, tipY + 0.02f, tipZ - 0.14f)
        Matrix.rotateM(modelMatrix, 0, 90f, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, sim.worldTime * (120f + charge * 260f), 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, ringScale, ringScale, ringScale)
        GLES30.glUniformMatrix4fv(fxModel, 1, false, modelMatrix, 0)
        GLES30.glUniform4f(fxColor, r, g, b, 0.52f + charge * 0.38f)
        ringMesh.bindAndDraw()

        // Active Player Ward Barrier Shield Ring directly in front of camera!
        if (sim.wardTimer > 0f) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, 0f, 0f, -1.15f)
            Matrix.rotateM(modelMatrix, 0, 90f, 1f, 0f, 0f)
            Matrix.rotateM(modelMatrix, 0, sim.worldTime * 150f, 0f, 1f, 0f)
            Matrix.scaleM(modelMatrix, 0, 1.35f, 1.35f, 1.35f)
            GLES30.glUniformMatrix4fv(fxModel, 1, false, modelMatrix, 0)
            GLES30.glUniform4f(fxColor, 0.45f, 0.92f, 1.0f, 0.45f)
            ringMesh.bindAndDraw()
        }
        GLES30.glDepthMask(true)
    }

    private fun drawEmissiveSphere(pos: Vec3, scale: Float, r: Float, g: Float, b: Float, a: Float) {
        GLES30.glUseProgram(fxProgram)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, pos.x, pos.y, pos.z)
        Matrix.scaleM(modelMatrix, 0, scale, scale, scale)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(fxProgram, "uModel"), 1, false, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(fxProgram, "uViewProj"), 1, false, viewProjMatrix, 0)
        GLES30.glUniform4f(GLES30.glGetUniformLocation(fxProgram, "uColor"), r, g, b, a)
        sphereMesh.bindAndDraw()
    }

    private fun drawEmissiveRing(pos: Vec3, scale: Float, rotDeg: Float, r: Float, g: Float, b: Float, a: Float) {
        GLES30.glUseProgram(fxProgram)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, pos.x, pos.y, pos.z)
        Matrix.rotateM(modelMatrix, 0, rotDeg, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, scale, scale, scale)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(fxProgram, "uModel"), 1, false, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(fxProgram, "uViewProj"), 1, false, viewProjMatrix, 0)
        GLES30.glUniform4f(GLES30.glGetUniformLocation(fxProgram, "uColor"), r, g, b, a)
        ringMesh.bindAndDraw()
    }

    private fun drawBeamSegment(a: Vec3, b: Vec3, thickness: Float, r: Float, g: Float, bl: Float, alpha: Float) {
        val midX = (a.x + b.x) * 0.5f
        val midY = (a.y + b.y) * 0.5f
        val midZ = (a.z + b.z) * 0.5f
        val dx = b.x - a.x
        val dy = b.y - a.y
        val dz = b.z - a.z
        val len = sqrt(dx * dx + dy * dy + dz * dz)
        if (len < 1e-4f) return

        val yaw = atan2(dx, dz) * (180f / PI.toFloat())
        val pitch = -atan2(dy, sqrt(dx * dx + dz * dz)) * (180f / PI.toFloat())

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, midX, midY, midZ)
        Matrix.rotateM(modelMatrix, 0, yaw, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, pitch, 1f, 0f, 0f)
        Matrix.scaleM(modelMatrix, 0, thickness, thickness, len)

        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(fxProgram, "uModel"), 1, false, modelMatrix, 0)
        GLES30.glUniformMatrix4fv(GLES30.glGetUniformLocation(fxProgram, "uViewProj"), 1, false, viewProjMatrix, 0)
        GLES30.glUniform4f(GLES30.glGetUniformLocation(fxProgram, "uColor"), r, g, bl, alpha)
        cubeMesh.bindAndDraw()
    }
}
