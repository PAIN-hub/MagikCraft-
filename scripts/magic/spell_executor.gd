class_name SpellExecutor
extends Node3D

const MAGIC_CIRCLE_SHADER := preload("res://assets/shaders/magic_circle.gdshader")
const VOID_SHADER := preload("res://assets/shaders/void_singularity.gdshader")
const SHOCKWAVE_SHADER := preload("res://assets/shaders/shockwave_ring.gdshader")

var camera_rig: Node3D
var map_builder: MapBuilder


func cast_spell(spell_id: String, origin: Vector3, aim_dir: Vector3, is_supercharged: bool) -> void:
	var data: Dictionary = SpellDatabase.get_spell(spell_id)
	var power_mult: float = GameState.get_magic_power_multiplier() * (1.85 if is_supercharged else 1.0)
	var dmg: float = float(data["damage"]) * power_mult
	var radius: float = float(data["radius"]) * (1.0 + float(GameState.mage_rank - 1) * 0.08) * (1.35 if is_supercharged else 1.0)
	var col: Color = data["color"]
	var target_pos: Vector3 = _find_aim_point(origin, aim_dir, 28.0)

	SfxManager.play_spell_sfx(spell_id, is_supercharged)
	spawn_magic_circle(origin + aim_dir * 0.85, col, 1.45 if is_supercharged else 0.90, 0.95, true, aim_dir)

	if map_builder:
		var is_major: bool = is_supercharged or spell_id in ["explosion", "singularity", "time"]
		if is_major:
			var dark: float = 0.82 if spell_id == "singularity" else (0.55 if spell_id == "explosion" else 0.35)
			map_builder.sync_sky_for_spell(col, 1.9 if is_supercharged else 1.3, dark)

	match spell_id:
		"fire":
			_cast_fire(origin, aim_dir, col, dmg, radius, is_supercharged)
		"frost":
			_cast_frost(origin, aim_dir, col, dmg, radius, is_supercharged)
		"wind":
			_cast_wind_gale(origin, aim_dir, col, dmg, radius)
		"growth":
			_cast_verdant_growth(target_pos, col, dmg, radius)
		"tornado":
			_cast_tornado(target_pos, aim_dir, col, dmg, radius)
		"explosion":
			_cast_sky_explosion(target_pos, col, dmg, radius, is_supercharged)
		"time":
			_cast_chrono_rewind(target_pos, col, dmg, radius)
		"cleave":
			_cast_dimension_cleave(origin, aim_dir, col, dmg, radius)
		"singularity":
			_cast_singularity(target_pos, col, dmg, radius)
		_:
			_cast_fire(origin, aim_dir, col, dmg, radius, is_supercharged)


func spawn_magic_circle(pos: Vector3, col: Color, radius: float, duration: float, vertical: bool = false, facing_dir: Vector3 = Vector3.FORWARD) -> MeshInstance3D:
	var mi := MeshInstance3D.new()
	var quad := QuadMesh.new()
	quad.size = Vector2(radius * 2.0, radius * 2.0)
	mi.mesh = quad

	var smat := ShaderMaterial.new()
	smat.shader = MAGIC_CIRCLE_SHADER
	smat.set_shader_parameter("rune_color", col)
	smat.set_shader_parameter("intensity", 3.8)
	smat.set_shader_parameter("spin_speed", 2.0)
	mi.material_override = smat
	add_child(mi)
	mi.global_position = pos
	if vertical:
		var look_target: Vector3 = pos + facing_dir
		if (look_target - pos).length_squared() > 0.001:
			mi.look_at(look_target, Vector3.UP)
	else:
		mi.rotation_degrees.x = -90.0

	mi.scale = Vector3(0.15, 0.15, 0.15)
	var tw := mi.create_tween()
	tw.tween_property(mi, "scale", Vector3.ONE, 0.18).set_trans(Tween.TRANS_BACK)
	tw.tween_interval(maxf(0.1, duration - 0.36))
	tw.tween_property(mi, "scale", Vector3(0.05, 0.05, 0.05), 0.18)
	tw.tween_callback(mi.queue_free)
	return mi


