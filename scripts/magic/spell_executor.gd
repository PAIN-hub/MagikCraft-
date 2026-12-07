class_name SpellExecutor
extends Node3D

const MAGIC_CIRCLE_SHADER := preload("res://assets/shaders/magic_circle.gdshader")
const VOID_SHADER := preload("res://assets/shaders/void_singularity.gdshader")

var camera_rig: Node3D


func cast_spell(spell_id: String, origin: Vector3, aim_dir: Vector3, is_supercharged: bool) -> void:
	var data: Dictionary = SpellDatabase.get_spell(spell_id)
	var power_mult: float = GameState.get_magic_power_multiplier() * (1.85 if is_supercharged else 1.0)
	var dmg: float = float(data["damage"]) * power_mult
	var radius: float = float(data["radius"]) * (1.0 + float(GameState.mage_rank - 1) * 0.08) * (1.35 if is_supercharged else 1.0)
	var col: Color = data["color"]
	var target_pos: Vector3 = _find_aim_point(origin, aim_dir, 26.0)

	SfxManager.play_cast(is_supercharged)
	spawn_magic_circle(origin + aim_dir * 0.8, col, 1.3 if is_supercharged else 0.85, 0.9, true, aim_dir)

	match spell_id:
		"fire":
			_launch_projectile(origin, aim_dir, col, 28.0, dmg, radius, is_supercharged, "fire")
		"frost":
			_launch_projectile(origin, aim_dir, col, 32.0, dmg, radius, is_supercharged, "frost")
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
			_launch_projectile(origin, aim_dir, col, 26.0, dmg, radius, is_supercharged, "fire")


func spawn_magic_circle(pos: Vector3, col: Color, radius: float, duration: float, vertical: bool = false, facing_dir: Vector3 = Vector3.FORWARD) -> MeshInstance3D:
	var mi := MeshInstance3D.new()
	var quad := QuadMesh.new()
	quad.size = Vector2(radius * 2.0, radius * 2.0)
	mi.mesh = quad

	var smat := ShaderMaterial.new()
	smat.shader = MAGIC_CIRCLE_SHADER
	smat.set_shader_parameter("rune_color", col)
	smat.set_shader_parameter("intensity", 3.6)
	smat.set_shader_parameter("spin_speed", 1.8)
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


func _launch_projectile(origin: Vector3, dir: Vector3, col: Color, speed: float, dmg: float, radius: float, is_super: bool, kind: String) -> void:
	var orb := MeshInstance3D.new()
	var sphere := SphereMesh.new()
	sphere.radius = 0.55 if is_super else 0.32
	sphere.height = sphere.radius * 2.0
	orb.mesh = sphere

	var mat := StandardMaterial3D.new()
	mat.albedo_color = col
	mat.emission_enabled = true
	mat.emission = col
	mat.emission_energy_multiplier = 4.5
	orb.material_override = mat

	var light := OmniLight3D.new()
	light.light_color = col
	light.light_energy = 3.2
	light.omni_range = 8.0
	orb.add_child(light)

	add_child(orb)
	orb.global_position = origin + dir * 1.1

	var target: Vector3 = _find_aim_point(origin, dir, 34.0)
	var dist: float = orb.global_position.distance_to(target)
	var travel_time: float = clampf(dist / speed, 0.08, 1.2)

	var tw := orb.create_tween()
	tw.tween_property(orb, "global_position", target, travel_time)
	tw.tween_callback(func() -> void:
		_detonate_aoe(target, col, dmg, radius, 16.0 if is_super else 11.0, kind == "frost")
		orb.queue_free()
	)


func _cast_wind_gale(origin: Vector3, dir: Vector3, col: Color, dmg: float, radius: float) -> void:
	for i in 3:
		spawn_magic_circle(origin + dir * (2.5 + float(i) * 3.0), col, 1.4 + float(i) * 0.7, 0.7, true, dir)
	var center: Vector3 = origin + dir * 6.5
	_detonate_aoe(center, col, dmg, radius, 22.0, false)


