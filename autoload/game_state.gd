extends Node

signal stats_changed
signal spell_selected(spell_id: String)
signal weapon_changed(weapon_id: String, staff_style_id: String)
signal rank_up(new_rank: int, newly_unlocked: Array[String])
signal challenge_status_changed(title: String, subtitle: String, progress_text: String)
signal boss_hud_changed(active: bool, boss_name: String, hp_ratio: float, phase: int)
signal cinematic_mode_changed(active: bool, banner_text: String)

const SAVE_PATH := "user://magikcraft_save.json"

const SPELL_ORDER: Array[String] = [
	"fire",
	"frost",
	"wind",
	"growth",
	"tornado",
	"explosion",
	"time",
	"cleave",
	"singularity",
]

const SPELL_UNLOCK_RANK: Dictionary = {
	"fire": 1,
	"frost": 1,
	"wind": 2,
	"growth": 3,
	"tornado": 4,
	"explosion": 5,
	"time": 6,
	"cleave": 7,
	"singularity": 8,
}

const ARTIFACTS: Dictionary = {
	"staff": {
		"name": "Arcane Staff",
		"cost": 0,
		"damage": 24.0,
		"range": 2.9,
		"speed": 1.0,
		"magic_bonus": 1.15,
		"desc": "Balanced arcane focus. Boosts spell power and supports custom staff styles.",
	},
	"sword": {
		"name": "Arcane Runeblade",
		"cost": 180,
		"damage": 34.0,
		"range": 3.2,
		"speed": 1.28,
		"magic_bonus": 1.05,
		"desc": "Swift wide-arc anime runeblade. Fast 3-hit melee combos with energy waves.",
	},
	"spear": {
		"name": "Astral Halberd Spear",
		"cost": 320,
		"damage": 42.0,
		"range": 4.4,
		"speed": 1.08,
		"magic_bonus": 1.25,
		"desc": "Long-reach piercing halberd that amplifies focused spell blasts.",
	},
}

const STAFF_STYLES: Dictionary = {
	"base": {
		"name": "Apprentice Ash",
		"cost": 0,
		"model": "res://assets/models/staff_base.glb",
		"color": Color(0.28, 0.86, 1.0),
	},
	"gilded": {
		"name": "Gilded Astral",
		"cost": 120,
		"model": "res://assets/models/staff_gilded.glb",
		"color": Color(1.0, 0.84, 0.24),
	},
	"void": {
		"name": "Crimson Void",
		"cost": 220,
		"model": "res://assets/models/staff_void.glb",
		"color": Color(0.95, 0.18, 0.45),
	},
	"sage": {
		"name": "Emerald Sage",
		"cost": 260,
		"model": "res://assets/models/staff_sage.glb",
		"color": Color(0.24, 0.96, 0.56),
	},
}

const MAPS: Array[Dictionary] = [
	{
		"id": "arcane_academy",
		"name": "Arcane Academy",
		"subtitle": "Golden-hour marble courtyard, mage towers & ley-line dais",
	},
	{
		"id": "forgotten_forest",
		"name": "Forgotten Forest",
		"subtitle": "Emerald twilight woods, ancient roots & glowing monoliths",
	},
	{
		"id": "volcanic_wasteland",
		"name": "Volcanic Wasteland",
		"subtitle": "Scorched basalt craters, magma fissures & ember storms",
	},
	{
		"id": "frozen_kingdom",
		"name": "Frozen Kingdom",
		"subtitle": "Snow-swept mountain peaks, glacier spires & blizzard winds",
	},
	{
		"id": "ancient_ruins",
		"name": "Ancient Ruins",
		"subtitle": "Shattered sky arches, weathered stone columns & golden haze",
	},
	{
		"id": "void_dimension",
		"name": "Void Dimension",
		"subtitle": "Abyssal crimson-violet sanctum of Malakor, The Rift Archmage",
	},
]