func _spawn_shockwave_ring(pos: Vector3, col: Color, max_radius: float, duration: float = 0.55) -> void:
	var mi := MeshInstance3D.new()
	var quad := QuadMesh.new()
	quad.size = Vector2(max_radius * 2.0, max_radius * 2.0)
	mi.mesh = quad
	var smat := ShaderMaterial.new()
	smat.shader = SHOCKWAVE_SHADER
	smat.set_shader_parameter("ring_color", col)
	smat.set_shader_parameter("progress", 0.05)
	mi.material_override = smat
	add_child(mi)
	mi.global_position = pos + Vector3(0.0, 0.14, 0.0)
	mi.rotation_degrees.x = -90.0
	var tw := mi.create_tween()
	tw.tween_method(func(v: float) -> void: smat.set_shader_parameter("progress", v), 0.05, 1.0, duration)
	tw.tween_callback(mi.queue_free)


func _spawn_burst_particles(pos: Vector3, col: Color, count: int, speed: float, gravity_y: float = -3.0, radius: float = 0.14) -> void:
	var prof: Dictionary = PerformanceManager.get_profile()
	var pts := GPUParticles3D.new()
	pts.one_shot = true
	pts.explosiveness = 0.88
	pts.amount = maxi(10, int(float(count) * float(prof["particle_ratio"])))
	pts.lifetime = 0.95
	var pmat := ParticleProcessMaterial.new()
	pmat.emission_shape = ParticleProcessMaterial.EMISSION_SHAPE_SPHERE
	pmat.emission_sphere_radius = 0.45
	pmat.direction = Vector3(0.0, 1.0, 0.0)
	pmat.spread = 110.0
	pmat.initial_velocity_min = speed * 0.45
	pmat.initial_velocity_max = speed
	pmat.gravity = Vector3(0.0, gravity_y, 0.0)
	pmat.color = col
	pts.process_material = pmat

	var sph := SphereMesh.new()
	sph.radius = radius
	sph.height = radius * 2.0
	var dmat := StandardMaterial3D.new()
	dmat.albedo_color = col
	dmat.emission_enabled = true
	dmat.emission = col
	dmat.emission_energy_multiplier = 3.8
	sph.material = dmat
	pts.draw_pass_1 = sph

	add_child(pts)
	pts.global_position = pos
	pts.emitting = true
	await get_tree().create_timer(1.25).timeout
	if is_instance_valid(pts):
		pts.queue_free()


func _spawn_ground_mark(pos: Vector3, col: Color, radius: float, duration: float = 5.5) -> void:
	var disc := MeshInstance3D.new()
	var cyl := CylinderMesh.new()
	cyl.top_radius = radius
	cyl.bottom_radius = radius * 1.05
	cyl.height = 0.04
	disc.mesh = cyl
	var mat := StandardMaterial3D.new()
	mat.albedo_color = Color(col.r * 0.35, col.g * 0.35, col.b * 0.35, 0.85)
	mat.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	mat.emission_enabled = true
	mat.emission = col
	mat.emission_energy_multiplier = 1.6
	disc.material_override = mat
	add_child(disc)
	disc.global_position = Vector3(pos.x, 0.04, pos.z)
	var tw := disc.create_tween()
	tw.tween_interval(duration * 0.65)
	tw.tween_property(mat, "albedo_color:a", 0.0, duration * 0.35)
	tw.tween_callback(disc.queue_free)


func _find_aim_point(origin: Vector3, dir: Vector3, max_dist: float) -> Vector3:
	var space := get_world_3d().direct_space_state
	var q := PhysicsRayQueryParameters3D.create(origin, origin + dir * max_dist)
	q.collision_mask = 1 | 2 | 4
	var hit: Dictionary = space.intersect_ray(q)
	if not hit.is_empty():
		return Vector3(hit["position"])
	var fallback: Vector3 = origin + dir * minf(max_dist, 16.0)
	fallback.y = maxf(0.15, fallback.y)
	return fallback


