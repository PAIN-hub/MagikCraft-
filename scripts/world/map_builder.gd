class_name MapBuilder
extends Node3D

const PILLAR_MODEL := preload("res://assets/models/destructible_pillar.glb")
const TOWER_MODEL := preload("res://assets/models/destructible_tower.glb")
const OBELISK_MODEL := preload("res://assets/models/destructible_obelisk.glb")

var _nav_region: NavigationRegion3D
var _map_root: Node3D
var _world_env: WorldEnvironment
var _sun: DirectionalLight3D
var _sky_mat: ProceduralSkyMaterial
var _ambient_pts: GPUParticles3D

# Stored base sky/lighting values so cinematic spell sky-sync restores smoothly
var _base_sky_top: Color = Color(0.18, 0.46, 0.86)
var _base_sky_horizon: Color = Color(0.98, 0.78, 0.54)
var _base_fog_color: Color = Color(0.94, 0.82, 0.66)
var _base_sun_color: Color = Color(1.0, 0.92, 0.76)
var _base_sun_energy: float = 1.55
var _sky_tween: Tween


func _ready() -> void:
	PerformanceManager.quality_changed.connect(_on_quality_changed)


func _on_quality_changed(_preset: String) -> void:
	# Phase 8: Live quality preset application without reloading the active map
	var prof: Dictionary = PerformanceManager.get_profile()
	if is_instance_valid(_sun):
		_sun.shadow_enabled = bool(prof["shadows"])
		_sun.directional_shadow_max_distance = float(prof["shadow_dist"])
	if is_instance_valid(_world_env) and _world_env.environment:
		_world_env.environment.glow_enabled = bool(prof["glow"])
	if is_instance_valid(_ambient_pts):
		_ambient_pts.amount = maxi(14, int(84.0 * float(prof["particle_ratio"])))


func build_map(map_id: String) -> void:
	if is_instance_valid(_nav_region):
		_nav_region.queue_free()
	elif is_instance_valid(_map_root):
		_map_root.queue_free()

	# Recast NavigationRegion3D so enemies pathfind cleanly around pillars & ruins
	_nav_region = NavigationRegion3D.new()
	_nav_region.name = "RecastNavRegion_" + map_id
	var nav_mesh := NavigationMesh.new()
	nav_mesh.cell_size = 0.5
	nav_mesh.cell_height = 0.5
	nav_mesh.agent_radius = 1.0
	nav_mesh.agent_height = 2.0
	nav_mesh.agent_max_slope = 45.0
	nav_mesh.geometry_parsed_geometry_type = NavigationMesh.PARSED_GEOMETRY_STATIC_COLLIDERS
	_nav_region.navigation_mesh = nav_mesh
	add_child(_nav_region)

	_map_root = Node3D.new()
	_map_root.name = "ActiveMap_" + map_id
	_nav_region.add_child(_map_root)

	_setup_lighting_and_environment(map_id)
	_build_arena_terrain(map_id)
	_build_biome_landmarks(map_id)
	_build_ambient_particles(map_id)
	_build_destructible_props(map_id)
	_schedule_async_nav_bake(_nav_region)


