class_name HudController
extends CanvasLayer

signal map_change_requested(map_id: String)
signal challenge_change_requested(challenge_id: String)

var player: PlayerController
var camera_rig: CameraRig

var _hp_bar: ProgressBar
var _mana_bar: ProgressBar
var _xp_bar: ProgressBar
var _rank_label: Label
var _essence_label: Label
var _challenge_title: Label
var _challenge_progress: Label
var _boss_box: VBoxContainer
var _boss_label: Label
var _boss_bar: ProgressBar

var _fpp_btn: Button
var _lock_btn: Button
var _blink_btn: Button
var _lock_reticle: Label
var _spell_bar: HBoxContainer
var _spell_buttons: Dictionary = {}

var _cine_top: ColorRect
var _cine_bottom: ColorRect
var _cine_label: Label
var _cine_tween: Tween
var _toast_label: Label

var _armory_panel: PanelContainer
var _armory_list: VBoxContainer
var _maps_panel: PanelContainer
var _settings_panel: PanelContainer
var _quality_btn: Button
var _mute_btn: Button
var _cam_dist_btn: Button
var _cam_dist_idx: int = 1

var _joy_touch_id: int = -1
var _joy_origin: Vector2 = Vector2.ZERO
var _joy_bg: Panel
var _joy_knob: Panel
var _look_touch_id: int = -1
var _look_last_pos: Vector2 = Vector2.ZERO


func _ready() -> void:
	process_mode = Node.PROCESS_MODE_ALWAYS
	_build_hud()
	GameState.stats_changed.connect(_refresh_stats)
	GameState.spell_selected.connect(func(_s: String) -> void: _refresh_spell_bar())
	GameState.rank_up.connect(_on_rank_up)
	GameState.challenge_status_changed.connect(_on_challenge_status)
	GameState.boss_hud_changed.connect(_on_boss_hud)
	GameState.cinematic_mode_changed.connect(_on_cinematic_mode)
	_refresh_stats()
	_refresh_spell_bar()


func _make_rpg_panel_style(bg_col: Color = Color(0.06, 0.07, 0.14, 0.88), border_col: Color = Color(0.86, 0.72, 0.34, 0.82)) -> StyleBoxFlat:
	var sb := StyleBoxFlat.new()
	sb.bg_color = bg_col
	sb.border_color = border_col
	sb.set_border_width_all(2)
	sb.set_corner_radius_all(10)
	sb.content_margin_left = 12
	sb.content_margin_right = 12
	sb.content_margin_top = 10
	sb.content_margin_bottom = 10
	return sb


func _make_rpg_btn_style(bg_col: Color, border_col: Color) -> StyleBoxFlat:
	var sb := StyleBoxFlat.new()
	sb.bg_color = bg_col
	sb.border_color = border_col
	sb.set_border_width_all(2)
	sb.set_corner_radius_all(8)
	sb.content_margin_left = 8
	sb.content_margin_right = 8
	sb.content_margin_top = 6
	sb.content_margin_bottom = 6
	return sb


func _style_progress_bar(bar: ProgressBar, fill_col: Color, bg_col: Color = Color(0.08, 0.08, 0.14, 0.92)) -> void:
	var bg := StyleBoxFlat.new()
	bg.bg_color = bg_col
	bg.border_color = Color(0.45, 0.42, 0.54, 0.65)
	bg.set_border_width_all(1)
	bg.set_corner_radius_all(6)
	bar.add_theme_stylebox_override("background", bg)

	var fill := StyleBoxFlat.new()
	fill.bg_color = fill_col
	fill.set_corner_radius_all(5)
	bar.add_theme_stylebox_override("fill", fill)


