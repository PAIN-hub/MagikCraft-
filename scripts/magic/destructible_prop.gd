class_name DestructibleProp
extends StaticBody3D

signal destroyed(prop: DestructibleProp)

@export var max_hp: float = 65.0
@export var debris_color: Color = Color(0.60, 0.58, 0.65)
@export var debris_count: int = 10
@export var max_debris_lifetime: float = 12.0

var hp: float = 65.0
var is_destroyed: bool = false
var _visual_node: Node3D
var _collider: CollisionShape3D
var _debris_nodes: Array[RigidBody3D] = []


func setup(model_scene: PackedScene, prop_hp: float, tint: Color) -> void:
	max_hp = prop_hp
	hp = prop_hp
	debris_color = tint
	add_to_group("destructible")
	collision_layer = 2
	collision_mask = 1

	var inst := model_scene.instantiate() as Node3D
	if inst:
		_visual_node = inst
		add_child(_visual_node)

	_collider = CollisionShape3D.new()
	var box := BoxShape3D.new()
	box.size = Vector3(1.8, 3.8, 1.8)
	_collider.shape = box
	_collider.position = Vector3(0.0, 1.9, 0.0)
	add_child(_collider)


func apply_magic_damage(amount: float, impulse_origin: Vector3, impulse_strength: float = 12.0) -> void:
	if is_destroyed:
		return
	hp -= amount
	SfxManager.play_destruction(false)
	if _visual_node:
		var tw := create_tween()
		tw.tween_property(_visual_node, "scale", Vector3(1.10, 0.90, 1.10), 0.05)
		tw.tween_property(_visual_node, "scale", Vector3.ONE, 0.08)
	if hp <= 0.0:
		shatter(impulse_origin, impulse_strength)


func shatter(impulse_origin: Vector3, impulse_strength: float) -> void:
	if is_destroyed:
		return
	is_destroyed = true
	if _visual_node:
		_visual_node.visible = false
	if _collider:
		_collider.set_deferred("disabled", true)

	SfxManager.play_destruction(true)
	_spawn_dust_burst()
	_spawn_debris(impulse_origin, impulse_strength)
	GameState.add_xp_and_essence(14, 12)
	destroyed.emit(self)


func _spawn_dust_burst() -> void:
	var prof: Dictionary = PerformanceManager.get_profile()
	var pts := GPUParticles3D.new()
	pts.one_shot = true
	pts.explosiveness = 0.92
	pts.amount = maxi(8, int(24.0 * float(prof["particle_ratio"])))
	pts.lifetime = 1.1
	var pmat := ParticleProcessMaterial.new()
	pmat.emission_shape = ParticleProcessMaterial.EMISSION_SHAPE_SPHERE
	pmat.emission_sphere_radius = 1.1
	pmat.direction = Vector3(0.0, 1.0, 0.0)
	pmat.spread = 75.0
	pmat.initial_velocity_min = 2.5
	pmat.initial_velocity_max = 6.5
	pmat.gravity = Vector3(0.0, -4.5, 0.0)
	pmat.color = Color(debris_color.r, debris_color.g, debris_color.b, 0.78)
	pts.process_material = pmat

	var mesh := SphereMesh.new()
	mesh.radius = 0.22
	mesh.height = 0.44
	pts.draw_pass_1 = mesh
	get_parent().add_child(pts)
	pts.global_position = global_position + Vector3(0.0, 1.6, 0.0)
	pts.emitting = true
	await get_tree().create_timer(1.4).timeout
	if is_instance_valid(pts):
		pts.queue_free()


func _spawn_debris(origin: Vector3, strength: float) -> void:
	_clear_debris()
	var prof: Dictionary = PerformanceManager.get_profile()
	var count: int = maxi(4, int(float(debris_count) * float(prof["particle_ratio"])))
	var mat := StandardMaterial3D.new()
	mat.albedo_color = debris_color
	mat.roughness = 0.65
	for i in count:
		var chunk := RigidBody3D.new()
		chunk.mass = 1.4
		chunk.collision_layer = 8
		chunk.collision_mask = 1
		var mi := MeshInstance3D.new()
		var mesh := BoxMesh.new()
		var s: float = randf_range(0.32, 0.68)
		mesh.size = Vector3(s, s * randf_range(0.7, 1.4), s)
		mi.mesh = mesh
		mi.material_override = mat
		chunk.add_child(mi)

		var cs := CollisionShape3D.new()
		var shape := BoxShape3D.new()
		shape.size = mesh.size
		cs.shape = shape
		chunk.add_child(cs)

		get_parent().add_child(chunk)
		var offset := Vector3(randf_range(-0.8, 0.8), randf_range(0.4, 3.2), randf_range(-0.8, 0.8))
		chunk.global_position = global_position + offset
		var dir: Vector3 = (chunk.global_position - origin).normalized()
		if dir.length_squared() < 0.01:
			dir = Vector3.UP
		dir.y = maxf(dir.y, 0.45)
		chunk.apply_central_impulse(dir.normalized() * strength * randf_range(0.8, 1.4))
		chunk.apply_torque_impulse(Vector3(randf_range(-4, 4), randf_range(-4, 4), randf_range(-4, 4)))
		_debris_nodes.append(chunk)

	_schedule_debris_cleanup()


func _schedule_debris_cleanup() -> void:
	await get_tree().create_timer(max_debris_lifetime).timeout
	if is_inside_tree() and is_destroyed:
		_clear_debris()


func rewind_restore() -> void:
	if not is_destroyed:
		return
	for chunk in _debris_nodes:
		if is_instance_valid(chunk):
			chunk.freeze = true
			var tw := chunk.create_tween()
			tw.tween_property(chunk, "global_position", global_position + Vector3(0.0, 1.5, 0.0), 0.55)
			tw.tween_callback(chunk.queue_free)
	_debris_nodes.clear()

	await get_tree().create_timer(0.55).timeout
	if not is_inside_tree():
		return
	is_destroyed = false
	hp = max_hp
	if _visual_node:
		_visual_node.visible = true
		_visual_node.scale = Vector3(0.2, 0.2, 0.2)
		var tw2 := create_tween()
		tw2.tween_property(_visual_node, "scale", Vector3.ONE, 0.35).set_trans(Tween.TRANS_BACK)
	if _collider:
		_collider.set_deferred("disabled", false)


func _clear_debris() -> void:
	for chunk in _debris_nodes:
		if is_instance_valid(chunk):
			chunk.queue_free()
	_debris_nodes.clear()