func sync_sky_for_spell(spell_color: Color, hold_duration: float = 1.4, darken: float = 0.45) -> void:
	if not is_instance_valid(_sky_mat) or not is_instance_valid(_world_env) or not is_instance_valid(_sun):
		return
	if is_instance_valid(_sky_tween):
		_sky_tween.kill()

	var target_top: Color = spell_color.darkened(0.65 + darken * 0.25)
	var target_horizon: Color = spell_color.lerp(Color.WHITE, 0.15).darkened(darken * 0.35)
	var target_fog: Color = spell_color.darkened(0.35)
	var target_sun: Color = _base_sun_color.lerp(spell_color, 0.65)
	var target_energy: float = maxf(0.45, _base_sun_energy * (1.25 - darken * 0.65))

	_sky_tween = create_tween()
	_sky_tween.set_parallel(true)
	_sky_tween.tween_property(_sky_mat, "sky_top_color", target_top, 0.28)
	_sky_tween.tween_property(_sky_mat, "sky_horizon_color", target_horizon, 0.28)
	_sky_tween.tween_property(_world_env.environment, "fog_light_color", target_fog, 0.28)
	_sky_tween.tween_property(_sun, "light_color", target_sun, 0.28)
	_sky_tween.tween_property(_sun, "light_energy", target_energy, 0.28)
	_sky_tween.tween_property(_world_env.environment, "glow_intensity", 1.15, 0.28)

	_sky_tween.chain().tween_interval(hold_duration)
	_sky_tween.chain().set_parallel(true)
	_sky_tween.tween_property(_sky_mat, "sky_top_color", _base_sky_top, 1.1)
	_sky_tween.tween_property(_sky_mat, "sky_horizon_color", _base_sky_horizon, 1.1)
	_sky_tween.tween_property(_world_env.environment, "fog_light_color", _base_fog_color, 1.1)
	_sky_tween.tween_property(_sun, "light_color", _base_sun_color, 1.1)
	_sky_tween.tween_property(_sun, "light_energy", _base_sun_energy, 1.1)
	_sky_tween.tween_property(_world_env.environment, "glow_intensity", 0.68, 1.1)


func _setup_lighting_and_environment(map_id: String) -> void:
	if is_instance_valid(_world_env):
		_world_env.queue_free()
	if is_instance_valid(_sun):
		_sun.queue_free()

	var prof: Dictionary = PerformanceManager.get_profile()
	_sun = DirectionalLight3D.new()
	_sun.name = "SunLight"
	_sun.shadow_enabled = bool(prof["shadows"])
	_sun.directional_shadow_max_distance = float(prof["shadow_dist"])
	add_child(_sun)

	var env := Environment.new()
	env.background_mode = Environment.BG_SKY
	env.sky = Sky.new()
	_sky_mat = ProceduralSkyMaterial.new()
	env.sky.sky_material = _sky_mat
	env.ambient_light_source = Environment.AMBIENT_SOURCE_SKY
	env.tonemap_mode = Environment.TONE_MAPPER_AGX
	env.glow_enabled = bool(prof["glow"])
	env.glow_intensity = 0.68
	env.glow_bloom = 0.28
	env.fog_enabled = true
	env.fog_density = 0.007

	match map_id:
		"forgotten_forest":
			_sun.rotation_degrees = Vector3(-44.0, -18.0, 0.0)
			_base_sun_color = Color(0.82, 0.98, 0.84)
			_base_sun_energy = 1.32
			_base_sky_top = Color(0.08, 0.22, 0.28)
			_base_sky_horizon = Color(0.32, 0.64, 0.56)
			_sky_mat.ground_bottom_color = Color(0.08, 0.18, 0.12)
			_base_fog_color = Color(0.26, 0.52, 0.44)
			env.fog_density = 0.011
		"volcanic_wasteland":
			_sun.rotation_degrees = Vector3(-32.0, 48.0, 0.0)
			_base_sun_color = Color(1.0, 0.54, 0.26)
			_base_sun_energy = 1.42
			_base_sky_top = Color(0.14, 0.05, 0.06)
			_base_sky_horizon = Color(0.76, 0.26, 0.12)
			_sky_mat.ground_bottom_color = Color(0.10, 0.04, 0.04)
			_base_fog_color = Color(0.56, 0.18, 0.10)
			env.fog_density = 0.012
		"frozen_kingdom":
			_sun.rotation_degrees = Vector3(-38.0, 22.0, 0.0)
			_base_sun_color = Color(0.86, 0.94, 1.0)
			_base_sun_energy = 1.50
			_base_sky_top = Color(0.16, 0.30, 0.56)
			_base_sky_horizon = Color(0.76, 0.88, 0.98)
			_sky_mat.ground_bottom_color = Color(0.55, 0.65, 0.78)
			_base_fog_color = Color(0.78, 0.88, 0.96)
			env.fog_density = 0.009
		"ancient_ruins", "sky_ruins":
			_sun.rotation_degrees = Vector3(-42.0, 28.0, 0.0)
			_base_sun_color = Color(1.0, 0.90, 0.70)
			_base_sun_energy = 1.48
			_base_sky_top = Color(0.12, 0.30, 0.64)
			_base_sky_horizon = Color(0.86, 0.74, 0.54)
			_sky_mat.ground_bottom_color = Color(0.28, 0.24, 0.18)
			_base_fog_color = Color(0.80, 0.72, 0.58)
		"void_dimension", "obsidian_citadel":
			_sun.rotation_degrees = Vector3(-54.0, -40.0, 0.0)
			_base_sun_color = Color(0.95, 0.44, 0.68)
			_base_sun_energy = 1.22
			_base_sky_top = Color(0.06, 0.02, 0.14)
			_base_sky_horizon = Color(0.46, 0.10, 0.34)
			_sky_mat.ground_bottom_color = Color(0.05, 0.02, 0.09)
			_base_fog_color = Color(0.32, 0.08, 0.24)
			env.fog_density = 0.012
		_:
			_sun.rotation_degrees = Vector3(-34.0, -32.0, 0.0)
			_base_sun_color = Color(1.0, 0.92, 0.76)
			_base_sun_energy = 1.58
			_base_sky_top = Color(0.16, 0.44, 0.86)
			_base_sky_horizon = Color(0.98, 0.78, 0.52)
			_sky_mat.ground_bottom_color = Color(0.24, 0.32, 0.24)
			_base_fog_color = Color(0.94, 0.82, 0.66)

	_sun.light_color = _base_sun_color
	_sun.light_energy = _base_sun_energy
	_sky_mat.sky_top_color = _base_sky_top
	_sky_mat.sky_horizon_color = _base_sky_horizon
	env.fog_light_color = _base_fog_color

	_world_env = WorldEnvironment.new()
	_world_env.name = "WorldEnvironment"
	_world_env.environment = env
	add_child(_world_env)