func _build_hud() -> void:
	var root := Control.new()
	root.set_anchors_preset(Control.PRESET_FULL_RECT)
	root.mouse_filter = Control.MOUSE_FILTER_IGNORE
	add_child(root)

	_cine_top = ColorRect.new()
	_cine_top.color = Color(0.01, 0.01, 0.03, 0.96)
	_cine_top.set_anchors_preset(Control.PRESET_TOP_WIDE)
	_cine_top.offset_top = 0
	_cine_top.offset_bottom = 0
	_cine_top.visible = false
	root.add_child(_cine_top)

	_cine_bottom = ColorRect.new()
	_cine_bottom.color = Color(0.01, 0.01, 0.03, 0.96)
	_cine_bottom.set_anchors_preset(Control.PRESET_BOTTOM_WIDE)
	_cine_bottom.offset_top = 0
	_cine_bottom.offset_bottom = 0
	_cine_bottom.visible = false
	root.add_child(_cine_bottom)

	_cine_label = Label.new()
	_cine_label.set_anchors_preset(Control.PRESET_CENTER)
	_cine_label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	_cine_label.add_theme_font_size_override("font_size", 24)
	_cine_label.add_theme_color_override("font_color", Color(1.0, 0.88, 0.42))
	_cine_bottom.add_child(_cine_label)

	var stats_panel := PanelContainer.new()
	stats_panel.position = Vector2(16, 14)
	stats_panel.custom_minimum_size = Vector2(280, 0)
	stats_panel.add_theme_stylebox_override("panel", _make_rpg_panel_style())
	root.add_child(stats_panel)

	var svb := VBoxContainer.new()
	svb.add_theme_constant_override("separation", 5)
	stats_panel.add_child(svb)

	var top_row := HBoxContainer.new()
	svb.add_child(top_row)
	_rank_label = Label.new()
	_rank_label.text = "RANK 1 MAGE"
	_rank_label.add_theme_font_size_override("font_size", 14)
	_rank_label.add_theme_color_override("font_color", Color(1.0, 0.86, 0.36))
	top_row.add_child(_rank_label)

	var spacer := Control.new()
	spacer.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	top_row.add_child(spacer)

	_essence_label = Label.new()
	_essence_label.text = "100 Essence"
	_essence_label.add_theme_font_size_override("font_size", 14)
	_essence_label.add_theme_color_override("font_color", Color(0.45, 0.92, 1.0))
	top_row.add_child(_essence_label)

	_hp_bar = ProgressBar.new()
	_hp_bar.custom_minimum_size = Vector2(252, 15)
	_hp_bar.show_percentage = false
	_style_progress_bar(_hp_bar, Color(0.92, 0.22, 0.30))
	svb.add_child(_hp_bar)

	_mana_bar = ProgressBar.new()
	_mana_bar.custom_minimum_size = Vector2(252, 13)
	_mana_bar.show_percentage = false
	_style_progress_bar(_mana_bar, Color(0.24, 0.72, 1.0))
	svb.add_child(_mana_bar)

	_xp_bar = ProgressBar.new()
	_xp_bar.custom_minimum_size = Vector2(252, 8)
	_xp_bar.show_percentage = false
	_style_progress_bar(_xp_bar, Color(0.96, 0.78, 0.24))
	svb.add_child(_xp_bar)

	var center_box := VBoxContainer.new()
	center_box.set_anchors_preset(Control.PRESET_TOP_WIDE)
	center_box.offset_left = 320
	center_box.offset_right = -360
	center_box.offset_top = 12
	center_box.mouse_filter = Control.MOUSE_FILTER_IGNORE
	root.add_child(center_box)

	_challenge_title = Label.new()
	_challenge_title.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	_challenge_title.add_theme_font_size_override("font_size", 16)
	_challenge_title.add_theme_color_override("font_color", Color(0.98, 0.94, 0.82))
	center_box.add_child(_challenge_title)

	_challenge_progress = Label.new()
	_challenge_progress.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	_challenge_progress.add_theme_color_override("font_color", Color(0.65, 0.90, 1.0))
	center_box.add_child(_challenge_progress)

	_boss_box = VBoxContainer.new()
	_boss_box.visible = false
	center_box.add_child(_boss_box)
	_boss_label = Label.new()
	_boss_label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	_boss_label.add_theme_font_size_override("font_size", 15)
	_boss_label.add_theme_color_override("font_color", Color(1.0, 0.34, 0.52))
	_boss_box.add_child(_boss_label)
	_boss_bar = ProgressBar.new()
	_boss_bar.custom_minimum_size = Vector2(360, 18)
	_boss_bar.show_percentage = false
	_style_progress_bar(_boss_bar, Color(0.92, 0.14, 0.40))
	_boss_box.add_child(_boss_bar)

	var util_row := HBoxContainer.new()
	util_row.set_anchors_preset(Control.PRESET_TOP_RIGHT)
	util_row.offset_left = -365
	util_row.offset_right = -14
	util_row.offset_top = 14
	util_row.add_theme_constant_override("separation", 6)
	util_row.alignment = BoxContainer.ALIGNMENT_END
	root.add_child(util_row)

	_fpp_btn = _make_btn("TPP", Vector2(62, 42))
	_fpp_btn.pressed.connect(_on_toggle_view)
	util_row.add_child(_fpp_btn)

	var armory_btn := _make_btn("ARMORY", Vector2(88, 42))
	armory_btn.pressed.connect(_toggle_armory)
	util_row.add_child(armory_btn)

	var maps_btn := _make_btn("MAPS", Vector2(76, 42))
	maps_btn.pressed.connect(_toggle_maps)
	util_row.add_child(maps_btn)

	var menu_btn := _make_btn("MENU", Vector2(74, 42), Color(0.18, 0.14, 0.24, 0.92), Color(0.95, 0.78, 0.36))
	menu_btn.pressed.connect(_toggle_settings)
	util_row.add_child(menu_btn)

	var reticle := ColorRect.new()
	reticle.color = Color(1.0, 1.0, 1.0, 0.72)
	reticle.custom_minimum_size = Vector2(6, 6)
	reticle.set_anchors_preset(Control.PRESET_CENTER)
	reticle.offset_left = -3
	reticle.offset_top = -3
	reticle.offset_right = 3
	reticle.offset_bottom = 3
	reticle.mouse_filter = Control.MOUSE_FILTER_IGNORE
	root.add_child(reticle)

	_lock_reticle = Label.new()
	_lock_reticle.text = "[  +  ]"
	_lock_reticle.add_theme_font_size_override("font_size", 22)
	_lock_reticle.add_theme_color_override("font_color", Color(1.0, 0.30, 0.38))
	_lock_reticle.mouse_filter = Control.MOUSE_FILTER_IGNORE
	_lock_reticle.visible = false
	root.add_child(_lock_reticle)

	_joy_bg = Panel.new()
	_joy_bg.set_anchors_preset(Control.PRESET_BOTTOM_LEFT)
	_joy_bg.offset_left = 42
	_joy_bg.offset_top = -196
	_joy_bg.offset_right = 186
	_joy_bg.offset_bottom = -52
	_joy_bg.mouse_filter = Control.MOUSE_FILTER_IGNORE
	var jbg_sb := StyleBoxFlat.new()
	jbg_sb.bg_color = Color(0.08, 0.10, 0.18, 0.36)
	jbg_sb.border_color = Color(0.85, 0.74, 0.38, 0.50)
	jbg_sb.set_border_width_all(2)
	jbg_sb.set_corner_radius_all(72)
	_joy_bg.add_theme_stylebox_override("panel", jbg_sb)
	root.add_child(_joy_bg)

	_joy_knob = Panel.new()
	_joy_knob.size = Vector2(54, 54)
	_joy_knob.position = Vector2(45, 45)
	_joy_knob.mouse_filter = Control.MOUSE_FILTER_IGNORE
	var jkn_sb := StyleBoxFlat.new()
	jkn_sb.bg_color = Color(0.35, 0.88, 1.0, 0.78)
	jkn_sb.set_corner_radius_all(27)
	_joy_knob.add_theme_stylebox_override("panel", jkn_sb)
	_joy_bg.add_child(_joy_knob)

	var spell_scroll := ScrollContainer.new()
	spell_scroll.set_anchors_preset(Control.PRESET_BOTTOM_WIDE)
	spell_scroll.offset_left = 210
	spell_scroll.offset_right = -300
	spell_scroll.offset_top = -76
	spell_scroll.offset_bottom = -12
	root.add_child(spell_scroll)

	_spell_bar = HBoxContainer.new()
	_spell_bar.add_theme_constant_override("separation", 6)
	spell_scroll.add_child(_spell_bar)
	for sid in GameState.SPELL_ORDER:
		var sdata: Dictionary = SpellDatabase.get_spell(sid)
		var b := _make_btn(String(sdata["short"]), Vector2(76, 54))
		b.pressed.connect(func() -> void: _on_spell_clicked(sid))
		_spell_bar.add_child(b)
		_spell_buttons[sid] = b

	var combat := Control.new()
	combat.set_anchors_preset(Control.PRESET_BOTTOM_RIGHT)
	combat.offset_left = -295
	combat.offset_top = -245
	combat.offset_right = -14
	combat.offset_bottom = -14
	root.add_child(combat)

	var cast_btn := _make_btn("CAST\n(Hold)", Vector2(106, 106), Color(0.10, 0.28, 0.44, 0.92), Color(0.42, 0.90, 1.0))
	cast_btn.position = Vector2(166, 114)
	cast_btn.button_down.connect(func() -> void:
		if player:
			player.on_spell_button_down()
	)
	cast_btn.button_up.connect(func() -> void:
		if player:
			player.on_spell_button_up()
	)
	combat.add_child(cast_btn)

	var hit_btn := _make_btn("HIT", Vector2(84, 84), Color(0.32, 0.22, 0.08, 0.92), Color(1.0, 0.80, 0.34))
	hit_btn.position = Vector2(68, 132)
	hit_btn.pressed.connect(func() -> void:
		if player:
			player.trigger_normal_attack()
	)
	combat.add_child(hit_btn)

	_blink_btn = _make_btn("BLINK", Vector2(86, 60), Color(0.08, 0.28, 0.28, 0.92), Color(0.45, 0.98, 0.84))
	_blink_btn.position = Vector2(176, 36)
	_blink_btn.pressed.connect(func() -> void:
		if player:
			player.trigger_blink_dash()
	)
	combat.add_child(_blink_btn)

	var jump_btn := _make_btn("JUMP", Vector2(76, 54))
	jump_btn.position = Vector2(82, 52)
	jump_btn.pressed.connect(func() -> void:
		if player:
			player.trigger_jump()
	)
	combat.add_child(jump_btn)

	_lock_btn = _make_btn("LOCK", Vector2(68, 48), Color(0.24, 0.10, 0.16, 0.92), Color(1.0, 0.42, 0.54))
	_lock_btn.position = Vector2(4, 152)
	_lock_btn.pressed.connect(_on_toggle_lock)
	combat.add_child(_lock_btn)

	_toast_label = Label.new()
	_toast_label.set_anchors_preset(Control.PRESET_CENTER_TOP)
	_toast_label.offset_top = 88
	_toast_label.offset_left = -240
	_toast_label.offset_right = 240
	_toast_label.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	_toast_label.add_theme_font_size_override("font_size", 20)
	_toast_label.add_theme_color_override("font_color", Color(1.0, 0.90, 0.35))
	_toast_label.visible = false
	root.add_child(_toast_label)

	_armory_panel = PanelContainer.new()
	_armory_panel.set_anchors_preset(Control.PRESET_CENTER)
	_armory_panel.offset_left = -245
	_armory_panel.offset_right = 245
	_armory_panel.offset_top = -205
	_armory_panel.offset_bottom = 205
	_armory_panel.add_theme_stylebox_override("panel", _make_rpg_panel_style())
	_armory_panel.visible = false
	root.add_child(_armory_panel)

	var armory_scroll := ScrollContainer.new()
	_armory_panel.add_child(armory_scroll)
	_armory_list = VBoxContainer.new()
	_armory_list.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	_armory_list.add_theme_constant_override("separation", 6)
	armory_scroll.add_child(_armory_list)

	_maps_panel = PanelContainer.new()
	_maps_panel.set_anchors_preset(Control.PRESET_CENTER)
	_maps_panel.offset_left = -250
	_maps_panel.offset_right = 250
	_maps_panel.offset_top = -225
	_maps_panel.offset_bottom = 225
	_maps_panel.add_theme_stylebox_override("panel", _make_rpg_panel_style())
	_maps_panel.visible = false
	root.add_child(_maps_panel)

	var mscroll := ScrollContainer.new()
	_maps_panel.add_child(mscroll)
	var mvb := VBoxContainer.new()
	mvb.size_flags_horizontal = Control.SIZE_EXPAND_FILL
	mvb.add_theme_constant_override("separation", 6)
	mscroll.add_child(mvb)

	var m_hdr := Label.new()
	m_hdr.text = "REALM MAPS (6 FANTASY WORLDS)"
	m_hdr.add_theme_color_override("font_color", Color(1.0, 0.86, 0.38))
	mvb.add_child(m_hdr)
	for m in GameState.MAPS:
		var mid: String = String(m["id"])
		var mb := _make_btn("%s — %s" % [m["name"], m["subtitle"]], Vector2(440, 38))
		mb.pressed.connect(func() -> void:
			_maps_panel.visible = false
			map_change_requested.emit(mid)
		)
		mvb.add_child(mb)

	var c_hdr := Label.new()
	c_hdr.text = "CHALLENGES & BOSSES"
	c_hdr.add_theme_color_override("font_color", Color(0.45, 0.92, 1.0))
	mvb.add_child(c_hdr)
	for ch in GameState.CHALLENGES:
		var cid: String = String(ch["id"])
		var cb := _make_btn("%s (+%d Essence)" % [ch["name"], int(ch["reward"])], Vector2(440, 38))
		cb.pressed.connect(func() -> void:
			_maps_panel.visible = false
			challenge_change_requested.emit(cid)
		)
		mvb.add_child(cb)

	var close_m := _make_btn("CLOSE", Vector2(120, 36))
	close_m.pressed.connect(func() -> void: _maps_panel.visible = false)
	mvb.add_child(close_m)

	_settings_panel = PanelContainer.new()
	_settings_panel.set_anchors_preset(Control.PRESET_CENTER)
	_settings_panel.offset_left = -220
	_settings_panel.offset_right = 220
	_settings_panel.offset_top = -185
	_settings_panel.offset_bottom = 185
	_settings_panel.add_theme_stylebox_override("panel", _make_rpg_panel_style())
	_settings_panel.visible = false
	root.add_child(_settings_panel)

	var svb_set := VBoxContainer.new()
	svb_set.add_theme_constant_override("separation", 10)
	_settings_panel.add_child(svb_set)

	var set_hdr := Label.new()
	set_hdr.text = "PAUSED & SETTINGS"
	set_hdr.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	set_hdr.add_theme_font_size_override("font_size", 20)
	set_hdr.add_theme_color_override("font_color", Color(1.0, 0.86, 0.38))
	svb_set.add_child(set_hdr)

	var resume_btn := _make_btn("RESUME GAME", Vector2(360, 44), Color(0.14, 0.34, 0.22, 0.95), Color(0.45, 0.98, 0.65))
	resume_btn.pressed.connect(_toggle_settings)
	svb_set.add_child(resume_btn)

	_quality_btn = _make_btn("Graphics: " + String(PerformanceManager.get_profile()["label"]), Vector2(360, 42))
	_quality_btn.pressed.connect(_on_cycle_quality)
	svb_set.add_child(_quality_btn)

	_mute_btn = _make_btn("Audio SFX: ON", Vector2(360, 42))
	_mute_btn.pressed.connect(_on_toggle_mute)
	svb_set.add_child(_mute_btn)

	_cam_dist_btn = _make_btn("Camera Distance: Standard (4.6m)", Vector2(360, 42))
	_cam_dist_btn.pressed.connect(_on_cycle_camera_distance)
	svb_set.add_child(_cam_dist_btn)

	var title_btn := _make_btn("RETURN TO TITLE SCREEN", Vector2(360, 42), Color(0.32, 0.12, 0.16, 0.92), Color(1.0, 0.45, 0.52))
	title_btn.pressed.connect(func() -> void:
		get_tree().paused = false
		get_tree().change_scene_to_file("res://scenes/main.tscn")
	)
	svb_set.add_child(title_btn)


