package com.orbiter.core.media.gl

import android.content.Context
import android.opengl.GLES20
import androidx.annotation.OptIn
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram

/**
 * A [GlShaderProgram] that is also a [GlEffect], so an instance can be handed straight to
 * Media3 as an effect as well as driven as a shader program.
 *
 * The GL program is created lazily on the GL thread. Constructing an effect (for example in
 * a plain JVM unit test) therefore never touches an EGL/GL context.
 */
@OptIn(UnstableApi::class)
abstract class EffectShaderProgramBase :
    BaseGlShaderProgram(/* useHighPrecisionColorComponents= */ false, /* texturePoolCapacity= */ 1),
    GlEffect {

    private var glProgram: GlProgram? = null

    protected var frameWidth: Int = 1
        private set

    protected var frameHeight: Int = 1
        private set

    /** GLSL ES 2.0 fragment shader body compiled on first use. */
    protected abstract val fragmentShaderSource: String

    /** Called once after the shared attributes and matrices are set up. */
    protected open fun configureProgram(program: GlProgram) {}

    override fun configure(inputWidth: Int, inputHeight: Int): Size {
        frameWidth = inputWidth.coerceAtLeast(1)
        frameHeight = inputHeight.coerceAtLeast(1)
        return Size(frameWidth, frameHeight)
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean = isNoOp()

    open fun isNoOp(): Boolean = false

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram = this

    /** Runs [block] with a bound program and draws the full-screen triangle strip. */
    protected fun drawWithProgram(block: (GlProgram) -> Unit) {
        val program = ensureProgram()
        program.use()
        block(program)
        program.bindAttributesAndUniforms()
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, /* first= */ 0, /* count= */ 4)
        GlUtil.checkGlError()
    }

    private fun ensureProgram(): GlProgram {
        glProgram?.let { return it }

        val program = GlProgram(VERTEX_SHADER_SOURCE, fragmentShaderSource)
        program.setBufferAttribute(
            "aFramePosition",
            GlUtil.getNormalizedCoordinateBounds(),
            HOMOGENEOUS_COORDINATE_VECTOR_SIZE,
        )
        val identity = GlUtil.create4x4IdentityMatrix()
        program.setFloatsUniform("uTransformationMatrix", identity)
        program.setFloatsUniform("uTexTransformationMatrix", identity)
        configureProgram(program)
        glProgram = program
        return program
    }

    override fun release() {
        glProgram?.delete()
        glProgram = null
        super.release()
    }

    private companion object {
        const val HOMOGENEOUS_COORDINATE_VECTOR_SIZE = 4
    }
}

/** Shared vertex shader: maps the full-screen quad to NDC and passes through texture coords. */
internal const val VERTEX_SHADER_SOURCE: String = """
#version 100
attribute vec4 aFramePosition;
uniform mat4 uTransformationMatrix;
uniform mat4 uTexTransformationMatrix;
varying vec2 vTexSamplingCoord;
void main() {
  gl_Position = uTransformationMatrix * aFramePosition;
  vec4 texturePosition = vec4(
      aFramePosition.x * 0.5 + 0.5,
      aFramePosition.y * 0.5 + 0.5,
      0.0,
      1.0);
  vTexSamplingCoord = (uTexTransformationMatrix * texturePosition).xy;
}
"""
