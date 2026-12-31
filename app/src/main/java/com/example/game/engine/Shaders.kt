package com.example.game.engine

import android.opengl.GLES20
import android.util.Log

object GlShaderCompiler {
    fun linkProgram(vertexSource: String, fragmentSource: String): Int {
        val vs = compile(GLES20.GL_VERTEX_SHADER, vertexSource)
        val fs = compile(GLES20.GL_FRAGMENT_SHADER, fragmentSource)
        val program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, vs)
        GLES20.glAttachShader(program, fs)
        GLES20.glLinkProgram(program)
        val status = IntArray(1)
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e("Shaders", "Link error: ${GLES20.glGetProgramInfoLog(program)}")
        }
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)
        return program
    }

    private fun compile(type: Int, src: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, src)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e("Shaders", "Compile error ($type): ${GLES20.glGetShaderInfoLog(shader)}")
        }
        return shader
    }
}

/**
 * Custom GLSL PBR-inspired shading program supporting:
 * - Sun/Moon directional diffuse + hemisphere ambient
 * - GGX-style clearcoat specular + Fresnel rim (metallic car paint & glossy eyes)
 * - Subsurface Scattering (SSS) wrap lighting (human skin)
 * - Wetness/Rain reflection darkening & puddle ripples
 * - Emissive glow (headlights, tail lights, neon signboards, lit windows, nitro)
 * - Exponential atmospheric fog
 */
class PbrSurfaceProgram {
    val id: Int
    val aPos: Int
    val aNormal: Int
    val aUv: Int

    val uMvp: Int
    val uModel: Int
    val uCameraPos: Int
    val uLightDir: Int
    val uLightColor: Int
    val uSkyColor: Int
    val uGroundColor: Int
    val uFogColor: Int
    val uFogDensity: Int

    val uBaseColor: Int
    val uEmissive: Int
    val uShininess: Int
    val uSpecularStrength: Int
    val uClearcoat: Int
    val uSssWrap: Int
    val uWetness: Int
    val uTime: Int
    val uUseTexture: Int
    val uTexture: Int
    val uWindowGrid: Int
    val uNightAmount: Int
    val uHeadlightPos: Int
    val uHeadlightDir: Int
    val uHeadlightPower: Int
    val uHeadlightRange: Int

    init {
        id = GlShaderCompiler.linkProgram(VERTEX_SRC, FRAGMENT_SRC)
        aPos = GLES20.glGetAttribLocation(id, "aPos")
        aNormal = GLES20.glGetAttribLocation(id, "aNormal")
        aUv = GLES20.glGetAttribLocation(id, "aUv")

        uMvp = GLES20.glGetUniformLocation(id, "uMvp")
        uModel = GLES20.glGetUniformLocation(id, "uModel")
        uCameraPos = GLES20.glGetUniformLocation(id, "uCameraPos")
        uLightDir = GLES20.glGetUniformLocation(id, "uLightDir")
        uLightColor = GLES20.glGetUniformLocation(id, "uLightColor")
        uSkyColor = GLES20.glGetUniformLocation(id, "uSkyColor")
        uGroundColor = GLES20.glGetUniformLocation(id, "uGroundColor")
        uFogColor = GLES20.glGetUniformLocation(id, "uFogColor")
        uFogDensity = GLES20.glGetUniformLocation(id, "uFogDensity")

        uBaseColor = GLES20.glGetUniformLocation(id, "uBaseColor")
        uEmissive = GLES20.glGetUniformLocation(id, "uEmissive")
        uShininess = GLES20.glGetUniformLocation(id, "uShininess")
        uSpecularStrength = GLES20.glGetUniformLocation(id, "uSpecularStrength")
        uClearcoat = GLES20.glGetUniformLocation(id, "uClearcoat")
        uSssWrap = GLES20.glGetUniformLocation(id, "uSssWrap")
        uWetness = GLES20.glGetUniformLocation(id, "uWetness")
        uTime = GLES20.glGetUniformLocation(id, "uTime")
        uUseTexture = GLES20.glGetUniformLocation(id, "uUseTexture")
        uTexture = GLES20.glGetUniformLocation(id, "uTexture")
        uWindowGrid = GLES20.glGetUniformLocation(id, "uWindowGrid")
        uNightAmount = GLES20.glGetUniformLocation(id, "uNightAmount")
        uHeadlightPos = GLES20.glGetUniformLocation(id, "uHeadlightPos")
        uHeadlightDir = GLES20.glGetUniformLocation(id, "uHeadlightDir")
        uHeadlightPower = GLES20.glGetUniformLocation(id, "uHeadlightPower")
        uHeadlightRange = GLES20.glGetUniformLocation(id, "uHeadlightRange")
    }

