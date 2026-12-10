class_name EnemyBase
extends CharacterBody3D

signal defeated(enemy: EnemyBase)

const WISP_MODEL := preload("res://assets/models/enemy_wisp.glb")
const SENTINEL_MODEL := preload("res://assets/models/enemy_sentinel.glb")

@export var enemy_type: String = "wisp" # dummy, warrior, wisp, sentinel, stalker, pyromancer, elite
var max_hp: float = 70.0
var hp: float = 70.0
var move_speed: float = 4.6
var attack_range: float = 11.0
var attack_damage: float = 12.0
var attack_cooldown: float = 2.0
var xp_reward: int = 35
var essence_reward: int = 25

var _health: HealthComponent
var _attack_timer: float = 1.0
var _special_timer: float = 4.5
var _stasis_timer: float = 0.0
var _dummy_regen_timer: float = 0.0
var _visual: Node3D
var _hp_fill_mesh: MeshInstance3D
var _hp_bar_root: Node3D
var _base_scale: Vector3 = Vector3.ONE
var _bob_phase: float = 0.0
var _is_dead: bool = false
var _nav_agent: NavigationAgent3D
var _nav_repath_timer: float = 0.0


func setup(kind: String, scale_rank: int = 1) -> void:
	enemy_type = kind
	add_to_group("enemies")
	collision_layer = 4
	collision_mask = 1 | 2

	var mult: float = 1.0 + float(scale_rank - 1) * 0.18
	var use_sentinel_mesh: bool = false
	var tint := Color(1.0, 1.0, 1.0)
	var cap_radius: float = 0.50
	var cap_height: float = 1.75
	_base_scale = Vector3.ONE

	match kind:
		"dummy":
			max_hp = 350.0 * mult
			move_speed = 0.0
			attack_range = 0.0
			attack_damage = 0.0
			attack_cooldown = 99.0
			xp_reward = 25
			essence_reward = 20
			use_sentinel_mesh = true
			tint = Color(0.86, 0.72, 0.44)
			cap_radius = 0.62
			cap_height = 2.1
		"warrior":
			max_hp = 92.0 * mult
			move_speed = 5.4
			attack_range = 2.8
			attack_damage = 14.0
			attack_cooldown = 1.45
			xp_reward = 45
			essence_reward = 32
			use_sentinel_mesh = true
			tint = Color(0.35, 0.68, 0.96)
			_base_scale = Vector3(0.92, 0.92, 0.92)
		"sentinel":
			max_hp = 165.0 * mult
			move_speed = 3.2
			attack_range = 3.6
			attack_damage = 22.0
			attack_cooldown = 2.2
			xp_reward = 68
			essence_reward = 48
			use_sentinel_mesh = true
			tint = Color(0.62, 0.66, 0.78)
			cap_radius = 0.72
			cap_height = 2.35
			_base_scale = Vector3(1.12, 1.12, 1.12)
		"stalker":
			max_hp = 64.0 * mult
			move_speed = 7.2
			attack_range = 2.6
			attack_damage = 15.0
			attack_cooldown = 1.25
			xp_reward = 52
			essence_reward = 38
			use_sentinel_mesh = false
			tint = Color(0.32, 0.96, 0.74)
			_base_scale = Vector3(0.95, 1.08, 0.95)
		"pyromancer":
			max_hp = 82.0 * mult
			move_speed = 4.2
			attack_range = 14.5
			attack_damage = 18.0
			attack_cooldown = 2.6
			xp_reward = 60
			essence_reward = 44
			use_sentinel_mesh = false
			tint = Color(1.0, 0.42, 0.14)
			_base_scale = Vector3(1.06, 1.06, 1.06)
		"elite":
			max_hp = 240.0 * mult
			move_speed = 4.6
			attack_range = 13.0
			attack_damage = 24.0
			attack_cooldown = 1.9
			xp_reward = 115
			essence_reward = 95
			use_sentinel_mesh = true
			tint = Color(0.98, 0.24, 0.54)
			cap_radius = 0.80
			cap_height = 2.6
			_base_scale = Vector3(1.32, 1.32, 1.32)
		_:
			# "wisp" ranged arcane caster
			max_hp = 70.0 * mult
			move_speed = 5.0
			attack_range = 12.5
			attack_damage = 11.0
			attack_cooldown = 2.1
			xp_reward = 38
			essence_reward = 28
			use_sentinel_mesh = false
			tint = Color(0.88, 0.34, 1.0)

	hp = max_hp
	_health = HealthComponent.new()
	_health.name = "HealthComponent"
	add_child(_health)
	_health.setup(max_hp)

	var col := CollisionShape3D.new()
	var cap := CapsuleShape3D.new()
	cap.radius = cap_radius
	cap.height = cap_height
	col.shape = cap
	col.position = Vector3(0.0, cap.height * 0.5, 0.0)
	add_child(col)

	var scene: PackedScene = SENTINEL_MODEL if use_sentinel_mesh else WISP_MODEL
	_visual = scene.instantiate() as Node3D
	if _visual:
		_visual.scale = _base_scale
		add_child(_visual)
		_tint_visual(_visual, tint, kind == "elite")

	if kind == "elite":
		_add_elite_crown(cap_height + 0.35)

	if kind != "dummy":
		_nav_agent = NavigationAgent3D.new()
		_nav_agent.name = "RecastNavAgent"
		_nav_agent.path_desired_distance = 0.9
		_nav_agent.target_desired_distance = 1.2
		_nav_agent.path_max_distance = 2.0
		add_child(_nav_agent)

	_build_floating_hp_bar(cap_height + 0.55)