func _build_arena_terrain(map_id: String) -> void:
	var floor_body := StaticBody3D.new()
	floor_body.name = "ArenaFloor"
	floor_body.collision_layer = 1
	_map_root.add_child(floor_body)

	var mesh_inst := MeshInstance3D.new()
	var box := BoxMesh.new()
	box.size = Vector3(76.0, 1.0, 76.0)
	mesh_inst.mesh = box
	var mat := StandardMaterial3D.new()
	match map_id:
		"forgotten_forest":
			mat.albedo_color = Color(0.18, 0.38, 0.20)
			mat.roughness = 0.88
		"volcanic_wasteland":
			mat.albedo_color = Color(0.14, 0.10, 0.10)
			mat.roughness = 0.74
		"frozen_kingdom":
			mat.albedo_color = Color(0.84, 0.90, 0.96)
			mat.roughness = 0.42
		"ancient_ruins", "sky_ruins":
			mat.albedo_color = Color(0.68, 0.62, 0.52)
			mat.roughness = 0.78
		"void_dimension", "obsidian_citadel":
			mat.albedo_color = Color(0.09, 0.07, 0.14)
			mat.roughness = 0.38
			mat.metallic = 0.28
		_:
			mat.albedo_color = Color(0.46, 0.48, 0.52)
			mat.roughness = 0.62
	_apply_procedural_pbr_detail(mat, map_id, 14.0)
	mesh_inst.material_override = mat
	mesh_inst.position = Vector3(0.0, -0.5, 0.0)
	floor_body.add_child(mesh_inst)

	var col := CollisionShape3D.new()
	var shape := BoxShape3D.new()
	shape.size = box.size
	col.shape = shape
	col.position = Vector3(0.0, -0.5, 0.0)
	floor_body.add_child(col)

	# Tiered central stone dais + glowing ley-line ring
	var accent: Color = _map_accent_color(map_id)
	var dais := MeshInstance3D.new()
	var disc := CylinderMesh.new()
	disc.top_radius = 8.4
	disc.bottom_radius = 9.2
	disc.height = 0.24
	dais.mesh = disc
	var pmat := StandardMaterial3D.new()
	pmat.albedo_color = Color(0.24, 0.26, 0.34)
	pmat.roughness = 0.55
	pmat.emission_enabled = true
	pmat.emission = accent
	pmat.emission_energy_multiplier = 0.55
	dais.material_override = pmat
	dais.position = Vector3(0.0, 0.06, 0.0)
	_map_root.add_child(dais)

	# Sculpted surrounding elevation hills / rock ridges with hardware distance culling
	var ridge_mat := StandardMaterial3D.new()
	ridge_mat.albedo_color = mat.albedo_color.darkened(0.22)
	ridge_mat.roughness = 0.85
	_apply_procedural_pbr_detail(ridge_mat, map_id, 4.5)
	for i in 12:
		var ang: float = float(i) * TAU / 12.0
		var mound := MeshInstance3D.new()
		var cone := CylinderMesh.new()
		cone.top_radius = randf_range(3.5, 6.5)
		cone.bottom_radius = randf_range(9.0, 14.0)
		cone.height = randf_range(5.5, 13.0)
		mound.mesh = cone
		mound.material_override = ridge_mat
		mound.visibility_range_end = 135.0
		mound.position = Vector3(cos(ang) * 41.0, cone.height * 0.42, sin(ang) * 41.0)
		_map_root.add_child(mound)

	# Perimeter invisible collision walls
	for i in 4:
		var wall := StaticBody3D.new()
		wall.collision_layer = 1
		var wcol := CollisionShape3D.new()
		var wbox := BoxShape3D.new()
		wbox.size = Vector3(72.0, 9.0, 1.5)
		wcol.shape = wbox
		wall.add_child(wcol)
		var ang: float = float(i) * PI * 0.5
		wall.position = Vector3(sin(ang) * 35.5, 4.5, cos(ang) * 35.5)
		wall.rotation.y = ang
		_map_root.add_child(wall)