    fun setMaterial(
        r: Float,
        g: Float,
        b: Float,
        a: Float = 1f,
        spec: Float = 0.25f,
        shine: Float = 32f,
        clearcoat: Float = 0f,
        sssWrap: Float = 0f,
        er: Float = 0f,
        eg: Float = 0f,
        eb: Float = 0f,
        useTex: Float = 0f,
        windowGrid: Float = 0f,
    ) {
        GLES20.glUniform4f(uBaseColor, r, g, b, a)
        GLES20.glUniform3f(uEmissive, er, eg, eb)
        GLES20.glUniform1f(uSpecularStrength, spec)
        GLES20.glUniform1f(uShininess, shine)
        GLES20.glUniform1f(uClearcoat, clearcoat)
        GLES20.glUniform1f(uSssWrap, sssWrap)
        GLES20.glUniform1f(uUseTexture, useTex)
        GLES20.glUniform1f(uWindowGrid, windowGrid)
    }

    fun setColorHex(
        colorHex: Int,
        alpha: Float = 1f,
        spec: Float = 0.25f,
        shine: Float = 32f,
        clearcoat: Float = 0f,
        sssWrap: Float = 0f,
        er: Float = 0f,
        eg: Float = 0f,
        eb: Float = 0f,
        windowGrid: Float = 0f,
    ) {
        val r = ((colorHex shr 16) and 0xFF) / 255f
        val g = ((colorHex shr 8) and 0xFF) / 255f
        val b = (colorHex and 0xFF) / 255f
        setMaterial(r, g, b, alpha, spec, shine, clearcoat, sssWrap, er, eg, eb, 0f, windowGrid)
    }