func _tint_visual(node: Node, tint: Color, add_glow: bool) -> void:
	for child in node.get_children():
		if child is MeshInstance3D:
			var mi := child as MeshInstance3D
			var mat := StandardMaterial3D.new()
			mat.albedo_color = tint
			mat.roughness = 0.45
			mat.metallic = 0.35 if add_glow else 0.18
			if add_glow or enemy_type in ["wisp", "pyromancer", "stalker"]:
				mat.emission_enabled = true
				mat.emission = tint
				mat.emission_energy_multiplier = 1.35 if add_glow else 0.75
			mi.material_override = mat
		_tint_visual(child, tint, add_glow)


func _add_elite_crown(y_pos: float) -> void:
	var crown := MeshInstance3D.new()
	var tor := TorusMesh.new()
	tor.inner_radius = 0.32
	tor.outer_radius = 0.46
	crown.mesh = tor
	var mat := StandardMaterial3D.new()
	mat.albedo_color = Color(1.0, 0.84, 0.25)
	mat.emission_enabled = true
	mat.emission = Color(1.0, 0.78, 0.20)
	mat.emission_energy_multiplier = 3.8
	crown.material_override = mat
	crown.position = Vector3(0.0, y_pos, 0.0)
	add_child(crown)


func _build_floating_hp_bar(y_pos: float) -> void:
	_hp_bar_root = Node3D.new()
	_hp_bar_root.position = Vector3(0.0, y_pos, 0.0)
	add_child(_hp_bar_root)

	var bg := MeshInstance3D.new()
	var bg_mesh := QuadMesh.new()
	bg_mesh.size = Vector2(1.24, 0.16)
	bg.mesh = bg_mesh
	var bg_mat := StandardMaterial3D.new()
	bg_mat.albedo_color = Color(0.06, 0.06, 0.10, 0.85)
	bg_mat.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	bg_mat.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	bg_mat.billboard_mode = BaseMaterial3D.BILLBOARD_ENABLED
	bg.material_override = bg_mat
	_hp_bar_root.add_child(bg)

	_hp_fill_mesh = MeshInstance3D.new()
	var fg_mesh := QuadMesh.new()
	fg_mesh.size = Vector2(1.16, 0.11)
	_hp_fill_mesh.mesh = fg_mesh
	var fg_mat := StandardMaterial3D.new()
	fg_mat.albedo_color = Color(0.96, 0.26, 0.36) if enemy_type != "dummy" else Color(1.0, 0.82, 0.28)
	fg_mat.shading_mode = BaseMaterial3D.SHADING_MODE_UNSHADED
	fg_mat.billboard_mode = BaseMaterial3D.BILLBOARD_ENABLED
	_hp_fill_mesh.material_override = fg_mat
	_hp_fill_mesh.position = Vector3(0.0, 0.0, 0.01)
	_hp_bar_root.add_child(_hp_fill_mesh)


func _update_hp_bar() -> void:
	if _hp_fill_mesh == null:
		return
	var ratio: float = clampf(hp / maxf(max_hp, 1.0), 0.0, 1.0)
	_hp_fill_mesh.scale.x = maxf(0.01, ratio)


func apply_stasis(duration: float) -> void:
	_stasis_timer = maxf(_stasis_timer, duration)