func _make_btn(text: String, min_size: Vector2, bg_col: Color = Color(0.10, 0.12, 0.22, 0.90), border_col: Color = Color(0.84, 0.70, 0.34, 0.78)) -> Button:
	var b := Button.new()
	b.text = text
	b.custom_minimum_size = min_size
	b.add_theme_stylebox_override("normal", _make_rpg_btn_style(bg_col, border_col))
	b.add_theme_stylebox_override("hover", _make_rpg_btn_style(bg_col.lightened(0.12), border_col.lightened(0.15)))
	b.add_theme_stylebox_override("pressed", _make_rpg_btn_style(bg_col.darkened(0.15), Color(1.0, 0.92, 0.52)))
	b.add_theme_color_override("font_color", Color(0.96, 0.95, 0.90))
	return b


func _on_toggle_view() -> void:
	if camera_rig == null:
		return
	var fpp: bool = camera_rig.toggle_perspective()
	_fpp_btn.text = "FPP" if fpp else "TPP"
	if player:
		player.set_first_person_visibility(fpp)


func _on_toggle_lock() -> void:
	if camera_rig == null:
		return
	var locked: Node3D = camera_rig.toggle_target_lock()
	if locked != null:
		_show_toast("Target Locked!")
	else:
		_show_toast("Target Lock Cleared")


