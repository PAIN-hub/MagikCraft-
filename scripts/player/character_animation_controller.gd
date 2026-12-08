class_name CharacterAnimationController
extends Node3D

# Phase 3: Drives real Skeleton3D + AnimationPlayer clips baked into mage_character.glb
# Uses BoneAttachment3D on Hand.R for weapon mounting and smooth cross-fade blending.

var _anim_player: AnimationPlayer
var _skeleton: Skeleton3D
var _weapon_attach: Node3D
var _weapon_instance: Node3D

var _current_clip: String = ""
var _one_shot_timer: float = 0.0
var _is_hand_signing: bool = false


func bind_model(model_root: Node3D) -> void:
	_anim_player = _find_node_by_type(model_root, "AnimationPlayer") as AnimationPlayer
	_skeleton = _find_node_by_type(model_root, "Skeleton3D") as Skeleton3D

	# Mount weapon to Hand.R bone via BoneAttachment3D if rigged, else fallback to WeaponSocket empty
	if _skeleton and _skeleton.find_bone("Hand.R") != -1:
		var ba := BoneAttachment3D.new()
		ba.name = "HandR_WeaponAttachment"
		ba.bone_name = "Hand.R"
		_skeleton.add_child(ba)
		_weapon_attach = ba
	else:
		_weapon_attach = model_root.find_child("WeaponSocket", true, false) as Node3D

	if _anim_player:
		# Configure looping clips
		for loop_name in ["Idle", "Walk", "Run"]:
			var clip_key: String = _resolve_clip(loop_name)
			if clip_key != "":
				var anim := _anim_player.get_animation(clip_key)
				if anim:
					anim.loop_mode = Animation.LOOP_LINEAR
		play_state("Idle", 0.0)


func equip_weapon_scene(weapon_path: String) -> void:
	if _weapon_attach == null:
		return
	if is_instance_valid(_weapon_instance):
		_weapon_instance.queue_free()
		_weapon_instance = null
	var packed := load(weapon_path) as PackedScene
	if packed:
		_weapon_instance = packed.instantiate() as Node3D
		if _weapon_instance:
			_weapon_attach.add_child(_weapon_instance)
			_weapon_instance.rotation_degrees = Vector3(72.0, 0.0, 0.0)


func trigger_melee_swing(_combo_step: int) -> void:
	_play_one_shot("Attack_Melee", 0.36, 0.08)


func trigger_dodge() -> void:
	_play_one_shot("Dodge", 0.34, 0.06)


func trigger_cast_quick() -> void:
	_play_one_shot("Cast_Spell", 0.38, 0.08)


func trigger_hit_react() -> void:
	_play_one_shot("Hit_React", 0.30, 0.06)


func trigger_victory() -> void:
	_play_one_shot("Victory", 1.10, 0.14)


func set_hand_sign_active(active: bool) -> void:
	_is_hand_signing = active
	if active:
		_one_shot_timer = 0.0
		play_state("Cast_Charged", 0.12)
	else:
		play_state("Idle", 0.16)


func update_pose(delta: float, move_speed: float, on_floor: bool, _weapon_id: String) -> void:
	if _anim_player == null:
		return
	if _is_hand_signing:
		return
	if _one_shot_timer > 0.0:
		_one_shot_timer = maxf(0.0, _one_shot_timer - delta)
		return

	if not on_floor:
		play_state("Jump", 0.12)
	elif move_speed > 5.2:
		play_state("Run", 0.14)
	elif move_speed > 0.35:
		play_state("Walk", 0.14)
	else:
		play_state("Idle", 0.18)


func play_state(clip_name: String, blend: float = 0.14) -> void:
	if _anim_player == null:
		return
	var resolved: String = _resolve_clip(clip_name)
	if resolved == "" or resolved == _current_clip:
		return
	_current_clip = resolved
	_anim_player.play(resolved, blend)


func _play_one_shot(clip_name: String, duration: float, blend: float) -> void:
	if _anim_player == null:
		return
	var resolved: String = _resolve_clip(clip_name)
	if resolved == "":
		return
	_one_shot_timer = duration
	_current_clip = resolved
	_anim_player.play(resolved, blend)


func _resolve_clip(base_name: String) -> String:
	if _anim_player == null:
		return ""
	if _anim_player.has_animation(base_name):
		return base_name
	for anim_name in _anim_player.get_animation_list():
		if String(anim_name).to_lower().ends_with(base_name.to_lower()):
			return String(anim_name)
	return ""


func _find_node_by_type(node: Node, type_name: String) -> Node:
	if node.get_class() == type_name:
		return node
	for child in node.get_children():
		var found := _find_node_by_type(child, type_name)
		if found:
			return found
	return null