func _cast_fire(origin: Vector3, dir: Vector3, col: Color, dmg: float, radius: float, is_super: bool) -> void:
	var orb := MeshInstance3D.new()
	var sphere := SphereMesh.new()
	sphere.radius = 0.62 if is_super else 0.34
	sphere.height = sphere.radius * 2.0
	orb.mesh = sphere
	var mat := StandardMaterial3D.new()
	mat.albedo_color = Color(1.0, 0.85, 0.40)
	mat.emission_enabled = true
	mat.emission = col
	mat.emission_energy_multiplier = 5.5
	orb.material_override = mat

	var light := OmniLight3D.new()
	light.light_color = col
	light.light_energy = 4.0
	light.omni_range = 10.0
	orb.add_child(light)

	var trail := GPUParticles3D.new()
	trail.amount = 28
	trail.lifetime = 0.45
	var tmat := ParticleProcessMaterial.new()
	tmat.gravity = Vector3(0.0, 2.2, 0.0)
	tmat.color = col
	trail.process_material = tmat
	var tmesh := SphereMesh.new()
	tmesh.radius = 0.12
	tmesh.height = 0.24
	trail.draw_pass_1 = tmesh
	orb.add_child(trail)

	add_child(orb)
	orb.global_position = origin + dir * 1.1
	var target: Vector3 = _find_aim_point(origin, dir, 34.0)
	var travel_time: float = clampf(orb.global_position.distance_to(target) / 28.0, 0.08, 1.15)
	var tw := orb.create_tween()
	tw.tween_property(orb, "global_position", target, travel_time)
	tw.tween_callback(func() -> void:
		_spawn_shockwave_ring(target, col, radius * 1.35, 0.5)
		_spawn_burst_particles(target, col, 48, 12.0, -4.0, 0.18)
		_spawn_ground_mark(target, col, radius * 0.72, 6.0)
		_detonate_aoe(target, col, dmg, radius, 18.0 if is_super else 12.0, false)
		orb.queue_free()
	)


func _cast_frost(origin: Vector3, dir: Vector3, col: Color, dmg: float, radius: float, is_super: bool) -> void:
	var lance := MeshInstance3D.new()
	var cone := CylinderMesh.new()
	cone.top_radius = 0.02
	cone.bottom_radius = 0.28 if is_super else 0.18
	cone.height = 1.8
	lance.mesh = cone
	var mat := StandardMaterial3D.new()
	mat.albedo_color = Color(0.85, 0.97, 1.0)
	mat.emission_enabled = true
	mat.emission = col
	mat.emission_energy_multiplier = 4.2
	lance.material_override = mat
	add_child(lance)
	lance.global_position = origin + dir * 1.1
	var target: Vector3 = _find_aim_point(origin, dir, 34.0)
	if (target - lance.global_position).length_squared() > 0.01:
		lance.look_at(target, Vector3.UP)
		lance.rotate_object_local(Vector3.RIGHT, -PI * 0.5)
	var travel_time: float = clampf(lance.global_position.distance_to(target) / 34.0, 0.08, 1.0)
	var tw := lance.create_tween()
	tw.tween_property(lance, "global_position", target, travel_time)
	tw.tween_callback(func() -> void:
		for i in 5:
			var crystal := MeshInstance3D.new()
			var cm := CylinderMesh.new()
			cm.top_radius = 0.0
			cm.bottom_radius = randf_range(0.28, 0.52)
			cm.height = randf_range(1.8, 3.4)
			crystal.mesh = cm
			crystal.material_override = mat
			add_child(crystal)
			var ang: float = float(i) * TAU / 5.0
			crystal.global_position = target + Vector3(cos(ang) * 1.1, cm.height * 0.42, sin(ang) * 1.1)
			crystal.rotation_degrees = Vector3(randf_range(-18, 18), rad_to_deg(ang), randf_range(-18, 18))
			var ctw := crystal.create_tween()
			ctw.tween_interval(2.6)
			ctw.tween_property(crystal, "scale", Vector3(0.05, 0.05, 0.05), 0.35)
			ctw.tween_callback(crystal.queue_free)
		_spawn_shockwave_ring(target, col, radius * 1.2, 0.45)
		_spawn_burst_particles(target, col, 40, 10.0, -2.5, 0.14)
		_spawn_ground_mark(target, col, radius * 0.85, 6.5)
		_detonate_aoe(target, col, dmg, radius, 14.0, true)
		lance.queue_free()
	)