func _cast_verdant_growth(target: Vector3, col: Color, dmg: float, radius: float) -> void:
	spawn_magic_circle(target + Vector3(0.0, 0.08, 0.0), col, radius * 0.85, 1.6, false)
	GameState.player_hp = minf(GameState.player_max_hp, GameState.player_hp + 15.0)
	GameState.stats_changed.emit()

	var mat := StandardMaterial3D.new()
	mat.albedo_color = col
	mat.emission_enabled = true
	mat.emission = col
	mat.emission_energy_multiplier = 2.6
	for i in 6:
		var ang: float = float(i) * TAU / 6.0
		var spire := MeshInstance3D.new()
		var cone := CylinderMesh.new()
		cone.top_radius = 0.04
		cone.bottom_radius = 0.42
		cone.height = randf_range(2.2, 3.8)
		spire.mesh = cone
		spire.material_override = mat
		add_child(spire)
		spire.global_position = target + Vector3(cos(ang) * 2.2, cone.height * 0.5, sin(ang) * 2.2)
		spire.scale = Vector3(1.0, 0.05, 1.0)
		var tw := spire.create_tween()
		tw.tween_property(spire, "scale", Vector3.ONE, 0.25).set_trans(Tween.TRANS_BACK)
		tw.tween_interval(2.0)
		tw.tween_property(spire, "scale", Vector3(0.1, 0.01, 0.1), 0.4)
		tw.tween_callback(spire.queue_free)

	_detonate_aoe(target, col, dmg, radius, 14.0, false)


func _cast_tornado(target: Vector3, dir: Vector3, col: Color, dmg: float, radius: float) -> void:
	var funnel := Node3D.new()
	add_child(funnel)
	funnel.global_position = target

	var mat := StandardMaterial3D.new()
	mat.albedo_color = Color(col.r, col.g, col.b, 0.55)
	mat.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	mat.emission_enabled = true
	mat.emission = col
	mat.emission_energy_multiplier = 2.4
	for i in 5:
		var ring := MeshInstance3D.new()
		var tor := TorusMesh.new()
		tor.inner_radius = 0.6 + float(i) * 0.45
		tor.outer_radius = 0.8 + float(i) * 0.48
		ring.mesh = tor
		ring.material_override = mat
		ring.position.y = 0.6 + float(i) * 1.15
		funnel.add_child(ring)

	var flat_dir := Vector3(dir.x, 0.0, dir.z).normalized()
	if flat_dir.length_squared() < 0.01:
		flat_dir = Vector3.FORWARD
	var end_pos: Vector3 = target + flat_dir * 14.0
	var tw := funnel.create_tween()
	tw.set_parallel(true)
	tw.tween_property(funnel, "global_position", end_pos, 2.4)
	tw.tween_property(funnel, "rotation:y", TAU * 5.0, 2.4)
	tw.chain().tween_callback(funnel.queue_free)

	for step in 4:
		if not is_inside_tree() or not is_instance_valid(funnel):
			return
		_detonate_aoe(funnel.global_position, col, dmg * 0.35, radius * 0.75, 13.0, false)
		await get_tree().create_timer(0.55).timeout


func _cast_sky_explosion(target: Vector3, col: Color, dmg: float, radius: float, is_super: bool) -> void:
	var ring_count: int = 3 + mini(GameState.mage_rank / 2, 3)
	for i in ring_count:
		var h: float = 2.5 + float(i) * 2.6
		var r: float = radius * (0.45 + float(i) * 0.22)
		spawn_magic_circle(target + Vector3(0.0, h, 0.0), col, r, 1.35, false)

	await get_tree().create_timer(0.75).timeout
	if not is_inside_tree():
		return

	# Sky-to-earth detonation beam
	var beam := MeshInstance3D.new()
	var cyl := CylinderMesh.new()
	cyl.top_radius = radius * 0.35
	cyl.bottom_radius = radius * 0.55
	cyl.height = 18.0
	beam.mesh = cyl
	var bmat := StandardMaterial3D.new()
	bmat.albedo_color = Color(1.0, 0.85, 0.45)
	bmat.emission_enabled = true
	bmat.emission = col
	bmat.emission_energy_multiplier = 7.0
	beam.material_override = bmat
	add_child(beam)
	beam.global_position = target + Vector3(0.0, 9.0, 0.0)
	var tw := beam.create_tween()
	tw.tween_property(beam, "scale", Vector3(1.5, 1.0, 1.5), 0.14)
	tw.tween_property(beam, "scale", Vector3(0.02, 1.0, 0.02), 0.38)
	tw.tween_callback(beam.queue_free)

	SfxManager.play_explosion()
	_detonate_aoe(target, col, dmg, radius, 26.0 if is_super else 20.0, false)
	if camera_rig and camera_rig.has_method("add_trauma"):
		camera_rig.call("add_trauma", 0.85)