func _on_cycle_quality() -> void:
	PerformanceManager.cycle_preset()
	_quality_btn.text = "Graphics: " + String(PerformanceManager.get_profile()["label"])
	_show_toast("Graphics set to " + PerformanceManager.current_preset.to_upper())


func _on_toggle_mute() -> void:
	var is_muted: bool = SfxManager.toggle_mute()
	_mute_btn.text = "Audio SFX: MUTED" if is_muted else "Audio SFX: ON"


func _on_cycle_camera_distance() -> void:
	var dists: Array[float] = [3.6, 4.6, 6.0]
	var labels: Array[String] = ["Close (3.6m)", "Standard (4.6m)", "Wide (6.0m)"]
	_cam_dist_idx = (_cam_dist_idx + 1) % dists.size()
	if camera_rig:
		camera_rig.set_arm_length(dists[_cam_dist_idx])
	_cam_dist_btn.text = "Camera Distance: " + labels[_cam_dist_idx]


func _on_spell_clicked(sid: String) -> void:
	if not GameState.select_spell(sid):
		var req: int = int(GameState.SPELL_UNLOCK_RANK.get(sid, 2))
		_show_toast("Reach Mage Rank %d to unlock %s!" % [req, sid.capitalize()])


func _toggle_armory() -> void:
	_maps_panel.visible = false
	_settings_panel.visible = false
	get_tree().paused = false
	_armory_panel.visible = not _armory_panel.visible
	if _armory_panel.visible:
		_rebuild_armory_list()