func take_damage(amount: float, from_pos: Vector3) -> void:
	if _is_dead:
		return
	hp = maxf(0.0, hp - amount)
	if _health:
		_health.apply_damage(amount, from_pos)
	_dummy_regen_timer = 5.5
	_update_hp_bar()
	SfxManager.play_hit_impact()

	if enemy_type != "dummy":
		var knock: Vector3 = (global_position - from_pos).normalized()
		knock.y = 0.30
		var kb_scale: float = 4.2 if enemy_type in ["sentinel", "elite"] else 7.8
		velocity += knock * kb_scale

	if _visual:
		var tw := create_tween()
		tw.tween_property(_visual, "scale", _base_scale * Vector3(1.18, 0.84, 1.18), 0.05)
		tw.tween_property(_visual, "scale", _base_scale, 0.11)

	if hp <= 0.0:
		if enemy_type == "dummy":
			# Training dummy bursts with sparks and resets cleanly so player can keep practicing!
			hp = max_hp
			_update_hp_bar()
			GameState.add_xp_and_essence(xp_reward, essence_reward)
			SfxManager.play_rank_up()
			_spawn_death_burst(Color(1.0, 0.84, 0.30))
		else:
			_die()


func _die() -> void:
	_is_dead = true
	GameState.add_xp_and_essence(xp_reward, essence_reward)
	SfxManager.play_tone(220.0, 82.0, 0.16, 0.35)
	_spawn_death_burst(Color(0.95, 0.35, 0.85))
	defeated.emit(self)
	if _visual:
		var tw := create_tween()
		tw.tween_property(_visual, "scale", Vector3(0.05, 0.05, 0.05), 0.22)
		tw.tween_callback(queue_free)
	else:
		queue_free()


func _spawn_death_burst(col: Color) -> void:
	if get_parent() == null:
		return
	var pts := GPUParticles3D.new()
	pts.one_shot = true
	pts.explosiveness = 0.92
	var prof: Dictionary = PerformanceManager.get_profile()
	pts.amount = maxi(10, int(24.0 * float(prof["particle_ratio"])))
	pts.lifetime = 0.65
	var pmat := ParticleProcessMaterial.new()
	pmat.emission_shape = ParticleProcessMaterial.EMISSION_SHAPE_SPHERE
	pmat.emission_sphere_radius = 0.5
	pmat.direction = Vector3(0.0, 1.0, 0.0)
	pmat.spread = 85.0
	pmat.initial_velocity_min = 3.0
	pmat.initial_velocity_max = 7.5
	pmat.gravity = Vector3(0.0, -5.0, 0.0)
	pmat.color = col
	pts.process_material = pmat
	var sm := SphereMesh.new()
	sm.radius = 0.10
	sm.height = 0.20
	pts.draw_pass_1 = sm
	get_parent().add_child(pts)
	pts.global_position = global_position + Vector3(0.0, 1.1, 0.0)
	pts.emitting = true
	var tw := pts.create_tween()
	tw.tween_interval(0.9)
	tw.tween_callback(pts.queue_free)


func _physics_process(delta: float) -> void:
	if _is_dead:
		return

	if enemy_type == "dummy":
		if _dummy_regen_timer > 0.0:
			_dummy_regen_timer -= delta
		elif hp < max_hp:
			hp = minf(max_hp, hp + max_hp * 0.25 * delta)
			_update_hp_bar()
		if not is_on_floor():
			velocity.y -= 20.0 * delta
		move_and_slide()
		return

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
		if is_instance_valid(_nav_agent):
			_nav_repath_timer -= delta
			if _nav_repath_timer <= 0.0:
				_nav_repath_timer = 0.25
				_nav_agent.target_position = player.global_position
			if not _nav_agent.is_navigation_finished():
				var next_pt: Vector3 = _nav_agent.get_next_path_position()
				var nav_flat := Vector3(next_pt.x - global_position.x, 0.0, next_pt.z - global_position.z)
				if nav_flat.length_squared() > 0.04:
					dir = nav_flat.normalized()
		velocity.x = lerpf(velocity.x, dir.x * move_speed, 1.0 - exp(-6.0 * delta))
		velocity.z = lerpf(velocity.z, dir.z * move_speed, 1.0 - exp(-6.0 * delta))
	else:
		velocity.x = lerpf(velocity.x, 0.0, 1.0 - exp(-8.0 * delta))
		velocity.z = lerpf(velocity.z, 0.0, 1.0 - exp(-8.0 * delta))

	_bob_phase += delta * 3.8
	if _visual and enemy_type in ["wisp", "pyromancer"]:
		_visual.position.y = sin(_bob_phase) * 0.18

	# Stalker periodic blink-flank behind player
	if enemy_type == "stalker":
		_special_timer -= delta
		if _special_timer <= 0.0 and dist > 3.5 and dist < 16.0:
			_special_timer = 4.2
			var flank_ang: float = randf() * TAU
			var dest: Vector3 = player.global_position + Vector3(cos(flank_ang) * 3.0, 0.0, sin(flank_ang) * 3.0)
			dest.x = clampf(dest.x, -26.0, 26.0)
			dest.z = clampf(dest.z, -26.0, 26.0)
			global_position = dest
			SfxManager.play_blink()

	_attack_timer -= delta
	if _attack_timer <= 0.0 and dist <= attack_range:
		_attack_timer = attack_cooldown
		_perform_attack(player)

	move_and_slide()


