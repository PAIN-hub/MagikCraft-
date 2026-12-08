shader_type spatial;
render_mode unshaded, cull_disabled, blend_add, depth_draw_never;

uniform vec4 ring_color : source_color = vec4(1.0, 0.55, 0.20, 1.0);
uniform float progress : hint_range(0.0, 1.0) = 0.25;
uniform float thickness : hint_range(0.02, 0.35) = 0.14;
uniform float intensity : hint_range(1.0, 8.0) = 4.2;

void fragment() {
	vec2 uv = UV * 2.0 - 1.0;
	float r = length(uv);
	float angle = atan(uv.y, uv.x);
	float ripple = sin(angle * 10.0 + TIME * 12.0) * 0.025;
	float edge = abs(r - (progress + ripple));
	float band = smoothstep(thickness, 0.0, edge);
	float fade = (1.0 - progress) * smoothstep(1.0, 0.85, r);
	ALBEDO = ring_color.rgb * intensity;
	ALPHA = band * fade * ring_color.a;
}