    companion object {
        private const val VERTEX_SRC = """
            attribute vec3 aPos;
            attribute vec3 aNormal;
            attribute vec2 aUv;

            uniform mat4 uMvp;
            uniform mat4 uModel;

            varying vec3 vWorldPos;
            varying vec3 vWorldNormal;
            varying vec2 vUv;

            void main() {
                vec4 worldPos = uModel * vec4(aPos, 1.0);
                vWorldPos = worldPos.xyz;
                vWorldNormal = normalize(mat3(uModel) * aNormal);
                vUv = aUv;
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """

        private const val FRAGMENT_SRC = """
            precision mediump float;

            varying vec3 vWorldPos;
            varying vec3 vWorldNormal;
            varying vec2 vUv;

            uniform vec3 uCameraPos;
            uniform vec3 uLightDir;
            uniform vec3 uLightColor;
            uniform vec3 uSkyColor;
            uniform vec3 uGroundColor;
            uniform vec3 uFogColor;
            uniform float uFogDensity;

            uniform vec4 uBaseColor;
            uniform vec3 uEmissive;
            uniform float uShininess;
            uniform float uSpecularStrength;
            uniform float uClearcoat;
            uniform float uSssWrap;
            uniform float uWetness;
            uniform float uTime;
            uniform float uUseTexture;
            uniform sampler2D uTexture;
            uniform float uWindowGrid;
            uniform float uNightAmount;
            uniform vec3 uHeadlightPos;
            uniform vec3 uHeadlightDir;
            uniform float uHeadlightPower;
            uniform float uHeadlightRange;

            float hash(vec2 p) {
                return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453);
            }

            void main() {
                vec3 N = normalize(vWorldNormal);
                vec3 V = normalize(uCameraPos - vWorldPos);
                vec3 L = normalize(uLightDir);
                vec3 H = normalize(L + V);

                vec4 texSample = texture2D(uTexture, vUv);
                vec3 albedo = mix(uBaseColor.rgb, texSample.rgb, uUseTexture);
                float alpha = uBaseColor.a;

                vec3 extraEmissive = uEmissive;
                float specMul = uSpecularStrength;
                float coatMul = uClearcoat;

                // Procedural glass building facade windows with reflective sky & warm night interiors
                if (uWindowGrid > 0.5) {
                    vec2 cell = fract(vUv);
                    vec2 id = floor(vUv);
                    float frameX = step(0.14, cell.x) * step(cell.x, 0.86);
                    float frameY = step(0.18, cell.y) * step(cell.y, 0.84);
                    float isGlass = frameX * frameY;
                    float rnd = hash(id);
                    float lit = step(0.32, rnd) * uNightAmount;
                    vec3 skyRefl = mix(uGroundColor * 0.4, uSkyColor * 1.15, max(0.0, V.y * 0.5 + 0.5));
                    vec3 warmRoom = mix(vec3(1.0, 0.78, 0.42), vec3(0.55, 0.82, 1.0), step(0.75, rnd));
                    vec3 glassColor = mix(skyRefl * 0.7 + vec3(0.06, 0.11, 0.18), warmRoom * 0.9, lit * 0.6);
                    albedo = mix(albedo * 0.92, glassColor, isGlass * 0.82);
                    extraEmissive += warmRoom * lit * isGlass * 0.75;
                    specMul = mix(specMul, 0.95, isGlass);
                    coatMul = mix(coatMul, 0.75, isGlass);
                }

                // Asphalt wetness puddles & animated rain ripples on horizontal surfaces
                float isFlat = smoothstep(0.85, 0.98, N.y);
                float puddle = 0.0;
                if (isFlat > 0.1 && uWetness > 0.05) {
                    float n = sin(vWorldPos.x * 0.23) * cos(vWorldPos.z * 0.29) + 0.5 * sin((vWorldPos.x + vWorldPos.z) * 0.41);
                    puddle = smoothstep(0.18, 0.78, n * 0.5 + 0.5) * uWetness * isFlat;
                    albedo *= (1.0 - puddle * 0.36);
                    float ripple = sin(length(fract(vWorldPos.xz * 0.85) - 0.5) * 42.0 - uTime * 9.0) * 0.06 * puddle;
                    N = normalize(N + vec3(ripple, 0.0, ripple));
                    specMul = mix(specMul, 0.92, puddle * 0.85);
                    coatMul = max(coatMul, puddle * 0.65);
                }

                // Hemisphere ambient
                float hemi = N.y * 0.5 + 0.5;
                vec3 ambient = mix(uGroundColor, uSkyColor, hemi) * albedo * 0.56;

                // Diffuse with Subsurface Scattering (SSS) wrap for human skin
                float rawNdotL = dot(N, L);
                float diff = max(0.0, (rawNdotL + uSssWrap) / (1.0 + uSssWrap));
                vec3 sssTint = vec3(1.0, 0.42, 0.28) * max(0.0, 1.0 - abs(rawNdotL)) * uSssWrap * 0.42;
                vec3 diffuse = (albedo * diff + sssTint * albedo) * uLightColor;

                // Primary specular highlight
                float ndoth = max(0.0, dot(N, H));
                float spec = pow(ndoth, max(4.0, uShininess)) * specMul;
                vec3 specular = uLightColor * spec;

                // Clearcoat metallic Fresnel reflection (car paint, eyes, glass, wet puddles)
                float fresnel = pow(1.0 - max(0.0, dot(N, V)), 3.2);
                vec3 reflSky = mix(uGroundColor * 0.35, uSkyColor * 1.25, max(0.0, N.y * 0.5 + 0.5));
                vec3 clearcoatCol = (reflSky * fresnel * 0.78 + uLightColor * pow(ndoth, 96.0) * 0.9) * coatMul;

                // Real-time vehicle headlight spotlight cone illuminating roads, signs & pedestrians
                vec3 headContrib = vec3(0.0);
                if (uHeadlightPower > 0.01) {
                    vec3 toFrag = vWorldPos - uHeadlightPos;
                    float hDist = length(toFrag);
                    vec3 hDirNorm = toFrag / max(hDist, 0.001);
                    float spot = smoothstep(0.68, 0.92, dot(hDirNorm, normalize(uHeadlightDir)));
                    float atten = clamp(1.0 - hDist / max(uHeadlightRange, 1.0), 0.0, 1.0);
                    float hDiff = max(0.25, dot(N, -hDirNorm));
                    headContrib = vec3(1.0, 0.95, 0.80) * albedo * spot * atten * atten * hDiff * uHeadlightPower;
                }

                vec3 color = ambient + diffuse + specular + clearcoatCol + extraEmissive + headContrib;

                // Distance exponential atmospheric fog
                float dist = length(uCameraPos - vWorldPos);
                float fogFactor = clamp(1.0 - exp(-pow(dist * uFogDensity, 1.4)), 0.0, 1.0);
                color = mix(color, uFogColor, fogFactor);

                // Subtle filmic shoulder compression
                color = color / (color + vec3(0.45)) * 1.38;

                gl_FragColor = vec4(clamp(color, 0.0, 1.0), alpha);
            }
        """
    }
}

/**
 * 24-hour dynamic sky dome shader with sunrise golden hour, midday zenith,
 * orange sunset horizon, deep night starfield, glowing sun disc & moon.
 */
