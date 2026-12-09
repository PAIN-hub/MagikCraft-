class_name PlayerController
extends CharacterBody3D

const MAGE_MODEL := preload("res://assets/models/mage_character.glb")

@export var move_speed: float = 8.4
@export var jump_velocity: float = 8.8
@export var gravity: float = 22.0
@export var blink_distance: float = 9.5
@export var blink_cooldown: float = 1.65

var camera_rig: CameraRig
var spell_executor: SpellExecutor
var joystick_vector: Vector2 = Vector2.ZERO

var _visual_root: Node3D
var _animator: CharacterAnimationController
var _health: HealthComponent
var _blink_cd_left: float = 0.0
var _invuln_timer: float = 0.0
var _melee_cd_left: float = 0.0
var _melee_combo: int = 0
var _step_timer: float = 0.0
var _spell_cooldowns: Dictionary = {}

var _is_holding_cast: bool = false
var _hold_time: float = 0.0
var _cinematic_triggered: bool = false
var _cast_ring_node: MeshInstance3D
var _cast_rim_light: OmniLight3D


func _ready() -> void:
	add_to_group("player")
	collision_layer = 1
	collision_mask = 1 | 2

	var col := CollisionShape3D.new()
	var cap := CapsuleShape3D.new()
	cap.radius = 0.42
	cap.height = 1.74
	col.shape = cap
	col.position = Vector3(0.0, 0.87, 0.0)
	add_child(col)

	_health = HealthComponent.new()
	_health.name = "HealthComponent"
	add_child(_health)
	_health.setup(GameState.player_max_hp)

	_visual_root = Node3D.new()
	_visual_root.name = "VisualRoot"
	add_child(_visual_root)

	var model_inst := MAGE_MODEL.instantiate() as Node3D
	if model_inst:
		model_inst.rotation.y = PI
		_visual_root.add_child(model_inst)
		_animator = CharacterAnimationController.new()
		add_child(_animator)
		_animator.bind_model(model_inst)
		_animator.equip_weapon_scene(GameState.get_active_weapon_model_path())

	GameState.weapon_changed.connect(_on_weapon_changed)


func _on_weapon_changed(_weapon_id: String, _style_id: String) -> void:
	if _animator:
		_animator.equip_weapon_scene(GameState.get_active_weapon_model_path())


func get_facing_forward() -> Vector3:
	if _visual_root:
		return -_visual_root.global_transform.basis.z.normalized()
	return -global_transform.basis.z.normalized()


func get_facing_right() -> Vector3:
	if _visual_root:
		return _visual_root.global_transform.basis.x.normalized()
	return global_transform.basis.x.normalized()


func set_first_person_visibility(is_fpp: bool) -> void:
	if _visual_root == null:
		return
	for mesh_name in ["Head_And_Neck", "Head", "Flowing_Hair_Outer", "Flowing_Hair_Inner"]:
		var n := _visual_root.find_child(mesh_name, true, false) as Node3D
		if n:
			n.visible = not is_fpp


func get_spell_cooldown_remaining(spell_id: String) -> float:
	return float(_spell_cooldowns.get(spell_id, 0.0))


func trigger_jump() -> void:
	if _cinematic_triggered:
		return
	if is_on_floor():
		velocity.y = jump_velocity
		SfxManager.play_tone(260.0, 460.0, 0.10, 0.05)


