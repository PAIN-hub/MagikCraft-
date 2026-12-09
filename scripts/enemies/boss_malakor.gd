class_name BossMalakor
extends CharacterBody3D

signal boss_defeated

const BOSS_MODEL := preload("res://assets/models/boss_malakor.glb")

var max_hp: float = 720.0
var hp: float = 720.0
var phase: int = 1
var _health: HealthComponent
var _attack_timer: float = 2.0
var _special_timer: float = 5.0
var _blink_timer: float = 5.5
var _stasis_timer: float = 0.0
var _visual: Node3D
var _is_dead: bool = false
var spell_executor: SpellExecutor
var map_builder: MapBuilder


func setup(scale_rank: int, executor: SpellExecutor, builder: MapBuilder = null) -> void:
	spell_executor = executor
	map_builder = builder
	add_to_group("enemies")
	add_to_group("boss")
	collision_layer = 4
	collision_mask = 1 | 2

	max_hp = 640.0 + float(scale_rank - 1) * 130.0
	hp = max_hp
	_health = HealthComponent.new()
	_health.name = "HealthComponent"
	add_child(_health)
	_health.setup(max_hp)

	var col := CollisionShape3D.new()
	var cap := CapsuleShape3D.new()
	cap.radius = 1.0
	cap.height = 3.6
	col.shape = cap
	col.position = Vector3(0.0, 1.8, 0.0)
	add_child(col)

	_visual = BOSS_MODEL.instantiate() as Node3D
	if _visual:
		add_child(_visual)

	SfxManager.play_boss_roar()
	GameState.boss_hud_changed.emit(true, "MALAKOR, THE RIFT ARCHMAGE", 1.0, 1)


func apply_stasis(duration: float) -> void:
	_stasis_timer = maxf(_stasis_timer, duration * 0.42)


func take_damage(amount: float, from_pos: Vector3) -> void:
	if _is_dead:
		return
	hp = maxf(0.0, hp - amount)
	if _health:
		_health.apply_damage(amount, from_pos)
	SfxManager.play_hit_impact()

	if _visual:
		var tw := create_tween()
		tw.tween_property(_visual, "scale", Vector3(1.08, 0.94, 1.08), 0.05)
		tw.tween_property(_visual, "scale", Vector3.ONE, 0.09)

	if phase == 1 and hp <= max_hp * 0.65:
		_enter_phase(2)
	elif phase == 2 and hp <= max_hp * 0.30:
		_enter_phase(3)

	GameState.boss_hud_changed.emit(true, "MALAKOR, THE RIFT ARCHMAGE", hp / max_hp, phase)

	if hp <= 0.0:
		_trigger_cinematic_finisher()


func _enter_phase(new_phase: int) -> void:
	phase = new_phase
	SfxManager.play_boss_roar()
	SfxManager.play_explosion()
	var col: Color = Color(0.98, 0.16, 0.42) if phase == 2 else Color(0.55, 0.06, 0.92)
	if map_builder:
		map_builder.sync_sky_for_spell(col, 3.2, 0.65)
	if spell_executor:
		spell_executor.spawn_magic_circle(global_position + Vector3(0.0, 0.2, 0.0), col, 6.2, 2.2, false)
	if phase == 2:
		_summon_minions(2)


func _summon_minions(count: int) -> void:
	if get_parent() == null:
		return
	for i in count:
		var ang: float = float(i) * PI + 0.6
		var minion := EnemyBase.new()
		get_parent().add_child(minion)
		minion.global_position = global_position + Vector3(cos(ang) * 4.5, 0.3, sin(ang) * 4.5)
		minion.setup("wisp", GameState.mage_rank)


func _trigger_cinematic_finisher() -> void:
	_is_dead = true
	GameState.boss_hud_changed.emit(false, "", 0.0, phase)
	SfxManager.play_explosion()
	if map_builder:
		map_builder.sync_sky_for_spell(Color(1.0, 0.84, 0.30), 2.0, 0.10)
	if spell_executor:
		spell_executor.spawn_magic_circle(global_position + Vector3(0.0, 1.2, 0.0), Color(1.0, 0.80, 0.28), 7.5, 1.8, false)

	Engine.time_scale = 0.25
	await get_tree().create_timer(0.35, true, false, true).timeout
	Engine.time_scale = 1.0
	if not is_inside_tree():
		return

	GameState.add_xp_and_essence(320, 280)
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

	if flat.length() > 11.5:
		var dir: Vector3 = flat.normalized()
		var spd: float = 3.4 + float(phase - 1) * 1.2
		velocity.x = lerpf(velocity.x, dir.x * spd, 1.0 - exp(-5.0 * delta))
		velocity.z = lerpf(velocity.z, dir.z * spd, 1.0 - exp(-5.0 * delta))
	else:
		velocity.x = lerpf(velocity.x, 0.0, 1.0 - exp(-6.0 * delta))
		velocity.z = lerpf(velocity.z, 0.0, 1.0 - exp(-6.0 * delta))

	_attack_timer -= delta
	if _attack_timer <= 0.0:
		_attack_timer = maxf(1.35, 2.5 - float(phase - 1) * 0.45)
		_cast_rift_barrage(player)

	if phase >= 2:
		_special_timer -= delta
		if _special_timer <= 0.0:
			_special_timer = 4.6 if phase == 2 else 3.4
			_cast_crimson_pillars(player)

	_blink_timer -= delta
	if _blink_timer <= 0.0:
		_blink_timer = maxf(3.2, 6.4 - float(phase - 1) * 1.4)
		var angle: float = randf() * TAU
		var new_pos: Vector3 = player.global_position + Vector3(cos(angle) * 11.0, 0.0, sin(angle) * 11.0)
		new_pos.x = clampf(new_pos.x, -21.0, 21.0)
		new_pos.z = clampf(new_pos.z, -21.0, 21.0)
		new_pos.y = 0.2
		global_position = new_pos
		SfxManager.play_blink()
		if spell_executor:
			var bcol := Color(0.95, 0.18, 0.45) if phase < 3 else Color(0.60, 0.12, 1.0)
			spell_executor.spawn_magic_circle(new_pos + Vector3(0.0, 0.2, 0.0), bcol, 3.0, 0.9, false)

	move_and_slide()