class SkyDomeProgram {
    val id: Int
    val aPos: Int
    val uMvp: Int
    val uSunDir: Int
    val uZenithColor: Int
    val uHorizonColor: Int
    val uGroundColor: Int
    val uSunColor: Int
    val uStarStrength: Int
    val uCloudFactor: Int
    val uTime: Int

    init {
        id = GlShaderCompiler.linkProgram(VERTEX_SRC, FRAGMENT_SRC)
        aPos = GLES20.glGetAttribLocation(id, "aPos")
        uMvp = GLES20.glGetUniformLocation(id, "uMvp")
        uSunDir = GLES20.glGetUniformLocation(id, "uSunDir")
        uZenithColor = GLES20.glGetUniformLocation(id, "uZenithColor")
        uHorizonColor = GLES20.glGetUniformLocation(id, "uHorizonColor")
        uGroundColor = GLES20.glGetUniformLocation(id, "uGroundColor")
        uSunColor = GLES20.glGetUniformLocation(id, "uSunColor")
        uStarStrength = GLES20.glGetUniformLocation(id, "uStarStrength")
        uCloudFactor = GLES20.glGetUniformLocation(id, "uCloudFactor")
        uTime = GLES20.glGetUniformLocation(id, "uTime")
    }

    companion object {
        private const val VERTEX_SRC = """
            attribute vec3 aPos;
            uniform mat4 uMvp;
            varying vec3 vDir;
            void main() {
                vDir = normalize(aPos);
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """

        private const val FRAGMENT_SRC = """
            precision mediump float;
            varying vec3 vDir;
            uniform vec3 uSunDir;
            uniform vec3 uZenithColor;
            uniform vec3 uHorizonColor;
            uniform vec3 uGroundColor;
            uniform vec3 uSunColor;
            uniform float uStarStrength;
            uniform float uCloudFactor;
            uniform float uTime;

            float hash(vec2 p) {
                return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453123);
            }

            void main() {
                vec3 d = normalize(vDir);
                float h = clamp(d.y, 0.0, 1.0);
                vec3 sky = mix(uHorizonColor, uZenithColor, pow(h, 0.55));
                if (d.y < 0.0) {
                    sky = mix(uHorizonColor, uGroundColor, clamp(-d.y * 4.0, 0.0, 1.0));
                }

                // Soft drifting procedural cloud bands
                if (d.y > 0.02) {
                    vec2 uv = d.xz / (d.y + 0.25) * 1.4 + vec2(uTime * 0.012, uTime * 0.005);
                    float c = sin(uv.x * 2.1 + sin(uv.y * 1.7)) * cos(uv.y * 2.4 - uv.x * 0.8);
                    float cloud = smoothstep(0.15 - uCloudFactor * 0.45, 0.78, c * 0.5 + 0.5) * uCloudFactor;
                    vec3 cloudCol = mix(uHorizonColor * 0.82, uSunColor * 0.72 + vec3(0.28), 0.35);
                    sky = mix(sky, cloudCol, cloud * smoothstep(0.02, 0.28, d.y) * 0.75);
                }

                // Sun glow and disc
                float sunDot = max(0.0, dot(d, normalize(uSunDir)));
                float sunGlow = pow(sunDot, 24.0) * 0.55 * (1.0 - uCloudFactor * 0.65);
                float sunDisc = smoothstep(0.9965, 0.9988, sunDot) * (1.0 - uCloudFactor * 0.8);
                sky += uSunColor * (sunGlow + sunDisc * 1.8);

                // Night moon
                float moonDot = max(0.0, dot(d, normalize(-uSunDir)));
                float moonDisc = smoothstep(0.997, 0.999, moonDot) * uStarStrength;
                sky += vec3(0.84, 0.90, 1.0) * (moonDisc * 1.2 + pow(moonDot, 48.0) * 0.25 * uStarStrength);

                // Night starfield twinkle
                if (uStarStrength > 0.05 && d.y > 0.08) {
                    vec2 sUv = floor(vec2(atan(d.z, d.x) * 40.0, d.y * 90.0));
                    float st = hash(sUv);
                    float star = step(0.994, st) * (0.65 + 0.35 * sin(uTime * 3.0 + st * 90.0));
                    sky += vec3(0.9, 0.95, 1.0) * star * uStarStrength * (1.0 - uCloudFactor * 0.85) * smoothstep(0.08, 0.32, d.y);
                }

                gl_FragColor = vec4(clamp(sky, 0.0, 1.0), 1.0);
            }
        """
    }
}
