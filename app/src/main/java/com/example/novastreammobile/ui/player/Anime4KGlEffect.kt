package com.example.novastreammobile.ui.player

import android.content.Context
import android.opengl.GLES20
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram

enum class MobileUpscaleMode(val id: String, val shortLabel: String, val shaderMode: Int) {
    OFF("off", "4K Off", 0),
    FAST("fast", "4K Fast", 1),
    CRISP("crisp", "4K Crisp", 2),
    HQ("hq", "4K HQ", 3);

    fun next(): MobileUpscaleMode {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }

    companion object {
        fun fromId(raw: String?): MobileUpscaleMode {
            return entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: OFF
        }
    }
}

@UnstableApi
class Anime4KGlEffect(private val mode: MobileUpscaleMode) : GlEffect {
    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram {
        return Anime4KShaderProgram(useHdr, mode.shaderMode)
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean {
        return mode == MobileUpscaleMode.OFF
    }
}

@UnstableApi
private class Anime4KShaderProgram(
    useHdr: Boolean,
    private val shaderMode: Int,
) : BaseGlShaderProgram(useHdr, /* texturePoolCapacity= */ 1) {

    private val glProgram: GlProgram
    private var texWidth = 1f
    private var texHeight = 1f

    init {
        glProgram = GlProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        glProgram.setBufferAttribute(
            "aFramePosition",
            GlUtil.getNormalizedCoordinateBounds(),
            GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE
        )
    }

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        texWidth = inputWidth.coerceAtLeast(1).toFloat()
        texHeight = inputHeight.coerceAtLeast(1).toFloat()
        return Size(inputWidth, inputHeight)
    }

    override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
        try {
            glProgram.use()
            glProgram.setSamplerTexIdUniform("uTexSampler", inputTexId, /* texUnitIndex= */ 0)
            glProgram.setFloatsUniform("uTexSize", floatArrayOf(texWidth, texHeight))
            glProgram.setIntUniform("uMode", shaderMode)
            glProgram.bindAttributesAndUniforms()
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, /* first= */ 0, /* count= */ 4)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
    }

    override fun release() {
        super.release()
        try {
            glProgram.delete()
        } catch (_: GlUtil.GlException) {
        }
    }

    companion object {
        private const val VERTEX_SHADER = """
            attribute vec4 aFramePosition;
            varying vec2 vTexSamplingCoord;
            void main() {
                gl_Position = aFramePosition;
                vTexSamplingCoord = vec2(aFramePosition.x * 0.5 + 0.5, aFramePosition.y * 0.5 + 0.5);
            }
        """

        private const val FRAGMENT_SHADER = """
            precision highp float;
            uniform sampler2D uTexSampler;
            uniform vec2 uTexSize;
            uniform int uMode;
            varying vec2 vTexSamplingCoord;

            float luma(vec3 c) {
                return dot(c, vec3(0.2126, 0.7152, 0.0722));
            }

            vec3 calibrateColor(vec3 c) {
                if (uMode <= 1) return c;
                vec3 lifted = max(c - vec3(0.012), vec3(0.0)) / 0.988;
                vec3 gammaAdj = pow(clamp(lifted, 0.0, 1.0), vec3(1.02));
                vec3 sCurve = mix(gammaAdj, gammaAdj * gammaAdj * (3.0 - 2.0 * gammaAdj), 0.18);
                float maxC = max(sCurve.r, max(sCurve.g, sCurve.b));
                float minC = min(sCurve.r, min(sCurve.g, sCurve.b));
                float vib = (uMode == 3 ? 0.16 : 0.11) * (1.0 - (maxC - minC));
                return clamp(mix(vec3(luma(sCurve)), sCurve, 1.0 + vib), 0.0, 1.0);
            }

            void main() {
                vec2 px = 1.0 / max(uTexSize, vec2(1.0));
                vec3 tl = calibrateColor(texture2D(uTexSampler, vTexSamplingCoord + vec2(-px.x, -px.y)).rgb);
                vec3 tc = calibrateColor(texture2D(uTexSampler, vTexSamplingCoord + vec2(0.0,   -px.y)).rgb);
                vec3 tr = calibrateColor(texture2D(uTexSampler, vTexSamplingCoord + vec2(px.x,  -px.y)).rgb);
                vec3 ml = calibrateColor(texture2D(uTexSampler, vTexSamplingCoord + vec2(-px.x,  0.0)).rgb);
                vec3 mc = calibrateColor(texture2D(uTexSampler, vTexSamplingCoord).rgb);
                vec3 mr = calibrateColor(texture2D(uTexSampler, vTexSamplingCoord + vec2(px.x,   0.0)).rgb);
                vec3 bl = calibrateColor(texture2D(uTexSampler, vTexSamplingCoord + vec2(-px.x,  px.y)).rgb);
                vec3 bc = calibrateColor(texture2D(uTexSampler, vTexSamplingCoord + vec2(0.0,    px.y)).rgb);
                vec3 br = calibrateColor(texture2D(uTexSampler, vTexSamplingCoord + vec2(px.x,   px.y)).rgb);

                float lTL = luma(tl), lTC = luma(tc), lTR = luma(tr);
                float lML = luma(ml), lMC = luma(mc), lMR = luma(mr);
                float lBL = luma(bl), lBC = luma(bc), lBR = luma(br);

                float gx = -lTL - 2.0 * lML - lBL + lTR + 2.0 * lMR + lBR;
                float gy = -lTL - 2.0 * lTC - lTR + lBL + 2.0 * lBC + lBR;
                float gradMag = sqrt(gx * gx + gy * gy);

                vec3 result = mc;
                if (uMode >= 2 && gradMag > 0.06) {
                    vec2 dir = vec2(gx, gy) / gradMag;
                    float stepScale = uMode == 3 ? 0.85 : 0.65;
                    vec3 sPos = calibrateColor(texture2D(uTexSampler, vTexSamplingCoord + dir * px * stepScale).rgb);
                    vec3 sNeg = calibrateColor(texture2D(uTexSampler, vTexSamplingCoord - dir * px * stepScale).rgb);
                    float lPos = luma(sPos);
                    float lNeg = luma(sNeg);
                    vec3 lighter = lPos > lNeg ? sPos : sNeg;
                    vec3 darker = lPos < lNeg ? sPos : sNeg;
                    float edgeMask = smoothstep(0.08, 0.55, gradMag);
                    float isDarkCore = 1.0 - smoothstep(0.12, 0.48, lMC);
                    result = mix(result, lighter, edgeMask * (uMode == 3 ? 0.34 : 0.24) * (1.0 - isDarkCore * 0.65));
                    result = mix(result, min(result, darker), edgeMask * isDarkCore * (uMode == 3 ? 0.38 : 0.26));
                }

                float blurL = (lTC + lBC + lML + lMR) * 0.25;
                float sharpAmt = uMode == 1 ? 0.48 : (uMode == 2 ? 0.72 : 0.90);
                vec3 sharpened = result + vec3((luma(result) - blurL) * sharpAmt);

                vec3 nMin = min(min(min(tc, bc), min(ml, mr)), mc);
                vec3 nMax = max(max(max(tc, bc), max(ml, mr)), mc);
                gl_FragColor = vec4(clamp(sharpened, nMin - 0.01, nMax + 0.01), 1.0);
            }
        """
    }
}
