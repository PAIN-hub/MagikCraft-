class_name CameraRig
extends Node3D

# CODM BR-style 3rd-person orbit camera + FPP toggle + Cinematic Hold-Cast & Boss Intro cameras
@export var follow_rate: float = 14.0
@export var tpp_arm_length: float = 4.6
@export var tpp_shoulder_offset: Vector3 = Vector3(0.68, 1.72, 0.0)
@export var fpp_eye_offset: Vector3 = Vector3(0.0, 1.62, -0.18)

var target: Node3D
var yaw: float = 0.0
var pitch: float = -0.22
var is_first_person: bool = false
var _trauma: float = 0.0
var _fov_target: float = 72.0

var _cinematic_mode: String = "none" # "none", "hand_sign", "boss_intro"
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
	_camera.far = 260.0
	_camera.current = true
	_spring_arm.add_child(_camera)


func get_camera() -> Camera3D:
	return _camera


func get_aim_direction() -> Vector3:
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


func start_hand_sign_cinematic(seal_banner: String) -> void:
	_cinematic_mode = "hand_sign"
	_cinematic_timer = 0.0
	_fov_target = 54.0
	GameState.cinematic_mode_changed.emit(true, seal_banner)


func end_hand_sign_cinematic() -> void:
	if _cinematic_mode == "hand_sign":
		_cinematic_mode = "none"
		_fov_target = 72.0
		_camera.rotation.z = 0.0
		GameState.cinematic_mode_changed.emit(false, "")


func play_boss_intro_cinematic(boss_pos: Vector3, banner_text: String, duration: float = 2.6) -> void:
	_cinematic_mode = "boss_intro"
	_cinematic_focus = boss_pos
	_cinematic_timer = 0.0
	_fov_target = 56.0
	GameState.cinematic_mode_changed.emit(true, banner_text)
	await get_tree().create_timer(duration).timeout
	if not is_inside_tree():
		return
	_cinematic_mode = "none"
	_fov_target = 72.0
	_camera.rotation.z = 0.0
	GameState.cinematic_mode_changed.emit(false, "")


func _process(delta: float) -> void:
	if not is_instance_valid(target):
		return

	_camera.fov = lerpf(_camera.fov, _fov_target, 1.0 - exp(-10.0 * delta))

	if _cinematic_mode == "hand_sign":
		_cinematic_timer += delta
		var p_pos: Vector3 = target.global_position
		var p_fwd: Vector3 = -target.global_transform.basis.z.normalized()
		var p_right: Vector3 = target.global_transform.basis.x.normalized()
		# Dramatic anime front-3/4 close-up orbit around mage weaving hand signs
		var orbit: float = sin(_cinematic_timer * 2.2) * 0.45
		var cam_goal: Vector3 = p_pos + p_fwd * 2.15 + p_right * (0.95 + orbit) + Vector3(0.0, 1.48, 0.0)
		var look_goal: Vector3 = p_pos + Vector3(0.0, 1.38, 0.0)
		_camera.global_position = _camera.global_position.lerp(cam_goal, 1.0 - exp(-9.0 * delta))
		if (_camera.global_position - look_goal).length_squared() > 0.01:
			_camera.look_at(look_goal, Vector3.UP)
			_camera.rotation.z = deg_to_rad(-6.5)
		return

	if _cinematic_mode == "boss_intro":
		_cinematic_timer += delta
		var angle: float = _cinematic_timer * 0.65
		var cam_goal: Vector3 = _cinematic_focus + Vector3(sin(angle) * 7.5, 3.2, cos(angle) * 7.5)
		var look_goal: Vector3 = _cinematic_focus + Vector3(0.0, 2.2, 0.0)
		_camera.global_position = _camera.global_position.lerp(cam_goal, 1.0 - exp(-6.0 * delta))
		if (_camera.global_position - look_goal).length_squared() > 0.01:
			_camera.look_at(look_goal, Vector3.UP)
		return

	# Standard CODM BR TPP / FPP follow
	var desired_pivot: Vector3 = target.global_position
	var t: float = 1.0 - exp(-follow_rate * delta)
	global_position = global_position.lerp(desired_pivot, t)

	var basis_yaw := Basis(Vector3.UP, yaw)
	var offset: Vector3 = fpp_eye_offset if is_first_person else tpp_shoulder_offset
	_pivot.position = _pivot.position.lerp(basis_yaw * offset, t)
	_pivot.rotation = Vector3(pitch, yaw, 0.0)
	_spring_arm.spring_length = 0.0 if is_first_person else tpp_arm_length

	# Additive trauma screen shake
	if _trauma > 0.001:
		var shake: float = _trauma * _trauma * 0.28
		_camera.h_offset = randf_range(-shake, shake)
		_camera.v_offset = randf_range(-shake, shake)
		_trauma = maxf(0.0, _trauma - delta * 1.9)
	else:
		_camera.h_offset = 0.0
		_camera.v_offset = 0.0
