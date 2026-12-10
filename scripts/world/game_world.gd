extends Node3D

var map_builder: MapBuilder
var spell_executor: SpellExecutor
var camera_rig: CameraRig
var player: PlayerController
var challenge_manager: ChallengeManager
var hud: HudController


func _ready() -> void:
	map_builder = MapBuilder.new()
	map_builder.name = "MapBuilder"
	add_child(map_builder)

	spell_executor = SpellExecutor.new()
	spell_executor.name = "SpellExecutor"
	spell_executor.map_builder = map_builder
	add_child(spell_executor)

	camera_rig = CameraRig.new()
	camera_rig.name = "CameraRig"
	add_child(camera_rig)
	spell_executor.camera_rig = camera_rig

	player = PlayerController.new()
	player.name = "Player"
	player.camera_rig = camera_rig
	player.spell_executor = spell_executor
	add_child(player)
	player.global_position = Vector3(0.0, 0.5, 10.0)
	camera_rig.target = player

	challenge_manager = ChallengeManager.new()
	challenge_manager.name = "ChallengeManager"
	challenge_manager.camera_rig = camera_rig
	challenge_manager.spell_executor = spell_executor
	challenge_manager.map_builder = map_builder
	add_child(challenge_manager)

	hud = HudController.new()
	hud.name = "HudController"
	hud.player = player
	hud.camera_rig = camera_rig
	add_child(hud)
	hud.map_change_requested.connect(_on_change_map)
	hud.challenge_change_requested.connect(_on_change_challenge)

	# Build map and spawn enemies after 1 frame so Camera3D and HUD render immediately on mobile
	call_deferred("_initialize_realm")


func _initialize_realm() -> void:
	map_builder.build_map(GameState.current_map_id)
	await get_tree().process_frame
	if is_inside_tree():
		challenge_manager.start_challenge(GameState.current_challenge_id)


func _on_change_map(map_id: String) -> void:
	GameState.current_map_id = map_id
	camera_rig.clear_target_lock()
	map_builder.build_map(map_id)
	player.global_position = Vector3(0.0, 0.5, 10.0)
	challenge_manager.start_challenge(GameState.current_challenge_id)


func _on_change_challenge(challenge_id: String) -> void:
	GameState.current_challenge_id = challenge_id
	camera_rig.clear_target_lock()
	if challenge_id == "boss_rush" and GameState.current_map_id != "void_dimension":
		GameState.current_map_id = "void_dimension"
		map_builder.build_map("void_dimension")
	player.global_position = Vector3(0.0, 0.5, 10.0)
	challenge_manager.start_challenge(challenge_id)
