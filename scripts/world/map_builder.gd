class_name MapBuilder
extends Node3D

const PILLAR_MODEL := preload("res://assets/models/destructible_pillar.glb")
const TOWER_MODEL := preload("res://assets/models/destructible_tower.glb")
const OBELISK_MODEL := preload("res://assets/models/destructible_obelisk.glb")

var _map_root: Node3D
var _world_env: WorldEnvironment
var _sun: DirectionalLight3D


func build_map(map_id: String) -> void:
	if is_instance_valid(_map_root):
		_map_root.queue_free()
	_map_root = Node3D.new()
	_map_root.name = "ActiveMap_" + map_id
	add_child(_map_root)

	_setup_lighting_and_environment(map_id)
	_build_arena_floor(map_id)
	_build_destructible_props(map_id)


func _setup_lighting_and_environment(map_id: String) -> void:
	if is_instance_valid(_world_env):
		_world_env.queue_free()
	if is_instance_valid(_sun):
		_sun.queue_free()

	_sun = DirectionalLight3D.new()
	_sun.name = "SunLight"
	_sun.shadow_enabled = true
	_sun.directional_shadow_max_distance = 75.0
	add_child(_sun)

	var env := Environment.new()
	env.background_mode = Environment.BG_SKY
	env.sky = Sky.new()
	var sky_mat := ProceduralSkyMaterial.new()
	env.sky.sky_material = sky_mat
	env.ambient_light_source = Environment.AMBIENT_SOURCE_SKY
	env.tonemap_mode = Environment.TONE_MAPPER_AGX
	env.glow_enabled = true
	env.glow_intensity = 0.65
	env.glow_bloom = 0.25
	env.fog_enabled = true
	env.fog_density = 0.006

	if map_id == "sky_ruins":
		_sun.rotation_degrees = Vector3(-42.0, 28.0, 0.0)
		_sun.light_color = Color(0.84, 0.94, 1.0)
		_sun.light_energy = 1.45
		sky_mat.sky_top_color = Color(0.10, 0.26, 0.62)
		sky_mat.sky_horizon_color = Color(0.45, 0.78, 0.98)
		sky_mat.ground_bottom_color = Color(0.14, 0.22, 0.42)
		env.fog_light_color = Color(0.48, 0.76, 0.96)
	elif map_id == "obsidian_citadel":
		_sun.rotation_degrees = Vector3(-54.0, -40.0, 0.0)
		_sun.light_color = Color(1.0, 0.56, 0.48)
		_sun.light_energy = 1.25
		sky_mat.sky_top_color = Color(0.08, 0.03, 0.14)
		sky_mat.sky_horizon_color = Color(0.46, 0.12, 0.26)
		sky_mat.ground_bottom_color = Color(0.06, 0.03, 0.09)
		env.fog_light_color = Color(0.36, 0.10, 0.22)
		env.fog_density = 0.011
	else:
		# Sunlit Arcane Hamlet (golden hour stylized anime meadow)
		_sun.rotation_degrees = Vector3(-36.0, -32.0, 0.0)
		_sun.light_color = Color(1.0, 0.92, 0.76)
		_sun.light_energy = 1.55
		sky_mat.sky_top_color = Color(0.18, 0.46, 0.86)
		sky_mat.sky_horizon_color = Color(0.98, 0.78, 0.54)
		sky_mat.ground_bottom_color = Color(0.24, 0.34, 0.22)
		env.fog_light_color = Color(0.94, 0.82, 0.66)

	_world_env = WorldEnvironment.new()
	_world_env.name = "WorldEnvironment"
	_world_env.environment = env
	add_child(_world_env)


func _build_arena_floor(map_id: String) -> void:
	var floor_body := StaticBody3D.new()
	floor_body.name = "ArenaFloor"
	floor_body.collision_layer = 1
	_map_root.add_child(floor_body)

	var mesh_inst := MeshInstance3D.new()
	var box := BoxMesh.new()
	box.size = Vector3(68.0, 1.0, 68.0)
	mesh_inst.mesh = box
	var mat := StandardMaterial3D.new()
	if map_id == "sky_ruins":
		mat.albedo_color = Color(0.76, 0.80, 0.88)
		mat.roughness = 0.55
	elif map_id == "obsidian_citadel":
		mat.albedo_color = Color(0.11, 0.09, 0.15)
		mat.roughness = 0.40
		mat.metallic = 0.25
	else:
		mat.albedo_color = Color(0.26, 0.54, 0.30)
		mat.roughness = 0.82
	mesh_inst.material_override = mat
	mesh_inst.position = Vector3(0.0, -0.5, 0.0)
	floor_body.add_child(mesh_inst)

	var col := CollisionShape3D.new()
	var shape := BoxShape3D.new()
	shape.size = box.size
	col.shape = shape
	col.position = Vector3(0.0, -0.5, 0.0)
	floor_body.add_child(col)

	# Central glowing ley-line plaza ring
	var plaza := MeshInstance3D.new()
	var disc := CylinderMesh.new()
	disc.top_radius = 7.5
	disc.bottom_radius = 7.8
	disc.height = 0.12
	plaza.mesh = disc
	var pmat := StandardMaterial3D.new()
	var accent: Color = Color(0.30, 0.84, 1.0)
	if map_id == "obsidian_citadel":
		accent = Color(0.95, 0.18, 0.45)
	elif map_id == "hamlet":
		accent = Color(0.96, 0.80, 0.32)
	pmat.albedo_color = Color(0.22, 0.24, 0.32)
	pmat.emission_enabled = true
	pmat.emission = accent
	pmat.emission_energy_multiplier = 0.65
	plaza.material_override = pmat
	plaza.position = Vector3(0.0, 0.02, 0.0)
	_map_root.add_child(plaza)

	# Perimeter boundary walls (invisible physics + glowing corner beacons)
	for i in 4:
		var wall := StaticBody3D.new()
		wall.collision_layer = 1
		var wcol := CollisionShape3D.new()
		var wbox := BoxShape3D.new()
		wbox.size = Vector3(68.0, 8.0, 1.5)
		wcol.shape = wbox
		wall.add_child(wcol)
		var ang: float = float(i) * PI * 0.5
		wall.position = Vector3(sin(ang) * 33.5, 4.0, cos(ang) * 33.5)
		wall.rotation.y = ang
		_map_root.add_child(wall)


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
		if map_id == "hamlet":
			var scene: PackedScene = TOWER_MODEL if (idx % 3 == 0) else PILLAR_MODEL
			prop.setup(scene, 65.0, Color(0.76, 0.72, 0.66))
		elif map_id == "sky_ruins":
			var scene: PackedScene = OBELISK_MODEL if (idx % 2 == 0) else PILLAR_MODEL
			prop.setup(scene, 75.0, Color(0.60, 0.72, 0.92))
		else:
			prop.setup(OBELISK_MODEL, 85.0, Color(0.24, 0.16, 0.34))