func _toggle_maps() -> void:
	_armory_panel.visible = false
	_settings_panel.visible = false
	get_tree().paused = false
	_maps_panel.visible = not _maps_panel.visible


func _toggle_settings() -> void:
	_armory_panel.visible = false
	_maps_panel.visible = false
	_settings_panel.visible = not _settings_panel.visible
	get_tree().paused = _settings_panel.visible


func _rebuild_armory_list() -> void:
	for child in _armory_list.get_children():
		child.queue_free()

	var hdr := Label.new()
	hdr.text = "ARTIFACTS (Essence: %d)" % GameState.essence
	hdr.add_theme_color_override("font_color", Color(1.0, 0.86, 0.38))
	_armory_list.add_child(hdr)

	for wid in ["staff", "sword", "spear"]:
		var info: Dictionary = GameState.ARTIFACTS[wid]
		var owned: bool = GameState.unlocked_weapons.has(wid)
		var equipped: bool = GameState.equipped_weapon == wid
		var label_txt: String = "%s [%s]" % [info["name"], "EQUIPPED" if equipped else ("EQUIP" if owned else "%d Essence" % int(info["cost"]))]
		var btn := _make_btn(label_txt, Vector2(430, 40))
		btn.pressed.connect(func() -> void:
			if GameState.unlock_or_equip_weapon(wid):
				_show_toast("Equipped %s!" % info["name"])
				_rebuild_armory_list()
			else:
				_show_toast("Need %d Essence — complete challenges or defeat foes!" % int(info["cost"]))
		)
		_armory_list.add_child(btn)

	var shdr := Label.new()
	shdr.text = "ARCANE STAFF STYLES"
	shdr.add_theme_color_override("font_color", Color(0.45, 0.92, 1.0))
	_armory_list.add_child(shdr)

	for sid in ["base", "gilded", "void", "sage"]:
		var sinfo: Dictionary = GameState.STAFF_STYLES[sid]
		var owned: bool = GameState.unlocked_staff_styles.has(sid)
		var eq: bool = GameState.equipped_weapon == "staff" and GameState.equipped_staff_style == sid
		var stxt: String = "%s Staff [%s]" % [sinfo["name"], "ACTIVE" if eq else ("APPLY" if owned else "%d Essence" % int(sinfo["cost"]))]
		var sbtn := _make_btn(stxt, Vector2(430, 38))
		sbtn.pressed.connect(func() -> void:
			if GameState.unlock_or_equip_staff_style(sid):
				_show_toast("Styled Staff: %s!" % sinfo["name"])
				_rebuild_armory_list()
			else:
				_show_toast("Need %d Essence to unlock %s style!" % [int(sinfo["cost"]), sinfo["name"]])
		)
		_armory_list.add_child(sbtn)

	var close_b := _make_btn("CLOSE", Vector2(120, 36))
	close_b.pressed.connect(func() -> void: _armory_panel.visible = false)
	_armory_list.add_child(close_b)


