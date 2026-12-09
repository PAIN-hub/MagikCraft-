class_name CameraRig
extends Node3D

@export var follow_rate: float = 14.0
@export var tpp_arm_length: float = 4.6
@export var tpp_shoulder_offset: Vector3 = Vector3(0.68, 1.72, 0.0)
@export var fpp_eye_offset: Vector3 = Vector3(0.0, 1.62, -0.18)

var target: Node3D
var locked_target: Node3D
var yaw: float = 0.0
var pitch: float = -0.22
var is_first_person: bool = false
var _trauma: float = 0.0
var _fov_target: float = 72.0

var _cinematic_mode: String = "none"
var _cinematic_focus: Vector3 = Vector3.ZERO
var _cinematic_timer: float = 0.0

var _pivot: Node3D
var _spring_arm: SpringArm3D
var _camera: Camera3D


func _ready() -> void:
	top_level = true
	_pivot = Node3D.new()
	_pivot.name = "CameraPivot"
	add_child(_pivot)

	_spring_arm = SpringArm3D.new()
	_spring_arm.name = "SpringArm"
	_spring_arm.spring_length = tpp_arm_length
	_spring_arm.collision_mask = 1
	_spring_arm.margin = 0.25
	_pivot.add_child(_spring_arm)

	_camera = Camera3D.new()
	_camera.name = "MainCamera"
	_camera.fov = 72.0
	_camera.near = 0.1
	_camera.far = 220.0
	_camera.current = true
	_spring_arm.add_child(_camera)

	PerformanceManager.quality_changed.connect(_apply_quality_far_plane)
	_apply_quality_far_plane(PerformanceManager.current_preset)


func _apply_quality_far_plane(preset: String) -> void:
	if _camera == null:
		return
	match preset:
		"low":
			_camera.far = 140.0
		"high":
			_camera.far = 300.0
		_:
			_camera.far = 220.0


func get_camera() -> Camera3D:
	return _camera


func set_arm_length(dist: float) -> void:
	tpp_arm_length = clampf(dist, 3.4, 6.8)
	if not is_first_person and _spring_arm:
		_spring_arm.spring_length = tpp_arm_length


func get_locked_target() -> Node3D:
	if is_instance_valid(locked_target) and locked_target.is_inside_tree():
		return locked_target
	locked_target = null
	return null


func clear_target_lock() -> void:
	locked_target = null


func toggle_target_lock() -> Node3D:
	if get_locked_target() != null:
		locked_target = null
		return null
	if not is_instance_valid(target):
		return null
	var best: Node3D = null
	var best_dist: float = 28.0
	for enemy in get_tree().get_nodes_in_group("enemies"):
		if enemy is Node3D and is_instance_valid(enemy):
			var d: float = target.global_position.distance_to(enemy.global_position)
			if d < best_dist:
				best_dist = d
				best = enemy as Node3D
	locked_target = best
	if locked_target != null:
		SfxManager.play_lock_on()
	return locked_target


func get_aim_direction() -> Vector3:
	var lt: Node3D = get_locked_target()
	if lt != null and is_instance_valid(target):
		var origin: Vector3 = target.global_position + Vector3(0.0, 1.4, 0.0)
		var aim_pt: Vector3 = lt.global_position + Vector3(0.0, 1.25, 0.0)
		return (aim_pt - origin).normalized()
	if _camera:
		return -_camera.global_transform.basis.z.normalized()
	return Vector3.FORWARD


func get_flat_forward() -> Vector3:
	var fwd := Vector3(-sin(yaw), 0.0, -cos(yaw))
	return fwd.normalized()


func get_flat_right() -> Vector3:
	var r := Vector3(cos(yaw), 0.0, -sin(yaw))
	return r.normalized()


func apply_look_delta(dx: float, dy: float, sensitivity: float = 0.0055) -> void:
	if _cinematic_mode != "none":
		return
	if get_locked_target() != null and absf(dx) > 18.0:
		locked_target = null
	yaw -= dx * sensitivity
	var min_p: float = deg_to_rad(-72.0) if is_first_person else deg_to_rad(-55.0)
	var max_p: float = deg_to_rad(72.0) if is_first_person else deg_to_rad(38.0)
	pitch = clampf(pitch - dy * sensitivity, min_p, max_p)


func toggle_perspective() -> bool:
	is_first_person = not is_first_person
	GameState.is_first_person = is_first_person
	_spring_arm.spring_length = 0.0 if is_first_person else tpp_arm_length
	return is_first_person


func add_trauma(amount: float) -> void:
	_trauma = clampf(_trauma + amount, 0.0, 1.0)


func trigger_dash_fov() -> void:
	_fov_target = 86.0
	await get_tree().create_timer(0.18).timeout
	if is_inside_tree():
		_fov_target = 72.0


func _exit_tree() -> void:
	Engine.time_scale = 1.0


func start_hand_sign_cinematic(seal_banner: String) -> void:
	_cinematic_mode = "hand_sign"
	_cinematic_timer = 0.0
	_fov_target = 44.0
	Engine.time_scale = 0.55
	GameState.cinematic_mode_changed.emit(true, seal_banner)