func trigger_blink_dash() -> void:
	if _blink_cd_left > 0.0 or _cinematic_triggered:
		return
	_blink_cd_left = blink_cooldown
	_invuln_timer = 0.35
	if _animator:
		_animator.trigger_dodge()

	var dir: Vector3 = _get_move_direction()
	if dir.length_squared() < 0.01 and camera_rig:
		dir = camera_rig.get_flat_forward()
	dir = dir.normalized()

	var start_pos: Vector3 = global_position
	_spawn_blink_afterimage(start_pos)
	if spell_executor:
		spell_executor.spawn_magic_circle(start_pos + Vector3(0.0, 0.15, 0.0), Color(0.30, 0.85, 1.0), 1.25, 0.55, false)

	var space := get_world_3d().direct_space_state
	var q := PhysicsRayQueryParameters3D.create(
		start_pos + Vector3(0.0, 1.0, 0.0),
		start_pos + Vector3(0.0, 1.0, 0.0) + dir * blink_distance
	)
	q.collision_mask = 1 | 2
	var hit: Dictionary = space.intersect_ray(q)
	var dest: Vector3 = start_pos + dir * blink_distance
	if not hit.is_empty():
		dest = Vector3(hit["position"]) - dir * 0.75
		dest.y = start_pos.y

	global_position = dest
	_visual_root.rotation.y = atan2(-dir.x, -dir.z)
	SfxManager.play_blink()
	if spell_executor:
		spell_executor.spawn_magic_circle(dest + Vector3(0.0, 0.15, 0.0), Color(0.45, 0.92, 1.0), 1.45, 0.55, false)
	if camera_rig:
		camera_rig.trigger_dash_fov()
		camera_rig.add_trauma(0.18)


func trigger_normal_attack() -> void:
	if _melee_cd_left > 0.0 or _cinematic_triggered:
		return
	var weapon_data: Dictionary = GameState.ARTIFACTS.get(GameState.equipped_weapon, GameState.ARTIFACTS["staff"])
	var dmg: float = float(weapon_data["damage"]) * (1.0 + float(GameState.mage_rank - 1) * 0.12)
	var reach: float = float(weapon_data["range"])
	var atk_speed: float = float(weapon_data["speed"])

	_melee_cd_left = 0.38 / atk_speed
	_melee_combo = (_melee_combo + 1) % 3
	if _animator:
		_animator.trigger_melee_swing(_melee_combo)
	SfxManager.play_melee()

	var fwd: Vector3 = -_visual_root.global_transform.basis.z.normalized()
	if camera_rig:
		var lt: Node3D = camera_rig.get_locked_target()
		if lt != null:
			var flat_to := Vector3(lt.global_position.x - global_position.x, 0.0, lt.global_position.z - global_position.z)
			if flat_to.length_squared() > 0.01:
				fwd = flat_to.normalized()
		else:
			fwd = camera_rig.get_flat_forward()
		_visual_root.rotation.y = atan2(-fwd.x, -fwd.z)

	var hit_center: Vector3 = global_position + fwd * (reach * 0.55) + Vector3(0.0, 1.1, 0.0)
	_spawn_melee_arc(hit_center, fwd, reach * 0.45)

	for enemy in get_tree().get_nodes_in_group("enemies"):
		if enemy is Node3D and enemy.global_position.distance_to(hit_center) <= reach:
			if enemy.has_method("take_damage"):
				enemy.call("take_damage", dmg, global_position)
			if camera_rig:
				camera_rig.add_trauma(0.14)

	for prop in get_tree().get_nodes_in_group("destructible"):
		if prop is DestructibleProp and prop.global_position.distance_to(hit_center) <= reach:
			prop.apply_magic_damage(dmg, global_position, 9.0)


func on_spell_button_down() -> void:
	var sid: String = GameState.selected_spell
	if get_spell_cooldown_remaining(sid) > 0.0:
		return
	var spell_data: Dictionary = SpellDatabase.get_spell(sid)
	if GameState.player_mana < float(spell_data["mana"]):
		return
	_is_holding_cast = true
	_hold_time = 0.0
	_cinematic_triggered = false


func on_spell_button_up() -> void:
	if not _is_holding_cast:
		return
	_is_holding_cast = false
	var was_super: bool = _cinematic_triggered
	_end_hold_cast_visuals(was_super)
	if not was_super and _animator:
		_animator.trigger_cast_quick()
	_fire_selected_spell(was_super)


func _end_hold_cast_visuals(did_release: bool = false) -> void:
	_cinematic_triggered = false
	if _animator:
		_animator.set_hand_sign_active(false)
	if camera_rig:
		camera_rig.end_hand_sign_cinematic(did_release)
	if is_instance_valid(_cast_ring_node):
		_cast_ring_node.queue_free()
		_cast_ring_node = null
	if is_instance_valid(_cast_rim_light):
		_cast_rim_light.queue_free()
		_cast_rim_light = null