func _refresh_stats() -> void:
	_rank_label.text = "RANK %d MAGE (%d/%d XP)" % [GameState.mage_rank, GameState.xp, GameState.xp_for_next_rank()]
	_essence_label.text = "%d Essence" % GameState.essence
	_hp_bar.max_value = GameState.player_max_hp
	_hp_bar.value = GameState.player_hp
	_mana_bar.max_value = GameState.player_max_mana
	_mana_bar.value = GameState.player_mana
	_xp_bar.max_value = GameState.xp_for_next_rank()
	_xp_bar.value = GameState.xp


func _refresh_spell_bar() -> void:
	for sid in GameState.SPELL_ORDER:
		var b := _spell_buttons.get(sid) as Button
		if b == null:
			continue
		var sdata: Dictionary = SpellDatabase.get_spell(sid)
		var unlocked: bool = GameState.is_spell_unlocked(sid)
		if unlocked:
			var rem: float = player.get_spell_cooldown_remaining(sid) if player else 0.0
			if rem > 0.05:
				b.text = "%s\n%.1fs" % [String(sdata["short"]), rem]
				b.modulate = Color(0.60, 0.68, 0.80)
			else:
				b.text = String(sdata["short"])
				b.modulate = Color(1.0, 0.94, 0.45) if GameState.selected_spell == sid else Color(0.92, 0.95, 1.0)
		else:
			b.text = "%s\nR%d" % [String(sdata["short"]), int(GameState.SPELL_UNLOCK_RANK[sid])]
			b.modulate = Color(0.45, 0.45, 0.52)


