package com.example.game.gl

import android.opengl.GLES30
import android.util.Log

/**
 * OpenGL ES 3.0 shaders crafted for Small Magic's sunlit painted meadow aesthetic:
 *  - SkyDome: Warm cerulean zenith -> sunlit horizon cream + sun halo + painted drifting clouds
 *  - Terrain: Vertex-colored painterly meadow with warm sun, sky fill, and lavender distance mist
 *  - LitObject: Stylized cel-warmth blocks, cottages, windmill, abbey, rival wizard, and staff
 *  - ArcaneFx: Luminous spell orbs, jagged lightning, runic magic circles, cleave arcs, and particles
 */
object GlShaders {
    private const val TAG = "GlShaders"

    const val SKY_VERT = """#version 300 es
layout(location = 0) in vec3 aPos;
uniform mat4 uViewProjNoTrans;
out vec3 vDir;
void main() {
    vDir = aPos;
    vec4 clip = uViewProjNoTrans * vec4(aPos, 1.0);
    gl_Position = clip.xyww;
}
"""

    const val SKY_FRAG = """#version 300 es
precision mediump float;
in vec3 vDir;
uniform float uTime;
uniform vec3 uSunDir;
uniform float uTimeStasis;
uniform vec3 uDramaTint;
uniform float uDramaMix;
out vec4 fragColor;

float hash(vec2 p) {
    return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453123);
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash(i);
    float b = hash(i + vec2(1.0, 0.0));
    float c = hash(i + vec2(0.0, 1.0));
    float d = hash(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

void main() {
    vec3 dir = normalize(vDir);
    float h = clamp(dir.y, -0.1, 1.0);

    // Painterly cerulean zenith blending into warm sunlit cream horizon
    vec3 zenith = vec3(0.32, 0.58, 0.87);
    vec3 midSky = vec3(0.57, 0.77, 0.92);
    vec3 horizon = vec3(0.93, 0.92, 0.84);
    vec3 sky = mix(horizon, midSky, smoothstep(0.0, 0.34, h));
    sky = mix(sky, zenith, smoothstep(0.28, 0.85, h));

    // Sun glow and soft sunlit disk
    vec3 sun = normalize(uSunDir);
    float sunDot = max(dot(dir, sun), 0.0);
    sky += vec3(1.0, 0.89, 0.66) * pow(sunDot, 8.0) * 0.28;
    sky += vec3(1.0, 0.97, 0.86) * smoothstep(0.9965, 0.9992, sunDot) * 0.95;

    // Gentle sunlit painterly clouds in upper hemisphere
    if (dir.y > 0.04) {
        vec2 uv = dir.xz / (dir.y + 0.24) * 1.45 + vec2(uTime * 0.015, uTime * 0.006);
        float c = noise(uv) * 0.62 + noise(uv * 2.1 + 3.7) * 0.38;
        float cloudMask = smoothstep(0.56, 0.78, c) * smoothstep(0.04, 0.24, dir.y);
        vec3 cloudCol = mix(vec3(0.96, 0.95, 0.92), vec3(1.0, 0.96, 0.87), pow(sunDot, 3.0));
        sky = mix(sky, cloudCol, cloudMask * 0.68);
    }

    // Golden-hour tint shift during Time spell stasis
    if (uTimeStasis > 0.01) {
        vec3 stasisTint = vec3(0.98, 0.88, 0.60);
        sky = mix(sky, sky * stasisTint * 1.08, uTimeStasis * 0.45);
    }

    // Dramatic sky atmosphere shift during Cinematic Spell Casts
    if (uDramaMix > 0.01) {
        vec3 dramatic = mix(sky * uDramaTint, uDramaTint * 0.65, 0.42);
        sky = mix(sky, dramatic, clamp(uDramaMix, 0.0, 0.82));
    }

    fragColor = vec4(sky, 1.0);
}
"""

    const val TERRAIN_VERT = """#version 300 es
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNormal;
layout(location = 2) in vec3 aColor;
uniform mat4 uViewProj;
out vec3 vWorldPos;
out vec3 vNormal;
out vec3 vColor;
void main() {
    vWorldPos = aPos;
    vNormal = aNormal;
    vColor = aColor;
    gl_Position = uViewProj * vec4(aPos, 1.0);
}
"""

