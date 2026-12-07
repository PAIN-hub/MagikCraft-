shader_type spatial;
render_mode diffuse_toon, specular_toon;

uniform vec4 albedo_color : source_color = vec4(0.35, 0.55, 0.92, 1.0);
uniform vec4 rim_color : source_color = vec4(0.50, 0.90, 1.0, 1.0);
uniform float rim_power : hint_range(1.0, 6.0) = 3.0;
uniform float rim_strength : hint_range(0.0, 2.5) = 0.8;

void fragment() {
	ALBEDO = albedo_color.rgb;
	ROUGHNESS = 0.45;
	float fresnel = pow(1.0 - clamp(dot(normalize(NORMAL), normalize(VIEW)), 0.0, 1.0), rim_power);
	EMISSION = rim_color.rgb * fresnel * rim_strength;
}