func _build_biome_landmarks(map_id: String) -> void:
	if map_id == "frozen_kingdom" and ResourceLoader.exists("res://assets/models/terrain_frozen.glb"):
		var m_packed := load("res://assets/models/terrain_frozen.glb") as PackedScene
		if m_packed:
			var m_inst := m_packed.instantiate() as Node3D
			if m_inst:
				m_inst.position = Vector3(0.0, -1.2, -36.0)
				_map_root.add_child(m_inst)

	if map_id == "forgotten_forest":
		var trunk_mat := StandardMaterial3D.new()
		trunk_mat.albedo_color = Color(0.28, 0.19, 0.12)
		var leaf_mat := StandardMaterial3D.new()
		leaf_mat.albedo_color = Color(0.14, 0.44, 0.22)
		for i in 10:
			var ang: float = float(i) * TAU / 10.0 + 0.25
			var dist: float = 24.0 + float(i % 2) * 5.0
			var tree := Node3D.new()
			tree.position = Vector3(cos(ang) * dist, 0.0, sin(ang) * dist)
			var trunk := MeshInstance3D.new()
			var tc := CylinderMesh.new()
			tc.top_radius = 0.28
			tc.bottom_radius = 0.48
			tc.height = 4.2
			trunk.mesh = tc
			trunk.material_override = trunk_mat
			trunk.visibility_range_end = 110.0
			trunk.position.y = 2.1
			tree.add_child(trunk)
			var crown := MeshInstance3D.new()
			var cc := CylinderMesh.new()
			cc.top_radius = 0.0
			cc.bottom_radius = 2.8
			cc.height = 5.4
			crown.mesh = cc
			crown.material_override = leaf_mat
			crown.visibility_range_end = 110.0
			crown.position.y = 5.6
			tree.add_child(crown)
			_map_root.add_child(tree)
	elif map_id == "volcanic_wasteland":
		var lava_mat := StandardMaterial3D.new()
		lava_mat.albedo_color = Color(1.0, 0.34, 0.08)
		lava_mat.emission_enabled = true
		lava_mat.emission = Color(1.0, 0.32, 0.05)
		lava_mat.emission_energy_multiplier = 4.2
		for i in 4:
			var ang: float = float(i) * PI * 0.5 + 0.4
			var fissure := MeshInstance3D.new()
			var fb := BoxMesh.new()
			fb.size = Vector3(14.0, 0.08, 1.4)
			fissure.mesh = fb
			fissure.material_override = lava_mat
			fissure.position = Vector3(cos(ang) * 18.0, 0.04, sin(ang) * 18.0)
			fissure.rotation.y = ang
			_map_root.add_child(fissure)
	elif map_id in ["void_dimension", "obsidian_citadel", "ancient_ruins"]:
		var crys_mat := StandardMaterial3D.new()
		var c: Color = _map_accent_color(map_id)
		crys_mat.albedo_color = c
		crys_mat.emission_enabled = true
		crys_mat.emission = c
		crys_mat.emission_energy_multiplier = 3.5
		for i in 6:
			var ang: float = float(i) * TAU / 6.0
			var shard := MeshInstance3D.new()
			var sm := CylinderMesh.new()
			sm.top_radius = 0.0
			sm.bottom_radius = 0.85
			sm.height = 4.6
			shard.mesh = sm
			shard.material_override = crys_mat
			shard.visibility_range_end = 120.0
			shard.position = Vector3(cos(ang) * 26.0, 8.5 + float(i % 2) * 2.5, sin(ang) * 26.0)
			shard.rotation_degrees = Vector3(12.0, float(i) * 40.0, 8.0)
			_map_root.add_child(shard)


