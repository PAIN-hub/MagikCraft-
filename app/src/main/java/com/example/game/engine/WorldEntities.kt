package com.example.game.engine

enum class BlockShape {
    CUBE,
    SPHERE,
    CONE
}

class DestructibleBlock(
    val homePos: Vec3,
    val scale: Vec3,
    val baseR: Float,
    val baseG: Float,
    val baseB: Float,
    val shape: BlockShape = BlockShape.CUBE,
    val mass: Float = 1.0f,
    val isWindmillSail: Boolean = false,
    val sailHubPos: Vec3? = null,
    val sailAngleOffset: Float = 0f,
    val isTemporaryWall: Boolean = false,
    val isGrown: Boolean = false
) {
    val pos: Vec3 = homePos.copyVec()
    val vel: Vec3 = Vec3()
    var rotX: Float = 0f
    var rotY: Float = 0f
    var rotZ: Float = 0f
    var angVelX: Float = 0f
    var angVelY: Float = 0f
    var angVelZ: Float = 0f

    var disturbed: Boolean = false
    var burnTimer: Float = 0f
    var frostTimer: Float = 0f
    var tempLifetime: Float = if (isTemporaryWall) 11f else -1f
    var alive: Boolean = true

    fun radius(): Float = maxOf(scale.x, scale.y, scale.z) * 0.56f

    fun resetToHome() {
        pos.set(homePos)
        vel.set(0f, 0f, 0f)
        rotX = 0f; rotY = 0f; rotZ = 0f
        angVelX = 0f; angVelY = 0f; angVelZ = 0f
        disturbed = false
        burnTimer = 0f
        frostTimer = 0f
        alive = true
    }
}

enum class ProjectileKind {
    FIREBALL,
    CLEAVE_ARC
}

class ProjectileEntity(
    val kind: ProjectileKind,
    val pos: Vec3,
    val vel: Vec3,
    var radius: Float,
    var damage: Int,
    var fromPlayer: Boolean,
    var power: Float = 1f,
    var yaw: Float = 0f,
    var lifetime: Float = 4.5f,
    var alive: Boolean = true
)

enum class FieldKind {
    EXPLOSION_FUSE,
    SINGULARITY,
    TORNADO
}

class FieldEntity(
    val kind: FieldKind,
    val pos: Vec3,
    val vel: Vec3 = Vec3(),
    var radius: Float,
    var age: Float = 0f,
    var maxAge: Float = 1.0f,
    val fromPlayer: Boolean = true,
    var alive: Boolean = true
)

class LightningBoltFx(
    val points: List<Vec3>,
    val r: Float,
    val g: Float,
    val b: Float,
    var age: Float = 0f,
    val maxAge: Float = 0.24f
)

class ShockwaveBurstFx(
    val pos: Vec3,
    val maxRadius: Float,
    val hasSkyPillar: Boolean,
    val r: Float,
    val g: Float,
    val b: Float,
    var age: Float = 0f,
    val maxAge: Float = 0.95f
)

class CleavePlaneFx(
    val pos: Vec3,
    val yawDeg: Float,
    val pitchDeg: Float,
    val rollDeg: Float,
    var age: Float = 0f,
    val maxAge: Float = 0.72f
)

class ParticleFx(
    val pos: Vec3 = Vec3(),
    val vel: Vec3 = Vec3(),
    var size: Float = 0.25f,
    var r: Float = 1f,
    var g: Float = 0.7f,
    var b: Float = 0.3f,
    var alpha: Float = 1f,
    var gravity: Float = -5f,
    var age: Float = 0f,
    var maxAge: Float = 0.8f,
    var alive: Boolean = false
)

enum class RivalAiAction {
    STRAFE,
    CHARGING_FIRE,
    CHANNELING_FROST,
    STUNNED
}

class RivalWizard {
    val pos = Vec3(0f, 0f, -15f)
    val vel = Vec3()
    var yaw: Float = 0f
    var hp: Int = 100
    var active: Boolean = false

    var action: RivalAiAction = RivalAiAction.STRAFE
    var actionTimer: Float = 0f
    var chargeDuration: Float = 1.15f
    var strafeDir: Float = 1f
    var decisionCooldown: Float = 0.7f
    var dashCooldown: Float = 1.5f
    var wallCooldown: Float = 3.0f
    var wardTimer: Float = 0f
    var wardCooldown: Float = 2.0f
    var frostTimer: Float = 0f
    var hitFlashTimer: Float = 0f
    var bobPhase: Float = 0f

    fun chargeRatio(): Float =
        if (action == RivalAiAction.CHARGING_FIRE) clampf(actionTimer / chargeDuration, 0f, 1f) else 0f

    fun resetForRound(groundY: Float) {
        pos.set(0f, groundY, -16f)
        vel.set(0f, 0f, 0f)
        yaw = 0f
        hp = 100
        active = true
        action = RivalAiAction.STRAFE
        actionTimer = 0f
        decisionCooldown = 0.6f
        dashCooldown = 1.2f
        wallCooldown = 2.5f
        wardTimer = 0f
        wardCooldown = 2.0f
        frostTimer = 0f
        hitFlashTimer = 0f
    }
}