func _fire_selected_spell(is_supercharged: bool) -> void:
	var sid: String = GameState.selected_spell
	var spell_data: Dictionary = SpellDatabase.get_spell(sid)
	var cost: float = float(spell_data["mana"])
	if not GameState.consume_mana(cost):
		return
	_spell_cooldowns[sid] = 2.6 if is_supercharged else 0.95
	var origin: Vector3 = global_position + Vector3(0.0, 1.45, 0.0)
	var aim_dir: Vector3 = camera_rig.get_aim_direction() if camera_rig else -_visual_root.global_transform.basis.z.normalized()
	_visual_root.rotation.y = atan2(-aim_dir.x, -aim_dir.z)
	if spell_executor:
		spell_executor.cast_spell(sid, origin, aim_dir, is_supercharged)


func take_damage(amount: float) -> void:
	if _invuln_timer > 0.0 or _cinematic_triggered:
		return
	GameState.damage_player(amount)
	if _health:
		_health.apply_damage(amount, global_position)
	if _animator:
		_animator.trigger_hit_react()
	if camera_rig:
		camera_rig.add_trauma(0.32)
	if GameState.player_hp <= 0.0:
		global_position = Vector3(0.0, 1.5, 8.0)
		GameState.heal_player_full()
		if _health:
			_health.setup(GameState.player_max_hp)


func get_blink_cooldown_ratio() -> float:
	if blink_cooldown <= 0.0:
		return 0.0
	return clampf(_blink_cd_left / blink_cooldown, 0.0, 1.0)


func _get_move_direction() -> Vector3:
	var input_v: Vector2 = joystick_vector
	if input_v.length_squared() < 0.01:
		input_v = Vector2(
			Input.get_action_strength("move_right") - Input.get_action_strength("move_left"),
			Input.get_action_strength("move_back") - Input.get_action_strength("move_forward")
		)
	if input_v.length_squared() < 0.01:
		return Vector3.ZERO
	if input_v.length() > 1.0:
		input_v = input_v.normalized()
	var fwd: Vector3 = camera_rig.get_flat_forward() if camera_rig else Vector3.FORWARD
	var right: Vector3 = camera_rig.get_flat_right() if camera_rig else Vector3.RIGHT
	return (right * input_v.x - fwd * input_v.y).normalized()