const CHALLENGES: Array[Dictionary] = [
	{
		"id": "free_roam",
		"name": "Free Arcane Arena",
		"desc": "Explore, test cinematic hand-sign spells, smash structures, and battle foes.",
		"reward": 50,
	},
	{
		"id": "wave_survival",
		"name": "Wave Survival",
		"desc": "Defeat 3 escalating waves of Shadow Wisps and Runic Sentinels.",
		"reward": 180,
	},
	{
		"id": "destruction_trial",
		"name": "Destruction Trial",
		"desc": "Shatter 6 arcane structures within 60 seconds using destructive magic.",
		"reward": 160,
	},
	{
		"id": "boss_rush",
		"name": "Rift Archmage Boss",
		"desc": "Confront Malakor in a multi-phase boss duel with cinematic intro and finisher.",
		"reward": 350,
	},
]

var mage_rank: int = 1
var xp: int = 0
var essence: int = 100
var player_hp: float = 100.0
var player_max_hp: float = 100.0
var player_mana: float = 100.0
var player_max_mana: float = 100.0

var selected_spell: String = "fire"
var equipped_weapon: String = "staff"
var equipped_staff_style: String = "base"
var unlocked_weapons: Array[String] = ["staff"]
var unlocked_staff_styles: Array[String] = ["base"]

var current_map_id: String = "arcane_academy"
var current_challenge_id: String = "free_roam"
var is_first_person: bool = false


func _ready() -> void:
	load_game()


func xp_for_next_rank() -> int:
	return 100 + (mage_rank - 1) * 85


func get_magic_power_multiplier() -> float:
	var weapon_data: Dictionary = ARTIFACTS.get(equipped_weapon, ARTIFACTS["staff"])
	var weapon_bonus: float = float(weapon_data.get("magic_bonus", 1.0))
	return (1.0 + float(mage_rank - 1) * 0.22) * weapon_bonus


func is_spell_unlocked(spell_id: String) -> bool:
	var req_rank: int = int(SPELL_UNLOCK_RANK.get(spell_id, 99))
	return mage_rank >= req_rank


func select_spell(spell_id: String) -> bool:
	if not is_spell_unlocked(spell_id):
		return false
	selected_spell = spell_id
	spell_selected.emit(spell_id)
	stats_changed.emit()
	return true


func add_xp_and_essence(xp_gain: int, essence_gain: int) -> void:
	xp += xp_gain
	essence += essence_gain
	var unlocked_now: Array[String] = []
	while xp >= xp_for_next_rank() and mage_rank < 12:
		xp -= xp_for_next_rank()
		mage_rank += 1
		player_max_hp = 100.0 + float(mage_rank - 1) * 15.0
		player_max_mana = 100.0 + float(mage_rank - 1) * 12.0
		player_hp = player_max_hp
		player_mana = player_max_mana
		for sid in SPELL_ORDER:
			if int(SPELL_UNLOCK_RANK.get(sid, 99)) == mage_rank:
				unlocked_now.append(sid)
		rank_up.emit(mage_rank, unlocked_now)
	save_game()
	stats_changed.emit()


func unlock_or_equip_weapon(weapon_id: String) -> bool:
	if not ARTIFACTS.has(weapon_id):
		return false
	if unlocked_weapons.has(weapon_id):
		equipped_weapon = weapon_id
		weapon_changed.emit(equipped_weapon, equipped_staff_style)
		save_game()
		stats_changed.emit()
		return true
	var cost: int = int(ARTIFACTS[weapon_id]["cost"])
	if essence < cost:
		return false
	essence -= cost
	unlocked_weapons.append(weapon_id)
	equipped_weapon = weapon_id
	weapon_changed.emit(equipped_weapon, equipped_staff_style)
	save_game()
	stats_changed.emit()
	return true