func _on_rank_up(new_rank: int, newly_unlocked: Array[String]) -> void:
	SfxManager.play_rank_up()
	_refresh_spell_bar()
	var msg: String = "MAGE RANK %d! Magic Power Upgraded!" % new_rank
	if not newly_unlocked.is_empty():
		msg += " Unlocked: " + ", ".join(newly_unlocked).to_upper()
	_show_toast(msg)


func _on_challenge_status(title: String, _subtitle: String, progress_text: String) -> void:
	_challenge_title.text = title
	_challenge_progress.text = progress_text


func _on_boss_hud(active: bool, boss_name: String, hp_ratio: float, phase: int) -> void:
	_boss_box.visible = active
	_boss_label.text = "%s  [PHASE %d]" % [boss_name, phase]
	_boss_bar.max_value = 1.0
	_boss_bar.value = hp_ratio


func _on_cinematic_mode(active: bool, banner_text: String) -> void:
	if _cine_tween and _cine_tween.is_valid():
		_cine_tween.kill()
	_cine_tween = create_tween().set_parallel(true)
	_cine_tween.set_ignore_time_scale(true)
	_cine_tween.set_trans(Tween.TRANS_CUBIC).set_ease(Tween.EASE_OUT)
	if active:
		_cine_top.visible = true
		_cine_bottom.visible = true
		_cine_label.text = banner_text
		_cine_label.modulate.a = 0.0
		_cine_tween.tween_property(_cine_top, "offset_bottom", 66.0, 0.28)
		_cine_tween.tween_property(_cine_bottom, "offset_top", -74.0, 0.28)
		_cine_tween.tween_property(_cine_label, "modulate:a", 1.0, 0.24)
	else:
		_cine_tween.tween_property(_cine_top, "offset_bottom", 0.0, 0.22)
		_cine_tween.tween_property(_cine_bottom, "offset_top", 0.0, 0.22)
		_cine_tween.tween_property(_cine_label, "modulate:a", 0.0, 0.16)
		_cine_tween.chain().tween_callback(func() -> void:
			_cine_top.visible = false
			_cine_bottom.visible = false
		)


