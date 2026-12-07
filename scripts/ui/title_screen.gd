extends Node3D

const MAGE_MODEL := preload("res://assets/models/mage_character.glb")
const STAFF_MODEL := preload("res://assets/models/staff_gilded.glb")

var _showcase_pivot: Node3D


func _ready() -> void:
	# Stylized anime 3D live title showcase background
	var sun := DirectionalLight3D.new()
	sun.rotation_degrees = Vector3(-34.0, -28.0, 0.0)
	sun.light_color = Color(1.0, 0.88, 0.72)
	sun.light_energy = 1.6
	add_child(sun)

	var env := Environment.new()
	env.background_mode = Environment.BG_SKY
	env.sky = Sky.new()
	var sky_mat := ProceduralSkyMaterial.new()
	sky_mat.sky_top_color = Color(0.09, 0.14, 0.36)
	sky_mat.sky_horizon_color = Color(0.45, 0.28, 0.62)
	env.sky.sky_material = sky_mat
	env.ambient_light_source = Environment.AMBIENT_SOURCE_SKY
	env.tonemap_mode = Environment.TONE_MAPPER_AGX
	env.glow_enabled = true
	env.glow_intensity = 0.75
	var we := WorldEnvironment.new()
	we.environment = env
	add_child(we)

	var cam := Camera3D.new()
	cam.position = Vector3(0.0, 1.55, 3.8)
	cam.current = true
	add_child(cam)
	cam.look_at(Vector3(0.0, 1.15, 0.0), Vector3.UP)

	_showcase_pivot = Node3D.new()
	add_child(_showcase_pivot)
	var mage := MAGE_MODEL.instantiate() as Node3D
	if mage:
		_showcase_pivot.add_child(mage)
		var sock := mage.find_child("WeaponSocket", true, false) as Node3D
		if sock:
			var staff := STAFF_MODEL.instantiate() as Node3D
			if staff:
				sock.add_child(staff)
				staff.rotation_degrees = Vector3(72.0, 0.0, 0.0)

	_build_title_ui()


func _build_title_ui() -> void:
	var layer := CanvasLayer.new()
	add_child(layer)

	var box := VBoxContainer.new()
	box.set_anchors_preset(Control.PRESET_CENTER_LEFT)
	box.offset_left = 48
	box.offset_top = -150
	box.offset_right = 460
	box.offset_bottom = 170
	box.add_theme_constant_override("separation", 14)
	layer.add_child(box)

	var title := Label.new()
	title.text = "MAGIKCRAFT 3D"
	title.add_theme_font_size_override("font_size", 46)
	title.add_theme_color_override("font_color", Color(1.0, 0.88, 0.42))
	box.add_child(title)

	var sub := Label.new()
	sub.text = "Stylized Arcane Action RPG • Hand-Sign Cinematics • Destructible Magic"
	sub.add_theme_font_size_override("font_size", 16)
	sub.add_theme_color_override("font_color", Color(0.68, 0.90, 1.0))
	box.add_child(sub)

	var play_btn := Button.new()
	play_btn.text = "ENTER REALM (RANK %d)" % GameState.mage_rank
	play_btn.custom_minimum_size = Vector2(280, 56)
	play_btn.pressed.connect(func() -> void:
		get_tree().change_scene_to_file("res://scenes/game_world.tscn")
	)
	box.add_child(play_btn)

	var boss_btn := Button.new()
	boss_btn.text = "CHALLENGE BOSS: MALAKOR"
	boss_btn.custom_minimum_size = Vector2(280, 48)
	boss_btn.pressed.connect(func() -> void:
		GameState.current_map_id = "obsidian_citadel"
		GameState.current_challenge_id = "boss_rush"
		get_tree().change_scene_to_file("res://scenes/game_world.tscn")
	)
	box.add_child(boss_btn)


func _process(delta: float) -> void:
	if _showcase_pivot:
		_showcase_pivot.rotation.y += delta * 0.45
