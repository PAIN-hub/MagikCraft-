extends Node

# Phase 5 & 7 Audio: Multi-layered procedural fantasy SFX, destruction & combat audio synthesizer
var _player: AudioStreamPlayer
var _gen: AudioStreamGenerator
var _pb: AudioStreamGeneratorPlayback
var _sample_rate: float = 22050.0
var muted: bool = false


func _ready() -> void:
	if DisplayServer.get_name() == "headless":
		return
	_gen = AudioStreamGenerator.new()
	_gen.mix_rate = _sample_rate
	_gen.buffer_length = 0.45
	_player = AudioStreamPlayer.new()
	_player.stream = _gen
	_player.volume_db = -6.0
	add_child(_player)
	_player.play()
	_pb = _player.get_stream_playback() as AudioStreamGeneratorPlayback


func toggle_mute() -> bool:
	muted = not muted
	if _player:
		_player.volume_db = -80.0 if muted else -6.0
	return muted


func play_tone(freq_start: float, freq_end: float, duration: float = 0.16, noise_mix: float = 0.08) -> void:
	if muted or _pb == null:
		return
	var frames: int = mini(int(duration * _sample_rate), _pb.get_frames_available())
	if frames <= 0:
		return
	var phase: float = 0.0
	for i in frames:
		var t: float = float(i) / float(maxi(frames, 1))
		var freq: float = lerpf(freq_start, freq_end, t)
		var env: float = sin(t * PI) * (1.0 - t * 0.30)
		phase += TAU * freq / _sample_rate
		var wave: float = sin(phase) * (1.0 - noise_mix) + (randf() * 2.0 - 1.0) * noise_mix
		var sample: float = clampf(wave * env * 0.48, -1.0, 1.0)
		_pb.push_frame(Vector2(sample, sample))


func play_destruction(heavy: bool = true) -> void:
	if muted or _pb == null:
		return
	var dur: float = 0.36 if heavy else 0.24
	var frames: int = mini(int(dur * _sample_rate), _pb.get_frames_available())
	if frames <= 0:
		return
	var phase_sub: float = 0.0
	var phase_mid: float = 0.0
	var lp_noise: float = 0.0
	for i in frames:
		var t: float = float(i) / float(maxi(frames, 1))
		phase_sub += TAU * lerpf(110.0, 32.0, t) / _sample_rate
		var sub: float = sin(phase_sub) * exp(-t * 5.2) * 0.65
		phase_mid += TAU * lerpf(420.0, 140.0, t) / _sample_rate
		var crack: float = sin(phase_mid) * exp(-t * 14.0) * 0.40
		var raw_n: float = randf() * 2.0 - 1.0
		lp_noise = lerpf(lp_noise, raw_n, 0.28)
		var gravel_env: float = sin(t * PI) * (0.55 + 0.45 * sin(t * 42.0))
		var rubble: float = (lp_noise * 0.65 + raw_n * 0.35) * gravel_env * 0.55
		var s: float = clampf(sub + crack + rubble, -0.95, 0.95)
		_pb.push_frame(Vector2(s, s))


func play_spell_sfx(spell_id: String, is_super: bool = false) -> void:
	match spell_id:
		"fire":
			play_tone(240.0 if is_super else 300.0, 95.0, 0.26, 0.48)
		"frost":
			play_tone(1280.0, 620.0, 0.22, 0.14)
		"wind", "tornado":
			play_tone(260.0, 580.0, 0.28, 0.62)
		"growth":
			play_tone(290.0, 660.0, 0.24, 0.08)
		"explosion":
			play_destruction(true)
		"time":
			play_tone(780.0, 180.0, 0.32, 0.06)
		"cleave":
			play_tone(1420.0, 220.0, 0.18, 0.26)
		"singularity":
			play_tone(160.0, 42.0, 0.34, 0.32)
		_:
			play_cast(is_super)


func play_footstep() -> void:
	play_tone(135.0, 75.0, 0.045, 0.62)


func play_hit_impact() -> void:
	play_tone(280.0, 95.0, 0.08, 0.38)


func play_lock_on() -> void:
	play_tone(740.0, 1080.0, 0.09, 0.03)


func play_boss_roar() -> void:
	play_tone(150.0, 48.0, 0.42, 0.42)


func play_melee() -> void:
	play_tone(340.0, 125.0, 0.11, 0.35)


func play_blink() -> void:
	play_tone(920.0, 280.0, 0.14, 0.18)


func play_hand_sign() -> void:
	play_tone(520.0, 820.0, 0.12, 0.04)


func play_cast(is_super: bool = false) -> void:
	if is_super:
		play_tone(180.0, 920.0, 0.24, 0.25)
	else:
		play_tone(420.0, 680.0, 0.15, 0.12)


func play_explosion() -> void:
	play_destruction(true)


func play_rank_up() -> void:
	play_tone(440.0, 880.0, 0.24, 0.02)
