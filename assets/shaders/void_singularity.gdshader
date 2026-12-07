shader_type spatial;
render_mode unshaded, cull_disabled;

uniform vec4 rim_color : source_color = vec4(0.66, 0.28, 1.0, 1.0);
uniform vec4 core_color : source_color = vec4(0.02, 0.01, 0.05, 1.0);
uniform float emission_boost : hint_range(1.0, 8.0) = 4.2;

void fragment() {
	float ndotv = clamp(dot(normalize(NORMAL), normalize(VIEW)), 0.0, 1.0);
	float fresnel = pow(1.0 - ndotv, 2.4);
	float swirl = 0.5 + 0.5 * sin(UV.x * 24.0 + TIME * 6.0 + UV.y * 12.0);
	vec3 col = mix(core_color.rgb, rim_color.rgb * emission_boost * (0.75 + 0.45 * swirl), fresnel);
	ALBEDO = col;
}
