package com.example.engine.render

import android.opengl.GLES30
import android.util.Log

class ShaderProgram(vertexSource: String, fragmentSource: String) {
    val programId: Int

    init {
        val vShader = compileShader(GLES30.GL_VERTEX_SHADER, vertexSource)
        val fShader = compileShader(GLES30.GL_FRAGMENT_SHADER, fragmentSource)
        programId = GLES30.glCreateProgram()
        GLES30.glAttachShader(programId, vShader)
        GLES30.glAttachShader(programId, fShader)
        GLES30.glLinkProgram(programId)

        val status = IntArray(1)
        GLES30.glGetProgramiv(programId, GLES30.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES30.glGetProgramInfoLog(programId)
            Log.e("ShaderProgram", "Link failed: $log")
        }
        GLES30.glDeleteShader(vShader)
        GLES30.glDeleteShader(fShader)
    }

    fun use() {
        GLES30.glUseProgram(programId)
    }

    fun uniformLocation(name: String): Int = GLES30.glGetUniformLocation(programId, name)

    fun release() {
        GLES30.glDeleteProgram(programId)
    }

    private fun compileShader(type: Int, src: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, src)
        GLES30.glCompileShader(shader)
        val status = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES30.glGetShaderInfoLog(shader)
            Log.e("ShaderProgram", "Shader compile error ($type): $log")
        }
        return shader
    }

    companion object {
        const val TERRAIN_VERT = """#version 300 es
            layout(location = 0) in vec3 aPos;
            layout(location = 1) in vec2 aLocalUv;
            layout(location = 2) in vec2 aTileOrigin;
            layout(location = 3) in vec3 aNormal;
            layout(location = 4) in float aAo;
            layout(location = 5) in float aEmissive;

            uniform mat4 uViewProj;
            uniform vec3 uChunkOffset;
            uniform vec3 uCameraPos;

            out vec2 vLocalUv;
            out vec2 vTileOrigin;
            out vec3 vNormal;
            out float vAo;
            out float vEmissive;
            out float vDist;
            out vec3 vWorldPos;

            void main() {
                vec3 worldPos = aPos + uChunkOffset;
                vWorldPos = worldPos;
                vLocalUv = aLocalUv;
                vTileOrigin = aTileOrigin;
                vNormal = aNormal;
                vAo = aAo;
                vEmissive = aEmissive;
                vDist = length(worldPos - uCameraPos);
                gl_Position = uViewProj * vec4(worldPos, 1.0);
            }
        """

        const val TERRAIN_FRAG = """#version 300 es
            precision mediump float;

            in vec2 vLocalUv;
            in vec2 vTileOrigin;
            in vec3 vNormal;
            in float vAo;
            in float vEmissive;
            in float vDist;
            in vec3 vWorldPos;

            uniform sampler2D uAtlas;
            uniform vec3 uSunDir;
            uniform vec3 uSunColor;
            uniform vec3 uAmbientColor;
            uniform vec3 uFogColor;
            uniform float uFogDensity;
            uniform float uTime;
            uniform float uIsTranslucent;

            out vec4 fragColor;

            void main() {
                vec2 localFrac = fract(vLocalUv);
                if (uIsTranslucent > 0.5) {
                    localFrac = fract(vLocalUv + vec2(sin(uTime * 1.4 + vWorldPos.z * 0.5) * 0.03, uTime * 0.04));
                }
                vec2 atlasUv = vTileOrigin + (0.002 + localFrac * 0.996) * 0.0625;
                vec4 tex = texture(uAtlas, atlasUv);
                if (tex.a < 0.05) discard;

                float ndotl = max(dot(normalize(vNormal), normalize(uSunDir)), 0.0);
                // Directional face bias gives unmistakable 3D voxel readability even at dusk/night
                float faceBias = 0.85;
                if (vNormal.y > 0.5) faceBias = 1.0;
                else if (vNormal.y < -0.5) faceBias = 0.62;
                else if (abs(vNormal.x) > 0.5) faceBias = 0.80;
                else faceBias = 0.88;

                vec3 lit = tex.rgb * (uAmbientColor + uSunColor * ndotl * 0.82) * faceBias * vAo;
                lit += tex.rgb * vEmissive * 0.85;

                // Exponential squared atmospheric fog
                float fogFactor = 1.0 - exp(-pow(vDist * uFogDensity, 2.0));
                fogFactor = clamp(fogFactor, 0.0, 1.0);
                vec3 finalRgb = mix(lit, uFogColor, fogFactor);

                float finalAlpha = tex.a;
                if (uIsTranslucent > 0.5) {
                    finalAlpha = mix(tex.a, 0.92, fogFactor * 0.5);
                }
                fragColor = vec4(finalRgb, finalAlpha);
            }
        """

        const val SKY_VERT = """#version 300 es
            layout(location = 0) in vec2 aQuad;
            uniform mat4 uInvViewProj;
            out vec3 vRayDir;

            void main() {
                vec4 farPoint = uInvViewProj * vec4(aQuad, 1.0, 1.0);
                vec4 nearPoint = uInvViewProj * vec4(aQuad, -1.0, 1.0);
                vRayDir = normalize((farPoint.xyz / farPoint.w) - (nearPoint.xyz / nearPoint.w));
                gl_Position = vec4(aQuad, 0.9999, 1.0);
            }
        """

        const val SKY_FRAG = """#version 300 es
            precision mediump float;

            in vec3 vRayDir;

            uniform vec3 uZenithColor;
            uniform vec3 uHorizonColor;
            uniform vec3 uSunDir;
            uniform float uNightFactor;
            uniform float uTime;

            out vec4 fragColor;

            float starHash(vec3 p) {
                p = fract(p * 0.3183099 + 0.1);
                p *= 17.0;
                return fract(p.x * p.y * p.z * (p.x + p.y + p.z));
            }

            void main() {
                vec3 dir = normalize(vRayDir);
                float elev = clamp(dir.y * 0.5 + 0.5, 0.0, 1.0);
                float horizonMix = pow(1.0 - abs(dir.y), 2.4);
                vec3 sky = mix(uZenithColor, uHorizonColor, clamp(horizonMix + (dir.y < 0.0 ? 0.65 : 0.0), 0.0, 1.0));

                // Sun disc & glow
                float sunDot = max(dot(dir, normalize(uSunDir)), 0.0);
                sky += vec3(1.0, 0.78, 0.45) * pow(sunDot, 28.0) * 0.45 * (1.0 - uNightFactor * 0.85);
                if (sunDot > 0.9975) {
                    sky = mix(sky, vec3(1.0, 0.96, 0.82), (1.0 - uNightFactor * 0.9));
                }

                // Moon disc (opposite sun)
                float moonDot = max(dot(dir, normalize(-uSunDir)), 0.0);
                if (moonDot > 0.9982) {
                    sky = mix(sky, vec3(0.84, 0.89, 0.96), 0.9);
                }

                // Starfield visible at night above horizon
                if (uNightFactor > 0.1 && dir.y > 0.03) {
                    vec3 cell = floor(dir * 180.0);
                    float s = starHash(cell);
                    if (s > 0.992) {
                        float twinkle = 0.65 + 0.35 * sin(uTime * 2.5 + s * 100.0);
                        sky += vec3(0.85, 0.90, 1.0) * uNightFactor * twinkle * 0.85;
                    }
                }

                fragColor = vec4(sky, 1.0);
            }
        """

        const val SIMPLE_VERT = """#version 300 es
            layout(location = 0) in vec3 aPos;
            uniform mat4 uModelViewProj;
            void main() {
                gl_Position = uModelViewProj * vec4(aPos, 1.0);
            }
        """

        const val SIMPLE_FRAG = """#version 300 es
            precision mediump float;
            uniform vec4 uColor;
            out vec4 fragColor;
            void main() {
                fragColor = uColor;
            }
        """
    }
}