func _physics_process(delta: float) -> void:
	_blink_cd_left = maxf(0.0, _blink_cd_left - delta)
	_invuln_timer = maxf(0.0, _invuln_timer - delta)
	_melee_cd_left = maxf(0.0, _melee_cd_left - delta)
	for sid in _spell_cooldowns.keys():
		var rem: float = float(_spell_cooldowns[sid]) - delta
		if rem <= 0.0:
			_spell_cooldowns.erase(sid)
		else:
			_spell_cooldowns[sid] = rem
	GameState.regen_mana(delta)

	if Input.is_action_just_pressed("jump"):
		trigger_jump()
	if Input.is_action_just_pressed("blink_dash"):
		trigger_blink_dash()

	if _is_holding_cast:
		var rt_delta: float = delta / maxf(Engine.time_scale, 0.05)
		_hold_time += rt_delta
		if not _cinematic_triggered and _hold_time >= 0.22:
			_cinematic_triggered = true
			var sdata: Dictionary = SpellDatabase.get_spell(GameState.selected_spell)
			var scol: Color = sdata["color"]
			SfxManager.play_hand_sign()
			if _animator:
				_animator.set_hand_sign_active(true)
			if camera_rig:
				camera_rig.start_hand_sign_cinematic(String(sdata["seal_text"]))
			if spell_executor:
				_cast_ring_node = spell_executor.spawn_magic_circle(
					global_position + Vector3(0.0, 0.14, 0.0),
					scol,
					2.4,
					2.4,
					false
				)
				if spell_executor.map_builder:
					spell_executor.map_builder.sync_sky_for_spell(scol, 1.5, 0.55)
			_cast_rim_light = OmniLight3D.new()
			_cast_rim_light.light_color = scol
			_cast_rim_light.light_energy = 4.2
			_cast_rim_light.omni_range = 6.5
			_visual_root.add_child(_cast_rim_light)
			_cast_rim_light.position = Vector3(0.0, 1.42, -0.82)
		if _cinematic_triggered and is_instance_valid(_cast_rim_light):
			_cast_rim_light.light_energy = 3.8 + sin(_hold_time * 14.0) * 1.4
		if _cinematic_triggered and _hold_time >= 1.65:
			on_spell_button_up()

	if not is_on_floor():
		velocity.y -= gravity * delta

	var move_dir: Vector3 = Vector3.ZERO if _cinematic_triggered else _get_move_direction()
	if move_dir.length_squared() > 0.01:
		velocity.x = lerpf(velocity.x, move_dir.x * move_speed, 1.0 - exp(-12.0 * delta))
		velocity.z = lerpf(velocity.z, move_dir.z * move_speed, 1.0 - exp(-12.0 * delta))
		var target_yaw: float = atan2(-move_dir.x, -move_dir.z)
		_visual_root.rotation.y = lerp_angle(_visual_root.rotation.y, target_yaw, 1.0 - exp(-14.0 * delta))
	else:
		velocity.x = lerpf(velocity.x, 0.0, 1.0 - exp(-14.0 * delta))
		velocity.z = lerpf(velocity.z, 0.0, 1.0 - exp(-14.0 * delta))

	move_and_slide()

	var flat_speed: float = Vector2(velocity.x, velocity.z).length()
	if is_on_floor() and flat_speed > 2.2:
		_step_timer -= delta
		if _step_timer <= 0.0:
			_step_timer = 0.34
			SfxManager.play_footstep()
	else:
		_step_timer = 0.08

	if _animator:
		_animator.update_pose(delta, flat_speed, is_on_floor(), GameState.equipped_weapon)


func _spawn_blink_afterimage(pos: Vector3) -> void:
	var ghost := MeshInstance3D.new()
	var cap := CapsuleMesh.new()
	cap.radius = 0.34
	cap.height = 1.65
	ghost.mesh = cap
	var mat := StandardMaterial3D.new()
	mat.albedo_color = Color(0.30, 0.85, 1.0, 0.65)
	mat.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	mat.emission_enabled = true
	mat.emission = Color(0.30, 0.85, 1.0)
	mat.emission_energy_multiplier = 3.2
	ghost.material_override = mat
	get_parent().add_child(ghost)
	ghost.global_position = pos + Vector3(0.0, 0.90, 0.0)
	var tw := ghost.create_tween()
	tw.tween_property(mat, "albedo_color:a", 0.0, 0.42)
	tw.tween_callback(ghost.queue_free)


func _spawn_melee_arc(pos: Vector3, fwd: Vector3, rad: float) -> void:
	var arc := MeshInstance3D.new()
	var tor := TorusMesh.new()
	tor.inner_radius = rad * 0.72
	tor.outer_radius = rad
	arc.mesh = tor
	var mat := StandardMaterial3D.new()
	var col := Color(0.35, 0.88, 1.0, 0.75)
	if GameState.equipped_weapon == "spear":
		col = Color(0.75, 0.38, 1.0, 0.8)
	elif GameState.equipped_weapon == "sword":
		col = Color(1.0, 0.88, 0.40, 0.8)
	mat.albedo_color = col
	mat.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	mat.emission_enabled = true
	mat.emission = col
	mat.emission_energy_multiplier = 3.8
	arc.material_override = mat
	get_parent().add_child(arc)
	arc.global_position = pos
	var look_t: Vector3 = pos + fwd
	if (look_t - pos).length_squared() > 0.001:
		arc.look_at(look_t, Vector3.UP)
	var tw := arc.create_tween()
	tw.tween_property(arc, "scale", Vector3(1.35, 1.35, 1.35), 0.16)
	tw.tween_property(mat, "albedo_color:a", 0.0, 0.12)
	tw.tween_callback(arc.queue_free)
