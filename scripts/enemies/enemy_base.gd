class_name EnemyBase
extends CharacterBody3D

signal defeated(enemy: EnemyBase)

const WISP_MODEL := preload("res://assets/models/enemy_wisp.glb")
const SENTINEL_MODEL := preload("res://assets/models/enemy_sentinel.glb")

@export var enemy_type: String = "wisp" # "wisp" or "sentinel"
var max_hp: float = 70.0
var hp: float = 70.0
var move_speed: float = 4.6
var attack_range: float = 11.0
var attack_damage: float = 12.0
var attack_cooldown: float = 2.0
var xp_reward: int = 35
var essence_reward: int = 25

var _attack_timer: float = 1.0
var _stasis_timer: float = 0.0
var _visual: Node3D
var _bob_phase: float = 0.0


func setup(kind: String, scale_rank: int = 1) -> void:
	enemy_type = kind
	add_to_group("enemies")
	collision_layer = 4
	collision_mask = 1 | 2

	var mult: float = 1.0 + float(scale_rank - 1) * 0.18
	if kind == "sentinel":
		max_hp = 125.0 * mult
		move_speed = 3.6
		attack_range = 3.0
		attack_damage = 18.0
		attack_cooldown = 1.8
		xp_reward = 55
		essence_reward = 40
	else:
		max_hp = 68.0 * mult
		move_speed = 5.0
		attack_range = 12.5
		attack_damage = 11.0
		attack_cooldown = 2.1
		xp_reward = 38
		essence_reward = 28
	hp = max_hp

	var col := CollisionShape3D.new()
	var cap := CapsuleShape3D.new()
	cap.radius = 0.65 if kind == "sentinel" else 0.48
	cap.height = 2.2 if kind == "sentinel" else 1.6
	col.shape = cap
	col.position = Vector3(0.0, cap.height * 0.5, 0.0)
	add_child(col)

	var scene: PackedScene = SENTINEL_MODEL if kind == "sentinel" else WISP_MODEL
	_visual = scene.instantiate() as Node3D
	if _visual:
		add_child(_visual)


func apply_stasis(duration: float) -> void:
	_stasis_timer = maxf(_stasis_timer, duration)


func take_damage(amount: float, from_pos: Vector3) -> void:
	hp -= amount
	var knock: Vector3 = (global_position - from_pos).normalized()
	knock.y = 0.35
	velocity += knock * 7.5

	if _visual:
		var tw := create_tween()
		tw.tween_property(_visual, "scale", Vector3(1.18, 0.85, 1.18), 0.06)
		tw.tween_property(_visual, "scale", Vector3.ONE, 0.10)

	if hp <= 0.0:
		GameState.add_xp_and_essence(xp_reward, essence_reward)
		SfxManager.play_tone(220.0, 90.0, 0.14, 0.3)
		defeated.emit(self)
		queue_free()


func _physics_process(delta: float) -> void:
	if _stasis_timer > 0.0:
		_stasis_timer = maxf(0.0, _stasis_timer - delta)
		velocity = velocity.lerp(Vector3.ZERO, 1.0 - exp(-10.0 * delta))
		move_and_slide()
		return

	if not is_on_floor():
		velocity.y -= 20.0 * delta

	var players := get_tree().get_nodes_in_group("player")
	if players.is_empty():
		return
	var player := players[0] as Node3D
	if not is_instance_valid(player):
		return

	var to_player: Vector3 = player.global_position - global_position
	var flat := Vector3(to_player.x, 0.0, to_player.z)
	var dist: float = flat.length()
	if dist > 0.05 and _visual:
		var target_yaw: float = atan2(-flat.x, -flat.z)
		_visual.rotation.y = lerp_angle(_visual.rotation.y, target_yaw, 1.0 - exp(-8.0 * delta))

	if dist > attack_range * 0.85:
		var dir: Vector3 = flat.normalized()
		velocity.x = lerpf(velocity.x, dir.x * move_speed, 1.0 - exp(-6.0 * delta))
		velocity.z = lerpf(velocity.z, dir.z * move_speed, 1.0 - exp(-6.0 * delta))
	else:
		velocity.x = lerpf(velocity.x, 0.0, 1.0 - exp(-8.0 * delta))
		velocity.z = lerpf(velocity.z, 0.0, 1.0 - exp(-8.0 * delta))

	_bob_phase += delta * 3.5
	if _visual and enemy_type == "wisp":
		_visual.position.y = sin(_bob_phase) * 0.18

	_attack_timer -= delta
	if _attack_timer <= 0.0 and dist <= attack_range:
		_attack_timer = attack_cooldown
		_perform_attack(player)

	move_and_slide()


func _perform_attack(player: Node3D) -> void:
	if enemy_type == "sentinel":
		if player.has_method("take_damage"):
			player.call("take_damage", attack_damage)
		return
	# Shadow Wisp fires glowing magenta arcane orb
	var orb := MeshInstance3D.new()
	var sph := SphereMesh.new()
	sph.radius = 0.24
	sph.height = 0.48
	orb.mesh = sph
	var mat := StandardMaterial3D.new()
	mat.albedo_color = Color(0.92, 0.22, 0.96)
	mat.emission_enabled = true
	mat.emission = Color(0.92, 0.22, 0.96)
	mat.emission_energy_multiplier = 4.2
	orb.material_override = mat
	get_parent().add_child(orb)
	var start_pos: Vector3 = global_position + Vector3(0.0, 1.25, 0.0)
	var end_pos: Vector3 = player.global_position + Vector3(0.0, 1.0, 0.0)
	orb.global_position = start_pos
	var tw := orb.create_tween()
	tw.tween_property(orb, "global_position", end_pos, 0.55)
	tw.tween_callback(func() -> void:
		if is_instance_valid(player) and player.global_position.distance_to(end_pos) <= 2.3:
			if player.has_method("take_damage"):
				player.call("take_damage", attack_damage)
		orb.queue_free()
	)
