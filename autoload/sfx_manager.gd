extends Node

# Lightweight procedural SFX synthesizer using AudioStreamGenerator (zero external wav dependencies)
var _player: AudioStreamPlayer
var _gen: AudioStreamGenerator
var _pb: AudioStreamGeneratorPlayback
var _sample_rate: float = 22050.0


func _ready() -> void:
	if DisplayServer.get_name() == "headless":
		return
	_gen = AudioStreamGenerator.new()
	_gen.mix_rate = _sample_rate
	_gen.buffer_length = 0.25
	_player = AudioStreamPlayer.new()
	_player.stream = _gen
	_player.volume_db = -8.0
	add_child(_player)
	_player.play()
	_pb = _player.get_stream_playback() as AudioStreamGeneratorPlayback


func play_tone(freq_start: float, freq_end: float, duration: float = 0.16, noise_mix: float = 0.08) -> void:
	if _pb == null:
		return
	var frames: int = mini(int(duration * _sample_rate), _pb.get_frames_available())
	if frames <= 0:
		return
	var phase: float = 0.0
	for i in frames:
		var t: float = float(i) / float(maxi(frames, 1))
		var freq: float = lerpf(freq_start, freq_end, t)
		var env: float = sin(t * PI) * (1.0 - t * 0.35)
		phase += TAU * freq / _sample_rate
		var wave: float = sin(phase) * (1.0 - noise_mix) + (randf() * 2.0 - 1.0) * noise_mix
		var sample: float = clampf(wave * env * 0.45, -1.0, 1.0)
		_pb.push_frame(Vector2(sample, sample))


func play_melee() -> void:
	play_tone(320.0, 120.0, 0.11, 0.35)


func play_blink() -> void:
	play_tone(880.0, 260.0, 0.14, 0.18)


func play_hand_sign() -> void:
	play_tone(540.0, 780.0, 0.10, 0.04)


func play_cast(is_super: bool = false) -> void:
	if is_super:
		play_tone(180.0, 920.0, 0.24, 0.25)
	else:
		play_tone(420.0, 680.0, 0.15, 0.12)


func play_explosion() -> void:
	play_tone(140.0, 42.0, 0.24, 0.65)


func play_rank_up() -> void:
	play_tone(440.0, 880.0, 0.22, 0.02)