func _cast_wind_gale(origin: Vector3, dir: Vector3, col: Color, dmg: float, radius: float) -> void:
	for i in 3:
		var p: Vector3 = origin + dir * (2.5 + float(i) * 3.2)
		spawn_magic_circle(p, col, 1.5 + float(i) * 0.75, 0.75, true, dir)
		_spawn_shockwave_ring(p, col, 2.2 + float(i) * 1.4, 0.45)
	var center: Vector3 = origin + dir * 7.0
	_spawn_burst_particles(center, col, 44, 15.0, 2.5, 0.12)
	_detonate_aoe(center, col, dmg, radius, 24.0, false)


func _cast_verdant_growth(target: Vector3, col: Color, dmg: float, radius: float) -> void:
	spawn_magic_circle(target + Vector3(0.0, 0.08, 0.0), col, radius * 0.9, 1.8, false)
	_spawn_shockwave_ring(target, col, radius, 0.55)
	_spawn_burst_particles(target + Vector3(0.0, 0.5, 0.0), col, 42, 9.0, 1.8, 0.14)
	GameState.player_hp = minf(GameState.player_max_hp, GameState.player_hp + 18.0)
	GameState.stats_changed.emit()

	var mat := StandardMaterial3D.new()
	mat.albedo_color = col
	mat.emission_enabled = true
	mat.emission = col
	mat.emission_energy_multiplier = 2.8
	for i in 8:
		var ang: float = float(i) * TAU / 8.0
		var root_spire := MeshInstance3D.new()
		var cone := CylinderMesh.new()
		cone.top_radius = 0.04
		cone.bottom_radius = 0.36
		cone.height = randf_range(2.4, 4.2)
		root_spire.mesh = cone
		root_spire.material_override = mat
		add_child(root_spire)
		root_spire.global_position = target + Vector3(cos(ang) * 2.4, cone.height * 0.48, sin(ang) * 2.4)
		root_spire.rotation_degrees = Vector3(randf_range(-16, 16), rad_to_deg(ang), randf_range(-16, 16))
		root_spire.scale = Vector3(1.0, 0.05, 1.0)
		var tw := root_spire.create_tween()
		tw.tween_property(root_spire, "scale", Vector3.ONE, 0.25).set_trans(Tween.TRANS_BACK)
		tw.tween_interval(2.4)
		tw.tween_property(root_spire, "scale", Vector3(0.1, 0.01, 0.1), 0.4)
		tw.tween_callback(root_spire.queue_free)

	_detonate_aoe(target, col, dmg, radius, 15.0, true)


func _cast_tornado(target: Vector3, dir: Vector3, col: Color, dmg: float, radius: float) -> void:
	var funnel := Node3D.new()
	add_child(funnel)
	funnel.global_position = target

	var mat := StandardMaterial3D.new()
	mat.albedo_color = Color(col.r, col.g, col.b, 0.58)
	mat.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	mat.emission_enabled = true
	mat.emission = col
	mat.emission_energy_multiplier = 2.8
	for i in 6:
		var ring := MeshInstance3D.new()
		var tor := TorusMesh.new()
		tor.inner_radius = 0.55 + float(i) * 0.45
		tor.outer_radius = 0.78 + float(i) * 0.48
		ring.mesh = tor
		ring.material_override = mat
		ring.position.y = 0.5 + float(i) * 1.15
		funnel.add_child(ring)

	var flat_dir := Vector3(dir.x, 0.0, dir.z).normalized()
	if flat_dir.length_squared() < 0.01:
		flat_dir = Vector3.FORWARD
	var end_pos: Vector3 = target + flat_dir * 15.0
	var tw := funnel.create_tween()
	tw.set_parallel(true)
	tw.tween_property(funnel, "global_position", end_pos, 2.5)
	tw.tween_property(funnel, "rotation:y", TAU * 6.0, 2.5)
	tw.chain().tween_callback(funnel.queue_free)

	for step in 4:
		if not is_inside_tree() or not is_instance_valid(funnel):
			return
		_spawn_burst_particles(funnel.global_position + Vector3(0.0, 2.0, 0.0), col, 24, 11.0, 3.5, 0.12)
		_detonate_aoe(funnel.global_position, col, dmg * 0.38, radius * 0.80, 15.0, false)
		await get_tree().create_timer(0.55).timeout


