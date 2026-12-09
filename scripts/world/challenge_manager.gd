class_name ChallengeManager
extends Node3D

var camera_rig: CameraRig
var spell_executor: SpellExecutor
var map_builder: MapBuilder
var _active_enemies: int = 0
var _wave: int = 0
var _destroyed_count: int = 0
var _trial_timer: float = 0.0
var _trial_active: bool = false


func start_challenge(challenge_id: String) -> void:
	_clear_enemies()
	_wave = 0
	_destroyed_count = 0
	_trial_active = false
	GameState.current_challenge_id = challenge_id
	GameState.boss_hud_changed.emit(false, "", 0.0, 1)

	match challenge_id:
		"wave_survival":
			_start_next_wave()
		"destruction_trial":
			_start_destruction_trial()
		"boss_rush":
			_start_boss_fight()
		_:
			_spawn_enemy("dummy", Vector3(0.0, 0.5, -7.5))
			_spawn_enemy("warrior", Vector3(-9.5, 0.5, -13.0))
			_spawn_enemy("wisp", Vector3(9.5, 0.5, -13.0))
			GameState.challenge_status_changed.emit(
				"FREE ARCANE ARENA",
				"Test combos on the Combat Dummy, lock targets, and shatter ruins",
				"Open Sandbox"
			)


func _clear_enemies() -> void:
	for e in get_tree().get_nodes_in_group("enemies"):
		if is_instance_valid(e):
			e.queue_free()
	_active_enemies = 0


func _spawn_enemy(kind: String, pos: Vector3) -> void:
	var enemy := EnemyBase.new()
	add_child(enemy)
	enemy.global_position = pos
	enemy.setup(kind, GameState.mage_rank)
	if kind != "dummy":
		enemy.defeated.connect(_on_enemy_defeated)
		_active_enemies += 1


func _start_next_wave() -> void:
	_wave += 1
	if _wave > 3:
		GameState.add_xp_and_essence(220, 220)
		SfxManager.play_rank_up()
		GameState.challenge_status_changed.emit(
			"WAVE SURVIVAL CLEARED!",
			"+220 XP & +220 Essence earned",
			"Victory"
		)
		return

	var wave_roster: Array[String] = []
	if _wave == 1:
		wave_roster = ["warrior", "wisp", "warrior"]
	elif _wave == 2:
		wave_roster = ["stalker", "pyromancer", "sentinel", "wisp"]
	else:
		wave_roster = ["elite", "sentinel", "pyromancer", "stalker", "warrior"]

	var count: int = wave_roster.size()
	for i in count:
		var ang: float = float(i) * TAU / float(count)
		var pos := Vector3(cos(ang) * 14.5, 0.5, sin(ang) * 14.5 - 4.0)
		_spawn_enemy(wave_roster[i], pos)

	GameState.challenge_status_changed.emit(
		"WAVE SURVIVAL",
		"Defeat all elemental constructs & elites",
		"Wave %d / 3  (%d foes)" % [_wave, _active_enemies]
	)


func _on_enemy_defeated(_enemy: EnemyBase) -> void:
	_active_enemies = maxi(0, _active_enemies - 1)
	if GameState.current_challenge_id == "wave_survival":
		GameState.challenge_status_changed.emit(
			"WAVE SURVIVAL",
			"Defeat all elemental constructs & elites",
			"Wave %d / 3  (%d left)" % [_wave, _active_enemies]
		)
		if _active_enemies == 0:
			await get_tree().create_timer(1.2).timeout
			if is_inside_tree() and GameState.current_challenge_id == "wave_survival":
				_start_next_wave()


func _start_destruction_trial() -> void:
	_destroyed_count = 0
	_trial_timer = 60.0
	_trial_active = true
	for prop in get_tree().get_nodes_in_group("destructible"):
		if prop is DestructibleProp:
			if not prop.destroyed.is_connected(_on_prop_destroyed):
				prop.destroyed.connect(_on_prop_destroyed)
	GameState.challenge_status_changed.emit(
		"DESTRUCTION TRIAL",
		"Shatter 6 structures before time runs out!",
		"0 / 6  |  60s"
	)


func _on_prop_destroyed(_prop: DestructibleProp) -> void:
	if not _trial_active:
		return
	_destroyed_count += 1
	if _destroyed_count >= 6:
		_trial_active = false
		GameState.add_xp_and_essence(160, 160)
		SfxManager.play_rank_up()
		GameState.challenge_status_changed.emit(
			"DESTRUCTION TRIAL CLEARED!",
			"+160 XP & +160 Essence earned",
			"6 / 6 Shattered!"
		)


func _start_boss_fight() -> void:
	var boss := BossMalakor.new()
	add_child(boss)
	boss.global_position = Vector3(0.0, 0.5, -14.0)
	boss.setup(GameState.mage_rank, spell_executor, map_builder)
	boss.boss_defeated.connect(func() -> void:
		GameState.challenge_status_changed.emit(
			"MALAKOR VANQUISHED!",
			"+320 XP & +280 Essence earned",
			"Boss Defeated"
		)
	)
	GameState.challenge_status_changed.emit(
		"BOSS DUEL: MALAKOR",
		"3 Phases: Rift Barrages, Crimson Pillars & Void Cataclysm!",
		"Boss Active"
	)
	if camera_rig:
		camera_rig.play_boss_intro_cinematic(boss.global_position, "MALAKOR — THE RIFT ARCHMAGE", 2.4)


func _process(delta: float) -> void:
	if _trial_active:
		_trial_timer = maxf(0.0, _trial_timer - delta)
		GameState.challenge_status_changed.emit(
			"DESTRUCTION TRIAL",
			"Shatter 6 structures before time runs out!",
			"%d / 6  |  %ds" % [_destroyed_count, int(ceil(_trial_timer))]
		)
		if _trial_timer <= 0.0:
			_trial_active = false
			GameState.challenge_status_changed.emit(
				"TRIAL EXPIRED",
				"Use Time spell to restore ruins or retry!",
				"%d / 6" % _destroyed_count
			)
