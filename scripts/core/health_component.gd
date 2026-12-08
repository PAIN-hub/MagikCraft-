class_name HealthComponent
extends Node

signal health_changed(current: float, maximum: float)
signal damaged(amount: float, source_pos: Vector3)
signal died

@export var max_hp: float = 100.0
var hp: float = 100.0


func setup(maximum_hp: float) -> void:
	max_hp = maxf(1.0, maximum_hp)
	hp = max_hp
	health_changed.emit(hp, max_hp)


func apply_damage(amount: float, source_pos: Vector3 = Vector3.ZERO) -> void:
	if hp <= 0.0 or amount <= 0.0:
		return
	hp = maxf(0.0, hp - amount)
	health_changed.emit(hp, max_hp)
	damaged.emit(amount, source_pos)
	if hp <= 0.0:
		died.emit()


func heal(amount: float) -> void:
	if amount <= 0.0:
		return
	hp = minf(max_hp, hp + amount)
	health_changed.emit(hp, max_hp)


func ratio() -> float:
	return clampf(hp / maxf(1.0, max_hp), 0.0, 1.0)