func _cast_sky_explosion(target: Vector3, col: Color, dmg: float, radius: float, is_super: bool) -> void:
	var ring_count: int = 4 + mini(GameState.mage_rank / 2, 3)
	for i in ring_count:
		var h: float = 2.4 + float(i) * 2.7
		var r: float = radius * (0.42 + float(i) * 0.24)
		spawn_magic_circle(target + Vector3(0.0, h, 0.0), col, r, 1.5, false)

	await get_tree().create_timer(0.75).timeout
	if not is_inside_tree():
		return

	var beam := MeshInstance3D.new()
	var cyl := CylinderMesh.new()
	cyl.top_radius = radius * 0.38
	cyl.bottom_radius = radius * 0.60
	cyl.height = 24.0
	beam.mesh = cyl
	var bmat := StandardMaterial3D.new()
	bmat.albedo_color = Color(1.0, 0.88, 0.48)
	bmat.emission_enabled = true
	bmat.emission = col
	bmat.emission_energy_multiplier = 7.5
	beam.material_override = bmat
	add_child(beam)
	beam.global_position = target + Vector3(0.0, 12.0, 0.0)
	var tw := beam.create_tween()
	tw.tween_property(beam, "scale", Vector3(1.6, 1.0, 1.6), 0.14)
	tw.tween_property(beam, "scale", Vector3(0.02, 1.0, 0.02), 0.42)
	tw.tween_callback(beam.queue_free)

	SfxManager.play_destruction(true)
	_spawn_shockwave_ring(target, col, radius * 1.65, 0.72)
	_spawn_burst_particles(target + Vector3(0.0, 1.0, 0.0), col, 72, 18.0, -5.0, 0.24)
	_spawn_ground_mark(target, col, radius * 0.95, 8.0)
	_detonate_aoe(target, col, dmg, radius, 28.0 if is_super else 22.0, false)
	if camera_rig and camera_rig.has_method("add_trauma"):
		camera_rig.call("add_trauma", 0.88)


func _cast_chrono_rewind(target: Vector3, col: Color, dmg: float, radius: float) -> void:
	spawn_magic_circle(target + Vector3(0.0, 0.14, 0.0), col, radius, 2.4, false)
	_spawn_shockwave_ring(target, col, radius * 1.35, 0.85)
	_spawn_burst_particles(target + Vector3(0.0, 1.5, 0.0), col, 40, 6.0, 0.2, 0.14)

	for prop in get_tree().get_nodes_in_group("destructible"):
		if prop is DestructibleProp and prop.global_position.distance_to(target) <= radius * 1.45:
			prop.rewind_restore()
	for enemy in get_tree().get_nodes_in_group("enemies"):
		if enemy is Node3D and enemy.global_position.distance_to(target) <= radius:
			if enemy.has_method("apply_stasis"):
				enemy.call("apply_stasis", 3.5)
			if enemy.has_method("take_damage"):
				enemy.call("take_damage", dmg, target)

	Engine.time_scale = 0.38
	await get_tree().create_timer(0.45, true, false, true).timeout
	Engine.time_scale = 1.0


func _cast_dimension_cleave(origin: Vector3, dir: Vector3, col: Color, dmg: float, radius: float) -> void:
	var slash := MeshInstance3D.new()
	var box := BoxMesh.new()
	box.size = Vector3(radius * 1.2, 0.16, 2.6)
	slash.mesh = box
	var mat := StandardMaterial3D.new()
	mat.albedo_color = col
	mat.emission_enabled = true
	mat.emission = col
	mat.emission_energy_multiplier = 7.0
	slash.material_override = mat
	add_child(slash)
	slash.global_position = origin + dir * 2.0
	var look_t: Vector3 = slash.global_position + dir
	if (look_t - slash.global_position).length_squared() > 0.001:
		slash.look_at(look_t, Vector3.UP)
	slash.rotate_object_local(Vector3.FORWARD, deg_to_rad(18.0))

	var scar := MeshInstance3D.new()
	var sb := BoxMesh.new()
	sb.size = Vector3(0.42, 0.06, 16.0)
	scar.mesh = sb
	scar.material_override = mat
	add_child(scar)
	scar.global_position = Vector3(origin.x + dir.x * 9.0, 0.05, origin.z + dir.z * 9.0)
	var flat_look := Vector3(scar.global_position.x + dir.x, 0.05, scar.global_position.z + dir.z)
	if (flat_look - scar.global_position).length_squared() > 0.001:
		scar.look_at(flat_look, Vector3.UP)
	var stw := scar.create_tween()
	stw.tween_interval(3.2)
	stw.tween_property(scar, "scale", Vector3(0.05, 1.0, 1.0), 0.5)
	stw.tween_callback(scar.queue_free)

	var end_pos: Vector3 = origin + dir * 24.0
	var tw := slash.create_tween()
	tw.tween_property(slash, "global_position", end_pos, 0.34)
	tw.tween_callback(slash.queue_free)

	_spawn_burst_particles(origin + dir * 8.0, col, 36, 14.0, -2.0, 0.12)
	_detonate_aoe(origin + dir * 7.5, col, dmg, radius * 0.80, 19.0, false)
	_detonate_aoe(origin + dir * 15.0, col, dmg, radius * 0.80, 19.0, false)