func unlock_or_equip_staff_style(style_id: String) -> bool:
	if not STAFF_STYLES.has(style_id):
		return false
	if unlocked_staff_styles.has(style_id):
		equipped_staff_style = style_id
		equipped_weapon = "staff"
		weapon_changed.emit(equipped_weapon, equipped_staff_style)
		save_game()
		stats_changed.emit()
		return true
	var cost: int = int(STAFF_STYLES[style_id]["cost"])
	if essence < cost:
		return false
	essence -= cost
	unlocked_staff_styles.append(style_id)
	equipped_staff_style = style_id
	equipped_weapon = "staff"
	weapon_changed.emit(equipped_weapon, equipped_staff_style)
	save_game()
	stats_changed.emit()
	return true


func get_active_weapon_model_path() -> String:
	if equipped_weapon == "sword":
		return "res://assets/models/artifact_sword.glb"
	if equipped_weapon == "spear":
		return "res://assets/models/artifact_spear.glb"
	var style_info: Dictionary = STAFF_STYLES.get(equipped_staff_style, STAFF_STYLES["base"])
	return String(style_info.get("model", "res://assets/models/staff_base.glb"))


func consume_mana(amount: float) -> bool:
	if player_mana < amount:
		return false
	player_mana = maxf(0.0, player_mana - amount)
	stats_changed.emit()
	return true


func regen_mana(delta: float) -> void:
	if player_mana < player_max_mana:
		var rate: float = 16.0 + float(mage_rank - 1) * 2.5
		player_mana = minf(player_max_mana, player_mana + rate * delta)
		stats_changed.emit()


func damage_player(amount: float) -> void:
	player_hp = maxf(0.0, player_hp - amount)
	stats_changed.emit()


func heal_player_full() -> void:
	player_hp = player_max_hp
	player_mana = player_max_mana
	stats_changed.emit()


func save_game() -> void:
	var data: Dictionary = {
		"mage_rank": mage_rank,
		"xp": xp,
		"essence": essence,
		"selected_spell": selected_spell,
		"equipped_weapon": equipped_weapon,
		"equipped_staff_style": equipped_staff_style,
		"unlocked_weapons": unlocked_weapons,
		"unlocked_staff_styles": unlocked_staff_styles,
	}
	var f := FileAccess.open(SAVE_PATH, FileAccess.WRITE)
	if f:
		f.store_string(JSON.stringify(data))
		f.close()


func load_game() -> void:
	if not FileAccess.file_exists(SAVE_PATH):
		return
	var f := FileAccess.open(SAVE_PATH, FileAccess.READ)
	if not f:
		return
	var parsed: Variant = JSON.parse_string(f.get_as_text())
	f.close()
	if not (parsed is Dictionary):
		return
	var d: Dictionary = parsed
	mage_rank = maxi(1, int(d.get("mage_rank", 1)))
	xp = maxi(0, int(d.get("xp", 0)))
	essence = maxi(0, int(d.get("essence", 100)))
	var saved_spell: String = String(d.get("selected_spell", "fire"))
	if is_spell_unlocked(saved_spell):
		selected_spell = saved_spell
	equipped_weapon = String(d.get("equipped_weapon", "staff"))
	equipped_staff_style = String(d.get("equipped_staff_style", "base"))
	var uw: Variant = d.get("unlocked_weapons", ["staff"])
	if uw is Array:
		unlocked_weapons.clear()
		for item in uw:
			unlocked_weapons.append(String(item))
	if not unlocked_weapons.has("staff"):
		unlocked_weapons.append("staff")
	var us: Variant = d.get("unlocked_staff_styles", ["base"])
	if us is Array:
		unlocked_staff_styles.clear()
		for item in us:
			unlocked_staff_styles.append(String(item))
	if not unlocked_staff_styles.has("base"):
		unlocked_staff_styles.append("base")
	player_max_hp = 100.0 + float(mage_rank - 1) * 15.0
	player_max_mana = 100.0 + float(mage_rank - 1) * 12.0
	player_hp = player_max_hp
	player_mana = player_max_mana