func _spawn_telegraph_ring(pos: Vector3, radius: float, col: Color, duration: float) -> void:
	if get_parent() == null:
		return
	var ring := MeshInstance3D.new()
	var tor := TorusMesh.new()
	tor.inner_radius = radius * 0.84
	tor.outer_radius = radius
	ring.mesh = tor
	var mat := StandardMaterial3D.new()
	mat.albedo_color = Color(col.r, col.g, col.b, 0.82)
	mat.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	mat.emission_enabled = true
	mat.emission = col
	mat.emission_energy_multiplier = 3.2
	ring.material_override = mat
	get_parent().add_child(ring)
	ring.global_position = Vector3(pos.x, 0.12, pos.z)
	var tw := ring.create_tween()
	tw.tween_property(ring, "scale", Vector3(1.08, 1.0, 1.08), duration)
	tw.tween_callback(ring.queue_free)


func _perform_attack(player: Node3D) -> void:
	match enemy_type:
		"warrior", "stalker":
			if _visual:
				var tw := create_tween()
				tw.tween_property(_visual, "position:z", -0.45, 0.12)
				tw.tween_property(_visual, "position:z", 0.0, 0.16)
			if player.has_method("take_damage"):
				player.call("take_damage", attack_damage)
		"sentinel":
			# Telegraphed Heavy Shield Slam AoE
			var slam_pos: Vector3 = global_position
			_spawn_telegraph_ring(slam_pos, 4.2, Color(1.0, 0.25, 0.25), 0.55)
			await get_tree().create_timer(0.55).timeout
			if not is_inside_tree() or _is_dead:
				return
			SfxManager.play_destruction(false)
			if is_instance_valid(player) and player.global_position.distance_to(slam_pos) <= 4.4:
				if player.has_method("take_damage"):
					player.call("take_damage", attack_damage)
		"pyromancer":
			# Delayed Fire Pillar telegraph under player
			var target_pos: Vector3 = player.global_position
			_spawn_telegraph_ring(target_pos, 2.8, Color(1.0, 0.42, 0.10), 0.85)
			await get_tree().create_timer(0.85).timeout
			if not is_inside_tree() or _is_dead:
				return
			SfxManager.play_spell_sfx("fire", false)
			_spawn_death_burst(Color(1.0, 0.42, 0.10))
			if is_instance_valid(player) and player.global_position.distance_to(target_pos) <= 3.0:
				if player.has_method("take_damage"):
					player.call("take_damage", attack_damage)
		"elite":
			# 3-Orb Arcane Fan Burst
			for offset_i in [-1, 0, 1]:
				_fire_orb(player, Color(0.98, 0.22, 0.52), float(offset_i) * 1.8)
		_:
			# Shadow Wisp single magenta orb
			_fire_orb(player, Color(0.92, 0.22, 0.96), 0.0)


func _fire_orb(player: Node3D, col: Color, lateral_spread: float) -> void:
	if get_parent() == null:
		return
	var orb := MeshInstance3D.new()
	var sph := SphereMesh.new()
	sph.radius = 0.26
	sph.height = 0.52
	orb.mesh = sph
	var mat := StandardMaterial3D.new()
	mat.albedo_color = col
	mat.emission_enabled = true
	mat.emission = col
	mat.emission_energy_multiplier = 4.2
	orb.material_override = mat
	get_parent().add_child(orb)
	var start_pos: Vector3 = global_position + Vector3(0.0, 1.35, 0.0)
	var to_p: Vector3 = (player.global_position - global_position).normalized()
	var right: Vector3 = Vector3(-to_p.z, 0.0, to_p.x)
	var end_pos: Vector3 = player.global_position + Vector3(0.0, 1.0, 0.0) + right * lateral_spread
	orb.global_position = start_pos
	var tw := orb.create_tween()
	tw.tween_property(orb, "global_position", end_pos, 0.58)
	tw.tween_callback(func() -> void:
		if is_instance_valid(player) and player.global_position.distance_to(end_pos) <= 2.3:
			if player.has_method("take_damage"):
				player.call("take_damage", attack_damage)
		orb.queue_free()
	)