func _cast_singularity(target: Vector3, col: Color, dmg: float, radius: float) -> void:
	var bh := MeshInstance3D.new()
	var sphere := SphereMesh.new()
	sphere.radius = 1.55
	sphere.height = 3.1
	bh.mesh = sphere
	var smat := ShaderMaterial.new()
	smat.shader = VOID_SHADER
	smat.set_shader_parameter("rim_color", col)
	bh.material_override = smat
	add_child(bh)
	bh.global_position = target + Vector3(0.0, 2.5, 0.0)

	spawn_magic_circle(bh.global_position, col, radius * 0.62, 2.1, false)
	_spawn_burst_particles(bh.global_position, col, 52, 8.0, 0.0, 0.16)

	for step in 5:
		if not is_inside_tree() or not is_instance_valid(bh):
			return
		for enemy in get_tree().get_nodes_in_group("enemies"):
			if enemy is CharacterBody3D and enemy.global_position.distance_to(bh.global_position) <= radius:
				var pull: Vector3 = (bh.global_position - enemy.global_position).normalized()
				enemy.velocity += pull * 15.0
		await get_tree().create_timer(0.28).timeout

	if is_instance_valid(bh):
		bh.queue_free()
	SfxManager.play_destruction(true)
	_spawn_shockwave_ring(target, col, radius * 1.5, 0.65)
	_spawn_burst_particles(target + Vector3(0.0, 1.5, 0.0), col, 64, 17.0, -2.0, 0.20)
	_detonate_aoe(target, col, dmg, radius, 30.0, false)
	if camera_rig and camera_rig.has_method("add_trauma"):
		camera_rig.call("add_trauma", 0.92)


func _detonate_aoe(center: Vector3, col: Color, dmg: float, radius: float, impulse: float, chill: bool) -> void:
	var wave := MeshInstance3D.new()
	var sphere := SphereMesh.new()
	sphere.radius = 0.5
	sphere.height = 1.0
	wave.mesh = sphere
	var mat := StandardMaterial3D.new()
	mat.albedo_color = Color(col.r, col.g, col.b, 0.42)
	mat.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	mat.emission_enabled = true
	mat.emission = col
	mat.emission_energy_multiplier = 4.6
	wave.material_override = mat
	add_child(wave)
	wave.global_position = center

	var end_scale: float = maxf(1.5, radius * 1.4)
	var tw := wave.create_tween()
	tw.tween_property(wave, "scale", Vector3(end_scale, end_scale, end_scale), 0.24).set_trans(Tween.TRANS_QUAD)
	tw.tween_property(mat, "albedo_color:a", 0.0, 0.16)
	tw.tween_callback(wave.queue_free)

	if camera_rig and camera_rig.has_method("add_trauma"):
		camera_rig.call("add_trauma", clampf(radius * 0.055, 0.15, 0.65))

	for prop in get_tree().get_nodes_in_group("destructible"):
		if prop is DestructibleProp and prop.global_position.distance_to(center) <= radius:
			prop.apply_magic_damage(dmg, center, impulse)

	for enemy in get_tree().get_nodes_in_group("enemies"):
		if enemy is Node3D and enemy.global_position.distance_to(center) <= radius:
			if enemy.has_method("take_damage"):
				enemy.call("take_damage", dmg, center)
			if chill and enemy.has_method("apply_stasis"):
				enemy.call("apply_stasis", 1.8)
