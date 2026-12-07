shader_type spatial;
render_mode unshaded, cull_disabled, blend_add, depth_draw_never;

uniform vec4 rune_color : source_color = vec4(0.30, 0.85, 1.0, 1.0);
uniform float intensity : hint_range(0.5, 8.0) = 3.2;
uniform float spin_speed : hint_range(-5.0, 5.0) = 1.4;
uniform float pulse : hint_range(0.0, 1.0) = 1.0;

void fragment() {
	vec2 uv = UV * 2.0 - 1.0;
	float r = length(uv);
	float angle = atan(uv.y, uv.x);

	float a1 = angle + TIME * spin_speed;
	float a2 = angle - TIME * spin_speed * 1.6;

	// Outer and inner arcane rings
	float outer_ring = smoothstep(0.035, 0.0, abs(r - 0.88));
	float inner_ring = smoothstep(0.028, 0.0, abs(r - 0.56));
	float core_ring = smoothstep(0.022, 0.0, abs(r - 0.24));

	// Segmented glyph ticks
	float ticks = step(0.15, sin(a1 * 12.0)) * smoothstep(0.05, 0.0, abs(r - 0.72));
	// Hexagram geometric lines
	float hex = smoothstep(0.04, 0.0, abs(cos(a2 * 3.0) * 0.28 + 0.52 - r));
	// Subtle core glow
	float glow = exp(-r * 3.8) * 0.55;

	float mask = clamp(outer_ring + inner_ring + core_ring + ticks * 0.85 + hex * 0.75 + glow, 0.0, 1.0);
	mask *= smoothstep(1.0, 0.92, r);

	float breathe = 0.85 + 0.15 * sin(TIME * 5.0);
	ALBEDO = rune_color.rgb * intensity * breathe * pulse;
	ALPHA = mask * rune_color.a * pulse;
}
