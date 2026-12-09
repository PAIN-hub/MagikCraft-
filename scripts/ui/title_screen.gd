extends Node3D

const MAGE_MODEL := preload("res://assets/models/mage_character.glb")
const STAFF_MODEL := preload("res://assets/models/staff_gilded.glb")

var _showcase_pivot: Node3D
var _quality_btn: Button


func _ready() -> void:
	var sun := DirectionalLight3D.new()
	sun.rotation_degrees = Vector3(-34.0, -28.0, 0.0)
	sun.light_color = Color(1.0, 0.88, 0.72)
	sun.light_energy = 1.6
	add_child(sun)

	var env := Environment.new()
	env.background_mode = Environment.BG_SKY
	env.sky = Sky.new()
	var sky_mat := ProceduralSkyMaterial.new()
	sky_mat.sky_top_color = Color(0.08, 0.12, 0.34)
	sky_mat.sky_horizon_color = Color(0.45, 0.24, 0.58)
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


func _make_btn(text: String, min_size: Vector2, bg_col: Color, border_col: Color) -> Button:
	var b := Button.new()
	b.text = text
	b.custom_minimum_size = min_size
	var sb := StyleBoxFlat.new()
	sb.bg_color = bg_col
	sb.border_color = border_col
	sb.set_border_width_all(2)
	sb.set_corner_radius_all(10)
	b.add_theme_stylebox_override("normal", sb)
	var hb := sb.duplicate() as StyleBoxFlat
	hb.bg_color = bg_col.lightened(0.14)
	b.add_theme_stylebox_override("hover", hb)
	b.add_theme_color_override("font_color", Color(0.98, 0.96, 0.90))
	return b


func _build_title_ui() -> void:
	var layer := CanvasLayer.new()
	add_child(layer)

	var panel := PanelContainer.new()
	panel.set_anchors_preset(Control.PRESET_CENTER_LEFT)
	panel.offset_left = 40
	panel.offset_top = -185
	panel.offset_right = 475
	panel.offset_bottom = 195
	var psb := StyleBoxFlat.new()
	psb.bg_color = Color(0.05, 0.06, 0.13, 0.84)
	psb.border_color = Color(0.88, 0.74, 0.34, 0.85)
	psb.set_border_width_all(2)
	psb.set_corner_radius_all(14)
	psb.content_margin_left = 22
	psb.content_margin_right = 22
	psb.content_margin_top = 18
	psb.content_margin_bottom = 18
	panel.add_theme_stylebox_override("panel", psb)
	layer.add_child(panel)

	var box := VBoxContainer.new()
	box.add_theme_constant_override("separation", 12)
	panel.add_child(box)

	var title := Label.new()
	title.text = "MAGIKCRAFT 3D"
	title.add_theme_font_size_override("font_size", 42)
	title.add_theme_color_override("font_color", Color(1.0, 0.88, 0.42))
	box.add_child(title)

	var sub := Label.new()
	sub.text = "6 Fantasy Realms • Hand-Sign Cinematics • 3-Phase Boss"
	sub.add_theme_font_size_override("font_size", 14)
	sub.add_theme_color_override("font_color", Color(0.68, 0.90, 1.0))
	box.add_child(sub)

	var stats := Label.new()
	var unlocked_cnt: int = 0
	for sid in GameState.SPELL_ORDER:
		if GameState.is_spell_unlocked(sid):
			unlocked_cnt += 1
	stats.text = "Mage Rank %d  |  %d Essence  |  %d / 9 Spells" % [GameState.mage_rank, GameState.essence, unlocked_cnt]
	stats.add_theme_font_size_override("font_size", 14)
	stats.add_theme_color_override("font_color", Color(0.95, 0.92, 0.80))
	box.add_child(stats)

	var play_btn := _make_btn("ENTER REALM (RANK %d)" % GameState.mage_rank, Vector2(360, 52), Color(0.14, 0.28, 0.48, 0.95), Color(0.45, 0.92, 1.0))
	play_btn.pressed.connect(func() -> void:
		get_tree().change_scene_to_file("res://scenes/game_world.tscn")
	)
	box.add_child(play_btn)

	var boss_btn := _make_btn("CHALLENGE BOSS: MALAKOR", Vector2(360, 46), Color(0.36, 0.10, 0.22, 0.95), Color(1.0, 0.38, 0.54))
	boss_btn.pressed.connect(func() -> void:
		GameState.current_map_id = "void_dimension"
		GameState.current_challenge_id = "boss_rush"
		get_tree().change_scene_to_file("res://scenes/game_world.tscn")
	)
	box.add_child(boss_btn)

	_quality_btn = _make_btn("Graphics: " + String(PerformanceManager.get_profile()["label"]), Vector2(360, 40), Color(0.10, 0.12, 0.22, 0.90), Color(0.86, 0.72, 0.34))
	_quality_btn.pressed.connect(func() -> void:
		PerformanceManager.cycle_preset()
		_quality_btn.text = "Graphics: " + String(PerformanceManager.get_profile()["label"])
	)
	box.add_child(_quality_btn)


func _process(delta: float) -> void:
	if _showcase_pivot:
		_showcase_pivot.rotation.y += delta * 0.45