func _cast_rift_barrage(player: Node3D) -> void:
	var bolts: int = 2 + phase
	var col := Color(0.68, 0.26, 1.0)
	if phase == 2:
		col = Color(0.98, 0.18, 0.44)
	elif phase == 3:
		col = Color(0.42, 0.08, 0.95)

	for i in bolts:
		var orb := MeshInstance3D.new()
		var sph := SphereMesh.new()
		sph.radius = 0.40
		sph.height = 0.80
		orb.mesh = sph
		var mat := StandardMaterial3D.new()
		mat.albedo_color = col
		mat.emission_enabled = true
		mat.emission = col
		mat.emission_energy_multiplier = 5.2
		orb.material_override = mat
		get_parent().add_child(orb)

		var start_p: Vector3 = global_position + Vector3(0.0, 2.5, 0.0)
		var spread := Vector3(randf_range(-2.6, 2.6), 0.0, randf_range(-2.6, 2.6))
		var target_p: Vector3 = player.global_position + Vector3(0.0, 0.9, 0.0) + spread
		orb.global_position = start_p
		var tw := orb.create_tween()
		tw.tween_property(orb, "global_position", target_p, 0.68)
		tw.tween_callback(func() -> void:
			if is_instance_valid(player) and player.global_position.distance_to(target_p) <= 2.9:
				if player.has_method("take_damage"):
					player.call("take_damage", 11.0 + float(phase) * 3.5)
			orb.queue_free()
		)


func _cast_crimson_pillars(player: Node3D) -> void:
	if get_parent() == null:
		return
	var pillar_count: int = 2 if phase == 2 else 3
	var col := Color(1.0, 0.18, 0.36) if phase == 2 else Color(0.62, 0.10, 1.0)
	for i in pillar_count:
		var target_p: Vector3 = player.global_position + Vector3(randf_range(-3.5, 3.5), 0.0, randf_range(-3.5, 3.5))
		var ring := MeshInstance3D.new()
		var tor := TorusMesh.new()
		tor.inner_radius = 2.1
		tor.outer_radius = 2.6
		ring.mesh = tor
		var rmat := StandardMaterial3D.new()
		rmat.albedo_color = col
		rmat.emission_enabled = true
		rmat.emission = col
		rmat.emission_energy_multiplier = 4.0
		ring.material_override = rmat
		get_parent().add_child(ring)
		ring.global_position = Vector3(target_p.x, 0.14, target_p.z)

		_erupt_pillar_after_delay(ring, target_p, col, player)


func _erupt_pillar_after_delay(ring: MeshInstance3D, pos: Vector3, col: Color, player: Node3D) -> void:
	await get_tree().create_timer(0.95).timeout
	if is_instance_valid(ring):
		ring.queue_free()
	if not is_inside_tree() or _is_dead or get_parent() == null:
		return
	SfxManager.play_destruction(false)
	var col_mesh := MeshInstance3D.new()
	var cyl := CylinderMesh.new()
	cyl.top_radius = 1.6
	cyl.bottom_radius = 2.1
	cyl.height = 11.0
	col_mesh.mesh = cyl
	var mat := StandardMaterial3D.new()
	mat.albedo_color = Color(col.r, col.g, col.b, 0.78)
	mat.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	mat.emission_enabled = true
	mat.emission = col
	mat.emission_energy_multiplier = 6.0
	col_mesh.material_override = mat
	get_parent().add_child(col_mesh)
	col_mesh.global_position = Vector3(pos.x, 5.5, pos.z)
	if is_instance_valid(player) and player.global_position.distance_to(pos) <= 3.1:
		if player.has_method("take_damage"):
			player.call("take_damage", 18.0 + float(phase) * 3.0)
	var tw := col_mesh.create_tween()
	tw.tween_property(mat, "albedo_color:a", 0.0, 0.55)
	tw.tween_callback(col_mesh.queue_free)
