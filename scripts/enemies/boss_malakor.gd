class_name BossMalakor
extends CharacterBody3D

signal boss_defeated

const BOSS_MODEL := preload("res://assets/models/boss_malakor.glb")

var max_hp: float = 620.0
var hp: float = 620.0
var phase: int = 1
var _attack_timer: float = 2.0
var _blink_timer: float = 5.5
var _stasis_timer: float = 0.0
var _visual: Node3D
var _is_dead: bool = false
var spell_executor: SpellExecutor


func setup(scale_rank: int, executor: SpellExecutor) -> void:
	spell_executor = executor
	add_to_group("enemies")
	collision_layer = 4
	collision_mask = 1 | 2

	max_hp = 520.0 + float(scale_rank - 1) * 110.0
	hp = max_hp

	var col := CollisionShape3D.new()
	var cap := CapsuleShape3D.new()
	cap.radius = 0.95
	cap.height = 3.5
	col.shape = cap
	col.position = Vector3(0.0, 1.75, 0.0)
	add_child(col)

	_visual = BOSS_MODEL.instantiate() as Node3D
	if _visual:
		add_child(_visual)

	GameState.boss_hud_changed.emit(true, "MALAKOR, THE RIFT ARCHMAGE", 1.0, 1)


func apply_stasis(duration: float) -> void:
	_stasis_timer = maxf(_stasis_timer, duration * 0.45)


func take_damage(amount: float, _from_pos: Vector3) -> void:
	if _is_dead:
		return
	hp = maxf(0.0, hp - amount)
	if _visual:
		var tw := create_tween()
		tw.tween_property(_visual, "scale", Vector3(1.08, 0.94, 1.08), 0.05)
		tw.tween_property(_visual, "scale", Vector3.ONE, 0.09)

	if phase == 1 and hp <= max_hp * 0.5:
		phase = 2
		SfxManager.play_explosion()
		if spell_executor:
			spell_executor.spawn_magic_circle(global_position + Vector3(0.0, 0.2, 0.0), Color(0.98, 0.16, 0.42), 5.5, 2.0, false)

	GameState.boss_hud_changed.emit(true, "MALAKOR, THE RIFT ARCHMAGE", hp / max_hp, phase)

	if hp <= 0.0:
		_trigger_cinematic_finisher()


func _trigger_cinematic_finisher() -> void:
	_is_dead = true
	GameState.boss_hud_changed.emit(false, "", 0.0, phase)
	SfxManager.play_explosion()
	if spell_executor:
		spell_executor.spawn_magic_circle(global_position + Vector3(0.0, 1.2, 0.0), Color(1.0, 0.80, 0.28), 6.0, 1.6, false)

	# Brief dramatic slow-mo anime finisher
	Engine.time_scale = 0.25
	await get_tree().create_timer(0.32, true, false, true).timeout
	Engine.time_scale = 1.0
	if not is_inside_tree():
		return

	GameState.add_xp_and_essence(240, 220)
	SfxManager.play_rank_up()
	boss_defeated.emit()
	queue_free()


func _physics_process(delta: float) -> void:
	if _is_dead:
		return
	if _stasis_timer > 0.0:
		_stasis_timer = maxf(0.0, _stasis_timer - delta)
		return
	if not is_on_floor():
		velocity.y -= 20.0 * delta

	var players := get_tree().get_nodes_in_group("player")
	if players.is_empty():
		return
	var player := players[0] as Node3D
	if not is_instance_valid(player):
		return

	var flat := Vector3(player.global_position.x - global_position.x, 0.0, player.global_position.z - global_position.z)
	if flat.length() > 0.1 and _visual:
		_visual.rotation.y = lerp_angle(_visual.rotation.y, atan2(-flat.x, -flat.z), 1.0 - exp(-6.0 * delta))

	if flat.length() > 12.0:
		var dir: Vector3 = flat.normalized()
		var spd: float = 4.8 if phase == 2 else 3.4
		velocity.x = lerpf(velocity.x, dir.x * spd, 1.0 - exp(-5.0 * delta))
		velocity.z = lerpf(velocity.z, dir.z * spd, 1.0 - exp(-5.0 * delta))
	else:
		velocity.x = lerpf(velocity.x, 0.0, 1.0 - exp(-6.0 * delta))
		velocity.z = lerpf(velocity.z, 0.0, 1.0 - exp(-6.0 * delta))

	_attack_timer -= delta
	if _attack_timer <= 0.0:
		_attack_timer = 1.85 if phase == 2 else 2.6
		_cast_rift_barrage(player)

	_blink_timer -= delta
	if _blink_timer <= 0.0:
		_blink_timer = 4.6 if phase == 2 else 6.8
		var angle: float = randf() * TAU
		var new_pos: Vector3 = player.global_position + Vector3(cos(angle) * 11.0, 0.0, sin(angle) * 11.0)
		new_pos.x = clampf(new_pos.x, -20.0, 20.0)
		new_pos.z = clampf(new_pos.z, -20.0, 20.0)
		new_pos.y = 0.2
		global_position = new_pos
		if spell_executor:
			spell_executor.spawn_magic_circle(new_pos + Vector3(0.0, 0.2, 0.0), Color(0.95, 0.18, 0.45), 2.8, 0.9, false)

	move_and_slide()


func _cast_rift_barrage(player: Node3D) -> void:
	var bolts: int = 3 if phase == 2 else 2
	var col := Color(0.98, 0.18, 0.44) if phase == 2 else Color(0.68, 0.26, 1.0)
	for i in bolts:
		var orb := MeshInstance3D.new()
		var sph := SphereMesh.new()
		sph.radius = 0.38
		sph.height = 0.76
		orb.mesh = sph
		var mat := StandardMaterial3D.new()
		mat.albedo_color = col
		mat.emission_enabled = true
		mat.emission = col
		mat.emission_energy_multiplier = 5.0
		orb.material_override = mat
		get_parent().add_child(orb)

		var start_p: Vector3 = global_position + Vector3(0.0, 2.5, 0.0)
		var spread := Vector3(randf_range(-2.2, 2.2), 0.0, randf_range(-2.2, 2.2))
		var target_p: Vector3 = player.global_position + Vector3(0.0, 0.9, 0.0) + spread
		orb.global_position = start_p
		var tw := orb.create_tween()
		tw.tween_property(orb, "global_position", target_p, 0.72)
		tw.tween_callback(func() -> void:
			if is_instance_valid(player) and player.global_position.distance_to(target_p) <= 2.8:
				if player.has_method("take_damage"):
					player.call("take_damage", 16.0 if phase == 2 else 12.0)
			orb.queue_free()
		)