    const val TERRAIN_FRAG = """#version 300 es
precision mediump float;
in vec3 vWorldPos;
in vec3 vNormal;
in vec3 vColor;
uniform vec3 uSunDir;
uniform vec3 uCameraPos;
uniform float uTimeStasis;
uniform vec3 uDramaTint;
uniform float uDramaMix;
out vec4 fragColor;

void main() {
    vec3 n = normalize(vNormal);
    vec3 sun = normalize(uSunDir);

    // Warm painterly key + cool sky bounce fill
    float ndl = max(dot(n, sun), 0.0);
    // Soft brushstroke shading step
    float lit = mix(ndl, smoothstep(0.08, 0.72, ndl), 0.42);
    vec3 ambient = mix(vec3(0.36, 0.43, 0.49), vec3(0.52, 0.56, 0.48), n.y * 0.5 + 0.5);
    vec3 color = vColor * (ambient * 0.78 + vec3(1.06, 0.99, 0.86) * lit * 0.78);

    // Subtle procedural grass brushstroke texture variation
    float brush = sin(vWorldPos.x * 2.4 + vWorldPos.z * 1.7) * 0.025 +
                  cos(vWorldPos.x * 5.1 - vWorldPos.z * 4.3) * 0.018;
    color += brush;

    // Pale sunlit lavender-cream atmospheric haze
    float dist = length(vWorldPos - uCameraPos);
    float fog = clamp((dist - 24.0) / 56.0, 0.0, 0.86);
    vec3 fogColor = vec3(0.82, 0.87, 0.91);
    color = mix(color, fogColor, fog * fog);

    if (uTimeStasis > 0.01) {
        color = mix(color, color * vec3(1.08, 0.98, 0.74), uTimeStasis * 0.35);
    }

    if (uDramaMix > 0.01) {
        color = mix(color, color * uDramaTint, clamp(uDramaMix * 0.55, 0.0, 0.55));
    }

    fragColor = vec4(color, 1.0);
}
"""

    const val LIT_VERT = """#version 300 es
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNormal;
uniform mat4 uModel;
uniform mat4 uViewProj;
out vec3 vWorldPos;
out vec3 vNormal;
void main() {
    vec4 wp = uModel * vec4(aPos, 1.0);
    vWorldPos = wp.xyz;
    vNormal = mat3(uModel) * aNormal;
    gl_Position = uViewProj * wp;
}
"""

    const val LIT_FRAG = """#version 300 es
precision mediump float;
in vec3 vWorldPos;
in vec3 vNormal;
uniform vec4 uColor;
uniform vec3 uSunDir;
uniform vec3 uCameraPos;
uniform float uFogScale;
uniform float uEmissive;
out vec4 fragColor;

void main() {
    vec3 n = normalize(vNormal);
    vec3 sun = normalize(uSunDir);
    float ndl = max(dot(n, sun), 0.0);
    float cel = mix(ndl, smoothstep(0.05, 0.65, ndl), 0.48);

    vec3 hemi = mix(vec3(0.35, 0.38, 0.44), vec3(0.62, 0.66, 0.70), n.y * 0.5 + 0.5);
    vec3 base = uColor.rgb * (hemi * 0.68 + vec3(1.05, 0.98, 0.86) * cel * 0.82);

    // Subtle sunlit rim light for readability
    vec3 viewDir = normalize(uCameraPos - vWorldPos);
    float rim = pow(1.0 - max(dot(n, viewDir), 0.0), 3.0);
    base += uColor.rgb * rim * 0.16;

    // Mix toward pure emissive glow when ignited or enchanted
    vec3 color = mix(base, uColor.rgb * 1.25, uEmissive);

    if (uFogScale > 0.001) {
        float dist = length(vWorldPos - uCameraPos);
        float fog = clamp((dist - 24.0) / 56.0, 0.0, 0.88) * uFogScale;
        vec3 fogColor = vec3(0.82, 0.87, 0.91);
        color = mix(color, fogColor, fog * fog);
    }

    fragColor = vec4(color, uColor.a);
}
"""

    const val FX_VERT = """#version 300 es
layout(location = 0) in vec3 aPos;
layout(location = 1) in vec3 aNormal;
uniform mat4 uModel;
uniform mat4 uViewProj;
out vec3 vNormal;
out vec3 vLocalPos;
void main() {
    vNormal = aNormal;
    vLocalPos = aPos;
    gl_Position = uViewProj * (uModel * vec4(aPos, 1.0));
}
"""

    const val FX_FRAG = """#version 300 es
precision mediump float;
in vec3 vNormal;
in vec3 vLocalPos;
uniform vec4 uColor;
uniform float uPulse;
out vec4 fragColor;

void main() {
    float core = 0.85 + 0.25 * uPulse;
    vec3 rgb = uColor.rgb * core;
    fragColor = vec4(rgb, uColor.a);
}
"""

    fun compileProgram(vertSrc: String, fragSrc: String): Int {
        val vs = compileShader(GLES30.GL_VERTEX_SHADER, vertSrc)
        val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, fragSrc)
        val program = GLES30.glCreateProgram()
        GLES30.glAttachShader(program, vs)
        GLES30.glAttachShader(program, fs)
        GLES30.glLinkProgram(program)
        val status = IntArray(1)
        GLES30.glGetProgramiv(program, GLES30.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e(TAG, "Program link failed: ${GLES30.glGetProgramInfoLog(program)}")
        }
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
        return program
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, src)
        GLES30.glCompileShader(shader)
        val status = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e(TAG, "Shader compile error: ${GLES30.glGetShaderInfoLog(shader)}")
        }
        return shader
    }
}