func _show_toast(msg: String) -> void:
	_toast_label.text = msg
	_toast_label.visible = true
	await get_tree().create_timer(2.6, true, false, true).timeout
	if is_inside_tree() and _toast_label.text == msg:
		_toast_label.visible = false


func _process(_delta: float) -> void:
	if player and _blink_btn:
		var cd: float = player.get_blink_cooldown_ratio()
		_blink_btn.text = "BLINK" if cd <= 0.01 else "%.1fs" % (cd * player.blink_cooldown)
		_refresh_spell_bar()

	if camera_rig and _lock_reticle:
		var lt: Node3D = camera_rig.get_locked_target()
		var cam: Camera3D = camera_rig.get_camera()
		if lt != null and cam != null:
			var target_world: Vector3 = lt.global_position + Vector3(0.0, 1.35, 0.0)
			if not cam.is_position_behind(target_world):
				var screen_p: Vector2 = cam.unproject_position(target_world)
				_lock_reticle.position = screen_p - Vector2(30.0, 16.0)
				_lock_reticle.visible = true
			else:
				_lock_reticle.visible = false
		else:
			_lock_reticle.visible = false


func _unhandled_input(event: InputEvent) -> void:
	if get_tree().paused:
		return
	var vp_w: float = get_viewport().get_visible_rect().size.x
	if event is InputEventScreenTouch:
		var ev := event as InputEventScreenTouch
		if ev.pressed:
			if ev.position.x < vp_w * 0.42 and _joy_touch_id == -1:
				_joy_touch_id = ev.index
				_joy_origin = ev.position
			elif ev.position.x >= vp_w * 0.42 and _look_touch_id == -1:
				_look_touch_id = ev.index
				_look_last_pos = ev.position
		else:
			if ev.index == _joy_touch_id:
				_joy_touch_id = -1
				if player:
					player.joystick_vector = Vector2.ZERO
				_joy_knob.position = Vector2(45, 45)
			elif ev.index == _look_touch_id:
				_look_touch_id = -1
	elif event is InputEventScreenDrag:
		var drag := event as InputEventScreenDrag
		if drag.index == _joy_touch_id:
			var delta_v: Vector2 = (drag.position - _joy_origin) / 60.0
			if delta_v.length() > 1.0:
				delta_v = delta_v.normalized()
			if player:
				player.joystick_vector = delta_v
			_joy_knob.position = Vector2(45, 45) + delta_v * 42.0
		elif drag.index == _look_touch_id:
			var diff: Vector2 = drag.position - _look_last_pos
			_look_last_pos = drag.position
			if camera_rig:
				camera_rig.apply_look_delta(diff.x, diff.y)
	elif event is InputEventMouseMotion and Input.is_mouse_button_pressed(MOUSE_BUTTON_RIGHT):
		var mm := event as InputEventMouseMotion
		if camera_rig:
			camera_rig.apply_look_delta(mm.relative.x, mm.relative.y)
