package pl.streakker.app

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.ComposeShader
import android.graphics.Matrix
import android.graphics.PorterDuff
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ShaderBrush

/** Mix the actual idle and lit paints, in the same local coordinates as the moving outline. */
internal class FlameFill(cold: FireArt.Palette, hot: FireArt.Palette, useShader: Boolean) {
    val overlay = !useShader || Build.VERSION.SDK_INT < 33
    private val box = Size(256f, 288f)
    private fun layer(cold: Brush, hot: Brush, offset: Float): Layer {
        val lit = (hot as ShaderBrush).createShader(box)
        if (!overlay) {
            return Flow((cold as ShaderBrush).createShader(box), lit, offset)
        }
        return Feather(lit, offset)
    }
    private val body = layer(cold.bodyPaint, hot.bodyPaint, 0f)
    private val side = layer(cold.edgePaint, hot.edgePaint, -6f)
    private val core = layer(cold.heartPaint, hot.heartPaint, 16f)
    val bodyPaint get() = body.paint
    val edgePaint get() = side.paint
    val heartPaint get() = core.paint

    fun update(progress: Float, tip: Float, seconds: Float, motion: Boolean, wind: Float) {
        // Put the entire soft transition outside the silhouette at both ends.
        // The narrow tip occupies very little area. Let it catch in the final
        // quarter-second instead of looking fully charged a second too early.
        val shoulder = if (motion) 19f * (Ignition.ease(progress, .49f, .82f) -
            Ignition.ease(progress, .83f, .975f)) else 0f
        val front = ChargeMotion.frontY(progress, tip) + shoulder +
            20f * (1f - Ignition.ease(progress, 0f, .14f)) - 20f * Ignition.ease(progress, .928f, 1f)
        val warmth = Ignition.ease(progress, 0f, .14f) * (1f - Ignition.ease(progress, .68f, .95f))
        val life = if (motion) warmth else 0f
        body.update(front, seconds, life, wind)
        side.update(front, seconds, life, wind)
        core.update(front, seconds, life, wind)
    }

    private interface Layer {
        val paint: ShaderBrush
        fun update(front: Float, seconds: Float, life: Float, wind: Float)
    }

    /** A single two-input mask also works with Android 8 hardware acceleration,
     * which does not support nested ComposeShaders or two gradients as inputs. */
    private class Feather(hot: Shader, val lead: Float) : Layer {
        private val matrix = Matrix()
        private val mask = BitmapShader(ramp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        override val paint = ShaderBrush(ComposeShader(hot, mask, PorterDuff.Mode.DST_IN))

        override fun update(front: Float, seconds: Float, life: Float, wind: Float) {
            val sway = life * (4f * kotlin.math.sin(seconds * 3.2f + lead) + 5f * wind)
            matrix.setRotate(sway, 128f, 20f)
            matrix.postTranslate(0f, front - 20f - life * lead)
            mask.setLocalMatrix(matrix)
        }

        private companion object {
            val ramp = Bitmap.createBitmap(IntArray(40) {
                (255f * Ignition.ease(it.toFloat(), 0f, 39f)).toInt() shl 24
            }, 1, 40, Bitmap.Config.ARGB_8888)
        }
    }

    @RequiresApi(33)
    private class Flow(grey: Shader, lit: Shader, lead: Float) : Layer {
        private val shader = RuntimeShader(THERMAL).apply {
            setInputShader("grey", grey)
            setInputShader("lit", lit)
            setFloatUniform("lead", lead)
        }
        override val paint = ShaderBrush(shader)

        override fun update(front: Float, seconds: Float, life: Float, wind: Float) {
            shader.setFloatUniform("wave", front, seconds, life, wind)
        }
    }
}

// Vertical advection drives the tongues. Their crests move independently of the
// progress clock, so a quick release cools the flame without reversing the flow.
private const val THERMAL = """
uniform shader grey;
uniform shader lit;
uniform float lead;
uniform float4 wave;

half4 main(float2 p) {
    float h = p.y - wave.x;
    if (h < -104.0) return grey.eval(p);
    if (h > 84.0) return lit.eval(p);
    float t = wave.y;
    float life = wave.z;
    float bias = wave.w;
    float x = p.x - 128.0;
    float bend = 7.0*sin(p.y*0.042 + t*3.7) + 4.0*sin(p.y*0.078 + t*4.4);
    float u = x + bend - bias * (14.0 - h * 0.13);
    float plume = 0.5 + 0.5*cos(u*0.079 + 0.74*sin(t*3.3) + p.y*0.007);
    float split = 0.5 + 0.5*sin(u*0.143 - t*1.9 + p.y*0.014);
    float lift = 15.0*(1.0 - smoothstep(0.0, 94.0, abs(u))) - 7.0;
    lift += (19.0 + 8.0*sin(t*4.2 + u*0.033)) * plume*plume*plume;
    lift += 10.0 * split*split*split - 8.0;
    float d = h + life * (lead + lift);
    float width = 17.0 + life * 6.0;
    float fade = smoothstep(-width, width, d);
    float preheat = smoothstep(-width - life*18.0, 1.0, d);
    float radiance = preheat * (1.0 - smoothstep(-3.0, width + 10.0, d));
    float3 c = mix(grey.eval(p).rgb, lit.eval(p).rgb, fade);
    float3 amber = lead > 0.0 ? float3(1.0,0.87,0.38) : float3(1.0,0.55,0.18);
    c = mix(c, amber, 0.78 * radiance);
    float heart = 1.0 - smoothstep(0.0, 7.0, abs(d - 3.0));
    c += float3(0.12,0.095,0.045) * heart * life * (0.25 + 0.75 * plume);
    return half4(min(c, float3(1.0)), 1.0);
}
"""