func end_hand_sign_cinematic(did_release: bool = false) -> void:
	if _cinematic_mode == "hand_sign":
		_cinematic_mode = "none"
		Engine.time_scale = 1.0
		_camera.rotation.z = 0.0
		GameState.cinematic_mode_changed.emit(false, "")
		if did_release:
			_fov_target = 82.0
			add_trauma(0.36)
			await get_tree().create_timer(0.16, true, false, true).timeout
			if is_inside_tree() and _cinematic_mode == "none":
				_fov_target = 72.0
		else:
			_fov_target = 72.0


func play_boss_intro_cinematic(boss_pos: Vector3, banner_text: String, duration: float = 2.6) -> void:
	_cinematic_mode = "boss_intro"
	_cinematic_focus = boss_pos
	_cinematic_timer = 0.0
	_fov_target = 50.0
	GameState.cinematic_mode_changed.emit(true, banner_text)
	await get_tree().create_timer(duration, true, false, true).timeout
	if not is_inside_tree():
		return
	_cinematic_mode = "none"
	_fov_target = 72.0
	_camera.rotation.z = 0.0
	GameState.cinematic_mode_changed.emit(false, "")


func _process(delta: float) -> void:
	if not is_instance_valid(target):
		return

	var rt_delta: float = delta / maxf(Engine.time_scale, 0.05)
	_camera.fov = lerpf(_camera.fov, _fov_target, 1.0 - exp(-10.0 * rt_delta))

	if _cinematic_mode == "hand_sign":
		_cinematic_timer += rt_delta
		var p_pos: Vector3 = target.global_position
		var p_fwd: Vector3 = target.call("get_facing_forward") if target.has_method("get_facing_forward") else -target.global_transform.basis.z.normalized()
		var p_right: Vector3 = target.call("get_facing_right") if target.has_method("get_facing_right") else target.global_transform.basis.x.normalized()
		var beat: float = clampf(_cinematic_timer / 1.35, 0.0, 1.0)
		var push_dist: float = lerpf(2.55, 1.72, beat)
		var side_arc: float = lerpf(1.25, -0.58, beat) + sin(_cinematic_timer * 2.6) * 0.14
		var sway_y: float = sin(_cinematic_timer * 3.1) * 0.045
		var cam_goal: Vector3 = p_pos + p_fwd * push_dist + p_right * side_arc + Vector3(0.0, lerpf(1.24, 1.44, beat) + sway_y, 0.0)
		var look_goal: Vector3 = p_pos + p_fwd * 0.18 + Vector3(0.0, 1.42, 0.0)
		_camera.global_position = _camera.global_position.lerp(cam_goal, 1.0 - exp(-8.5 * rt_delta))
		if (_camera.global_position - look_goal).length_squared() > 0.01:
			_camera.look_at(look_goal, Vector3.UP)
			_camera.rotation.z = deg_to_rad(lerpf(-5.5, 3.2, beat))
		return

	if _cinematic_mode == "boss_intro":
		_cinematic_timer += rt_delta
		var crane: float = clampf(_cinematic_timer / 2.4, 0.0, 1.0)
		var angle: float = -0.55 + crane * 1.45
		var radius: float = lerpf(8.2, 6.4, crane)
		var height: float = lerpf(1.85, 4.15, crane)
		var cam_goal: Vector3 = _cinematic_focus + Vector3(sin(angle) * radius, height, cos(angle) * radius)
		var look_goal: Vector3 = _cinematic_focus + Vector3(0.0, lerpf(1.8, 2.55, crane), 0.0)
		_camera.global_position = _camera.global_position.lerp(cam_goal, 1.0 - exp(-6.5 * rt_delta))
		if (_camera.global_position - look_goal).length_squared() > 0.01:
			_camera.look_at(look_goal, Vector3.UP)
			_camera.rotation.z = deg_to_rad(lerpf(-3.0, 1.5, crane))
		return

	var lt: Node3D = get_locked_target()
	if lt != null:
		var to_t: Vector3 = lt.global_position - target.global_position
		if to_t.length() > 34.0:
			locked_target = null
		else:
			var desired_yaw: float = atan2(-to_t.x, -to_t.z)
			yaw = lerp_angle(yaw, desired_yaw, 1.0 - exp(-9.0 * delta))
			pitch = lerpf(pitch, -0.20, 1.0 - exp(-6.0 * delta))

	var desired_pivot: Vector3 = target.global_position
	var t: float = 1.0 - exp(-follow_rate * delta)
	global_position = global_position.lerp(desired_pivot, t)

	var basis_yaw := Basis(Vector3.UP, yaw)
	var offset: Vector3 = fpp_eye_offset if is_first_person else tpp_shoulder_offset
	_pivot.position = _pivot.position.lerp(basis_yaw * offset, t)
	_pivot.rotation = Vector3(pitch, yaw, 0.0)
	_spring_arm.spring_length = 0.0 if is_first_person else tpp_arm_length

	if _trauma > 0.001:
		var shake: float = _trauma * _trauma * 0.28
		_camera.h_offset = randf_range(-shake, shake)
		_camera.v_offset = randf_range(-shake, shake)
		_trauma = maxf(0.0, _trauma - delta * 1.9)
	else:
		_camera.h_offset = 0.0
		_camera.v_offset = 0.0
