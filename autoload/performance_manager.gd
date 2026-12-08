extends Node

signal quality_changed(preset: String)

# Mobile & Desktop performance profiles (Phase 2 & 8 foundation)
const PROFILES: Dictionary = {
	"low": {
		"label": "Low (30 FPS Battery)",
		"res_scale": 0.65,
		"shadow_dist": 30.0,
		"shadows": false,
		"glow": false,
		"particle_ratio": 0.4,
	},
	"mid": {
		"label": "Medium (Balanced Mobile)",
		"res_scale": 0.85,
		"shadow_dist": 55.0,
		"shadows": true,
		"glow": true,
		"particle_ratio": 0.75,
	},
	"high": {
		"label": "High (60 FPS Flagship)",
		"res_scale": 1.0,
		"shadow_dist": 85.0,
		"shadows": true,
		"glow": true,
		"particle_ratio": 1.0,
	},
}

var current_preset: String = "mid"


func _ready() -> void:
	if DisplayServer.get_name() == "headless":
		return
	var is_mobile: bool = OS.has_feature("mobile") or OS.has_feature("android") or OS.has_feature("ios")
	apply_preset("mid" if is_mobile else "high")


func cycle_preset() -> String:
	var order: Array[String] = ["low", "mid", "high"]
	var idx: int = order.find(current_preset)
	var next_preset: String = order[(idx + 1) % order.size()]
	apply_preset(next_preset)
	return next_preset


func apply_preset(preset: String) -> void:
	if not PROFILES.has(preset):
		preset = "mid"
	current_preset = preset
	var cfg: Dictionary = PROFILES[preset]
	var vp := get_viewport()
	if vp:
		vp.scaling_3d_scale = float(cfg["res_scale"])
	quality_changed.emit(preset)


func get_profile() -> Dictionary:
	return PROFILES.get(current_preset, PROFILES["mid"])