func _build_ambient_particles(map_id: String) -> void:
	var prof: Dictionary = PerformanceManager.get_profile()
	_ambient_pts = GPUParticles3D.new()
	_ambient_pts.name = "AmbientParticles"
	_ambient_pts.amount = maxi(14, int(84.0 * float(prof["particle_ratio"])))
	_ambient_pts.lifetime = 4.5
	_ambient_pts.position = Vector3(0.0, 8.0, 0.0)

	var pmat := ParticleProcessMaterial.new()
	pmat.emission_shape = ParticleProcessMaterial.EMISSION_SHAPE_BOX
	pmat.emission_box_extents = Vector3(28.0, 6.0, 28.0)
	match map_id:
		"frozen_kingdom":
			pmat.gravity = Vector3(0.6, -2.2, 0.3)
			pmat.color = Color(0.92, 0.97, 1.0, 0.88)
		"volcanic_wasteland":
			pmat.gravity = Vector3(0.2, 1.8, 0.0)
			pmat.color = Color(1.0, 0.42, 0.12, 0.90)
		"forgotten_forest":
			pmat.gravity = Vector3(0.15, 0.25, 0.1)
			pmat.color = Color(0.45, 1.0, 0.56, 0.82)
		"void_dimension", "obsidian_citadel":
			pmat.gravity = Vector3(0.0, 1.4, 0.0)
			pmat.color = Color(0.96, 0.22, 0.58, 0.88)
		_:
			pmat.gravity = Vector3(0.0, 0.40, 0.0)
			pmat.color = Color(0.60, 0.90, 1.0, 0.72)
	_ambient_pts.process_material = pmat

	var draw_mesh := SphereMesh.new()
	draw_mesh.radius = 0.075
	draw_mesh.height = 0.15
	_ambient_pts.draw_pass_1 = draw_mesh
	_map_root.add_child(_ambient_pts)


