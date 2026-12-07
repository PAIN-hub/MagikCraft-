class_name MageAnimator
extends Node3D

# Procedural stylized anime animator driving Blender mage_character.glb parts
var _left_leg: Node3D
var _right_leg: Node3D
var _torso: Node3D
var _cloak: Node3D
var _head: Node3D
var _left_arm: Node3D
var _right_arm: Node3D
var _weapon_socket: Node3D
var _weapon_instance: Node3D

var _run_phase: float = 0.0
var _hand_sign_time: float = 0.0
var _is_hand_signing: bool = false
var _melee_timer: float = 0.0
var _melee_combo_index: int = 0


func bind_model(model_root: Node3D) -> void:
	_left_leg = model_root.find_child("LeftLeg", true, false) as Node3D
	_right_leg = model_root.find_child("RightLeg", true, false) as Node3D
	_torso = model_root.find_child("Torso", true, false) as Node3D
	_cloak = model_root.find_child("Cloak", true, false) as Node3D
	_head = model_root.find_child("Head", true, false) as Node3D
	_left_arm = model_root.find_child("LeftArm", true, false) as Node3D
	_right_arm = model_root.find_child("RightArm", true, false) as Node3D
	_weapon_socket = model_root.find_child("WeaponSocket", true, false) as Node3D


func equip_weapon_scene(weapon_path: String) -> void:
	if _weapon_socket == null:
		return
	if is_instance_valid(_weapon_instance):
		_weapon_instance.queue_free()
		_weapon_instance = null
	var packed := load(weapon_path) as PackedScene
	if packed:
		_weapon_instance = packed.instantiate() as Node3D
		if _weapon_instance:
			_weapon_socket.add_child(_weapon_instance)
			_weapon_instance.rotation_degrees = Vector3(72.0, 0.0, 0.0)


func trigger_melee_swing(combo_step: int) -> void:
	_melee_combo_index = combo_step
	_melee_timer = 0.34


func set_hand_sign_active(active: bool) -> void:
	_is_hand_signing = active
	if active:
		_hand_sign_time = 0.0


func update_pose(delta: float, move_speed: float, on_floor: bool, weapon_id: String) -> void:
	if _torso == null:
		return
	var blend: float = 1.0 - exp(-14.0 * delta)

	# Legs & cloak locomotion
	if move_speed > 0.35 and on_floor and not _is_hand_signing:
		_run_phase += delta * clampf(move_speed * 1.45, 5.0, 13.0)
		var swing: float = sin(_run_phase) * 0.62
		if _left_leg:
			_left_leg.rotation.x = lerpf(_left_leg.rotation.x, swing, blend)
		if _right_leg:
			_right_leg.rotation.x = lerpf(_right_leg.rotation.x, -swing, blend)
		_torso.rotation.x = lerpf(_torso.rotation.x, 0.14, blend)
		if _cloak:
			_cloak.rotation.x = lerpf(_cloak.rotation.x, 0.38 + absf(sin(_run_phase)) * 0.22, blend)
	else:
		_run_phase += delta * 2.4
		if _left_leg:
			_left_leg.rotation.x = lerpf(_left_leg.rotation.x, 0.0 if on_floor else -0.35, blend)
		if _right_leg:
			_right_leg.rotation.x = lerpf(_right_leg.rotation.x, 0.0 if on_floor else 0.30, blend)
		_torso.rotation.x = lerpf(_torso.rotation.x, 0.03 * sin(_run_phase), blend)
		if _cloak:
			_cloak.rotation.x = lerpf(_cloak.rotation.x, 0.16 + 0.05 * sin(_run_phase), blend)

	# Priority 1: Cinematic Hand-Sign Seal Weaving
	if _is_hand_signing:
		_hand_sign_time += delta
		var stage: int = int(floor(_hand_sign_time * 3.2)) % 3
		if _left_arm and _right_arm:
			match stage:
				0:
					# Seal 1: Hands clasped in front of chest
					_left_arm.rotation = _left_arm.rotation.lerp(Vector3(-1.35, 0.0, 0.55), blend)
					_right_arm.rotation = _right_arm.rotation.lerp(Vector3(-1.35, 0.0, -0.55), blend)
				1:
					# Seal 2: Crossed vertical arcane sign
					_left_arm.rotation = _left_arm.rotation.lerp(Vector3(-1.65, 0.25, 0.25), blend)
					_right_arm.rotation = _right_arm.rotation.lerp(Vector3(-1.15, -0.25, -0.45), blend)
				_:
					# Seal 3: Channeling power skyward with staff/artifact
					_left_arm.rotation = _left_arm.rotation.lerp(Vector3(-1.95, 0.1, 0.35), blend)
					_right_arm.rotation = _right_arm.rotation.lerp(Vector3(-2.35, -0.1, -0.20), blend)
		if _head:
			_head.rotation.x = lerpf(_head.rotation.x, -0.12, blend)
		return

	# Priority 2: 3-Hit Normal Melee Weapon Combos (distinct arcs per artifact!)
	if _melee_timer > 0.0:
		_melee_timer = maxf(0.0, _melee_timer - delta)
		var progress: float = 1.0 - (_melee_timer / 0.34)
		var swing_arc: float = sin(progress * PI)
		if _right_arm and _left_arm:
			if weapon_id == "sword":
				# Wide horizontal anime slash
				var dir_sign: float = 1.0 if (_melee_combo_index % 2 == 0) else -1.0
				_right_arm.rotation = Vector3(-1.35, dir_sign * (-1.1 + progress * 2.2), -0.4 * dir_sign)
				_torso.rotation.y = dir_sign * swing_arc * 0.42
			elif weapon_id == "spear":
				# Rapid piercing forward thrust
				_right_arm.rotation = Vector3(-1.55 - swing_arc * 0.45, 0.0, -0.15)
				_left_arm.rotation = Vector3(-1.15, 0.0, 0.35)
				_torso.rotation.y = -swing_arc * 0.28
			else:
				# Arcane Staff overhead/diagonal bash + spin
				_right_arm.rotation = Vector3(-0.6 - swing_arc * 1.9, 0.35 * sin(progress * TAU), -0.25)
				_torso.rotation.y = swing_arc * 0.32
		return

	# Default idle / run arm pose
	_torso.rotation.y = lerpf(_torso.rotation.y, 0.0, blend)
	if _head:
		_head.rotation.x = lerpf(_head.rotation.x, 0.0, blend)
	if _left_arm:
		var l_swing: float = -sin(_run_phase) * 0.45 if move_speed > 0.35 else 0.06 * sin(_run_phase)
		_left_arm.rotation = _left_arm.rotation.lerp(Vector3(l_swing, 0.0, 0.12), blend)
	if _right_arm:
		var r_pose := Vector3(-0.55, 0.0, -0.15)
		if move_speed > 0.35:
			r_pose.x += sin(_run_phase) * 0.22
		_right_arm.rotation = _right_arm.rotation.lerp(r_pose, blend)