func _cast_chrono_rewind(target: Vector3, col: Color, dmg: float, radius: float) -> void:
	spawn_magic_circle(target + Vector3(0.0, 0.12, 0.0), col, radius, 2.2, false)
	for prop in get_tree().get_nodes_in_group("destructible"):
		if prop is DestructibleProp and prop.global_position.distance_to(target) <= radius * 1.4:
			prop.rewind_restore()
	for enemy in get_tree().get_nodes_in_group("enemies"):
		if enemy is Node3D and enemy.global_position.distance_to(target) <= radius:
			if enemy.has_method("apply_stasis"):
				enemy.call("apply_stasis", 3.0)
			if enemy.has_method("take_damage"):
				enemy.call("take_damage", dmg, target)


func _cast_dimension_cleave(origin: Vector3, dir: Vector3, col: Color, dmg: float, radius: float) -> void:
	var slash := MeshInstance3D.new()
	var box := BoxMesh.new()
	box.size = Vector3(radius * 1.1, 0.14, 2.4)
	slash.mesh = box
	var mat := StandardMaterial3D.new()
	mat.albedo_color = col
	mat.emission_enabled = true
	mat.emission = col
	mat.emission_energy_multiplier = 6.5
	slash.material_override = mat
	add_child(slash)
	slash.global_position = origin + dir * 2.0
	var look_t: Vector3 = slash.global_position + dir
	if (look_t - slash.global_position).length_squared() > 0.001:
		slash.look_at(look_t, Vector3.UP)
	slash.rotate_object_local(Vector3.FORWARD, deg_to_rad(18.0))

	var end_pos: Vector3 = origin + dir * 22.0
	var tw := slash.create_tween()
	tw.tween_property(slash, "global_position", end_pos, 0.35)
	tw.tween_callback(slash.queue_free)

	_detonate_aoe(origin + dir * 7.0, col, dmg, radius * 0.75, 18.0, false)
	_detonate_aoe(origin + dir * 14.0, col, dmg, radius * 0.75, 18.0, false)


func _cast_singularity(target: Vector3, col: Color, dmg: float, radius: float) -> void:
	var bh := MeshInstance3D.new()
	var sphere := SphereMesh.new()
	sphere.radius = 1.4
	sphere.height = 2.8
	bh.mesh = sphere
	var smat := ShaderMaterial.new()
	smat.shader = VOID_SHADER
	smat.set_shader_parameter("rim_color", col)
	bh.material_override = smat
	add_child(bh)
	bh.global_position = target + Vector3(0.0, 2.4, 0.0)

	spawn_magic_circle(bh.global_position, col, radius * 0.55, 2.0, false)

	# Pull nearby enemies toward singularity, then implode
	for step in 5:
		if not is_inside_tree() or not is_instance_valid(bh):
			return
		for enemy in get_tree().get_nodes_in_group("enemies"):
			if enemy is CharacterBody3D and enemy.global_position.distance_to(bh.global_position) <= radius:
				var pull: Vector3 = (bh.global_position - enemy.global_position).normalized()
				enemy.velocity += pull * 14.0
		await get_tree().create_timer(0.28).timeout

	if is_instance_valid(bh):
		bh.queue_free()
	SfxManager.play_explosion()
	_detonate_aoe(target, col, dmg, radius, 28.0, false)
	if camera_rig and camera_rig.has_method("add_trauma"):
		camera_rig.call("add_trauma", 0.9)


func _detonate_aoe(center: Vector3, col: Color, dmg: float, radius: float, impulse: float, chill: bool) -> void:
	# Expanding shockwave sphere
	var wave := MeshInstance3D.new()
	var sphere := SphereMesh.new()
	sphere.radius = 0.5
	sphere.height = 1.0
	wave.mesh = sphere
	var mat := StandardMaterial3D.new()
	mat.albedo_color = Color(col.r, col.g, col.b, 0.45)
	mat.transparency = BaseMaterial3D.TRANSPARENCY_ALPHA
	mat.emission_enabled = true
	mat.emission = col
	mat.emission_energy_multiplier = 4.5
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

	# Damage destructibles
	for prop in get_tree().get_nodes_in_group("destructible"):
		if prop is DestructibleProp and prop.global_position.distance_to(center) <= radius:
			prop.apply_magic_damage(dmg, center, impulse)

	# Damage enemies & boss
	for enemy in get_tree().get_nodes_in_group("enemies"):
		if enemy is Node3D and enemy.global_position.distance_to(center) <= radius:
			if enemy.has_method("take_damage"):
				enemy.call("take_damage", dmg, center)
			if chill and enemy.has_method("apply_stasis"):
				enemy.call("apply_stasis", 1.5)