func _build_destructible_props(map_id: String) -> void:
	var ring_positions: Array[Vector3] = [
		Vector3(-12.0, 0.0, -10.0),
		Vector3(12.0, 0.0, -10.0),
		Vector3(-15.0, 0.0, 4.0),
		Vector3(15.0, 0.0, 4.0),
		Vector3(-9.0, 0.0, 15.0),
		Vector3(9.0, 0.0, 15.0),
		Vector3(0.0, 0.0, -18.0),
		Vector3(-20.0, 0.0, -16.0),
		Vector3(20.0, 0.0, -16.0),
	]
	for idx in ring_positions.size():
		var prop := DestructibleProp.new()
		prop.name = "Destructible_%d" % idx
		_map_root.add_child(prop)
		prop.global_position = ring_positions[idx]
		if map_id in ["arcane_academy", "hamlet"]:
			var scene: PackedScene = TOWER_MODEL if (idx % 3 == 0) else PILLAR_MODEL
			prop.setup(scene, 65.0, Color(0.76, 0.72, 0.66))
		elif map_id == "frozen_kingdom":
			var scene: PackedScene = OBELISK_MODEL if (idx % 2 == 0) else PILLAR_MODEL
			prop.setup(scene, 75.0, Color(0.72, 0.88, 0.98))
		elif map_id == "forgotten_forest":
			var scene: PackedScene = PILLAR_MODEL if (idx % 2 == 0) else TOWER_MODEL
			prop.setup(scene, 70.0, Color(0.42, 0.56, 0.42))
		elif map_id == "volcanic_wasteland":
			prop.setup(OBELISK_MODEL, 80.0, Color(0.32, 0.18, 0.14))
		else:
			prop.setup(OBELISK_MODEL, 85.0, Color(0.28, 0.18, 0.38))


func _map_accent_color(map_id: String) -> Color:
	match map_id:
		"forgotten_forest":
			return Color(0.28, 0.94, 0.52)
		"volcanic_wasteland":
			return Color(1.0, 0.38, 0.10)
		"frozen_kingdom":
			return Color(0.50, 0.92, 1.0)
		"void_dimension", "obsidian_citadel":
			return Color(0.95, 0.18, 0.50)
		_:
			return Color(0.98, 0.82, 0.34)


func _schedule_async_nav_bake(region: NavigationRegion3D) -> void:
	# Defer Recast NavMesh baking to a background thread after the first frames render
	await get_tree().create_timer(0.8).timeout
	if is_instance_valid(region) and region.is_inside_tree():
		region.bake_navigation_mesh(true)


func _apply_procedural_pbr_detail(mat: StandardMaterial3D, map_id: String, uv_scale: float = 12.0) -> void:
	# Fast mobile-safe FastNoiseLite PBR normal relief (64x64 non-seamless avoids mobile CPU stall)
	var noise := FastNoiseLite.new()
	noise.noise_type = FastNoiseLite.TYPE_VALUE_CUBIC
	noise.fractal_type = FastNoiseLite.FRACTAL_RIDGED if map_id in ["volcanic_wasteland", "frozen_kingdom"] else FastNoiseLite.FRACTAL_FBM
	noise.fractal_octaves = 2
	noise.frequency = 0.08
	noise.seed = map_id.hash()

	var norm_tex := NoiseTexture2D.new()
	norm_tex.width = 64
	norm_tex.height = 64
	norm_tex.seamless = false
	norm_tex.as_normal_map = true
	norm_tex.bump_strength = 3.5
	norm_tex.noise = noise

	mat.normal_enabled = true
	mat.normal_texture = norm_tex
	mat.normal_scale = 0.75
	mat.uv1_scale = Vector3(uv_scale, uv_scale, 1.0)
