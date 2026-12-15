package ai.chanakya.astra

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.view.View
import kotlin.math.*

enum class VoicePhase {
  OFF,
  STARTING,
  STANDBY,
  LISTENING,
  THINKING,
  SPEAKING,
  ERROR,
}

class Orb(context: Context) : View(context) {
  private val ink = Paint(Paint.ANTI_ALIAS_FLAG)
  private val line = Path()
  private val sphere =
      RadialGradient(
          -23f,
          -32f,
          111f,
          intArrayOf(
              0xffc6ffff.toInt(),
              0xff51ddef.toInt(),
              0xff5341df.toInt(),
              0xff16123f.toInt(),
          ),
          floatArrayOf(0f, .24f, .65f, 1f),
          Shader.TileMode.CLAMP,
      )
  private val glow = RadialGradient(0f, 0f, 119f, 0x773576ff, 0x003576ff, Shader.TileMode.CLAMP)
  var offline = false
  var avatar = false
  var golden = false
  var phase = VoicePhase.OFF
    set(value) {
      field = value
      invalidate()
    }

  override fun onDraw(c: Canvas) {
    val moving = ValueAnimator.areAnimatorsEnabled()
    val t = if (moving) (drawingTime % 62832L) / 1000f else 0f
    val accent =
        when (phase) {
          VoicePhase.LISTENING -> 0xff48ff97
          VoicePhase.THINKING -> 0xffcd98ff
          VoicePhase.SPEAKING -> 0xff42eaff
          VoicePhase.ERROR -> 0xffff817e
          else -> if (offline) 0xffff983d else if (golden) 0xffffd081 else 0xff6cafff
        }.toInt()
    c.translate(width / 2f, height / 2f)
    val scale = min(width, height) / 240f
    c.scale(scale, scale)
    ink.style = Paint.Style.FILL
    ink.shader = glow
    c.drawCircle(0f, 0f, 119f, ink)
    ink.shader = sphere
    c.drawCircle(0f, 0f, 65f + 2 * sin(t * 2), ink)
    ink.shader = null
    ink.style = Paint.Style.STROKE
    ink.color = accent
    ink.strokeWidth = 1f
    for (k in 0..12) {
      line.reset()
      ink.alpha = 55 + k * 10
      for (i in 0..128) {
        val a = i * PI.toFloat() / 64
        val r = 72 + k * 1.25f + 5 * sin(3 * a + t + k * .29f) + 3 * cos(5 * a - t * 2)
        val x = r * cos(a)
        val y = r * sin(a)
        if (i == 0) line.moveTo(x, y) else line.lineTo(x, y)
      }
      c.drawPath(line, ink)
    }
    ink.style = Paint.Style.FILL
    repeat(60) { k ->
      val angle = k * 2.39996f + t * (if (k % 2 == 0) 0.4f else -0.3f)
      val z = sin(angle)
      val depth = 280f / (280f - 50f * z)
      val x = cos(angle) * (88f + k % 13) * depth
      val y = sin(angle) * 34f * depth
      val tilt = (k % 3) * 1.0472f
      if (z > 0f || x * x + y * y > 4900f) {
        ink.alpha = (140 + z * 95).toInt()
        c.drawCircle(
            x * cos(tilt) - y * sin(tilt),
            x * sin(tilt) + y * cos(tilt),
            depth * 1.45f,
            ink,
        )
      }
    }
    ink.style = Paint.Style.STROKE
    ink.color = accent
    ink.alpha = 120
    c.save()
    c.rotate(t * 5.73f)
    c.drawCircle(0f, 0f, 99f, ink)
    repeat(12) {
      c.drawLine(0f, 93f, 0f, if (it % 3 == 0) 107f else 100f, ink)
      c.rotate(30f)
    }
    c.restore()
    ink.alpha = 255
    ink.strokeCap = Paint.Cap.ROUND
    ink.strokeWidth = 4f
    ink.color = Color.WHITE
    if (avatar) {
      ink.style = Paint.Style.FILL
      val blink = if (moving && t % 4.5f < .15f) 1f else 8f
      for (x in listOf(-20f, 20f)) c.drawOval(x - 4f, -12f - blink, x + 4f, -12f + blink, ink)
      val size = if (phase == VoicePhase.SPEAKING) 6f + 5f * sin(t * 12) else 0f
      if (size > 0) c.drawOval(-11f, 18f - size, 11f, 18f + size, ink)
      else {
        ink.style = Paint.Style.STROKE
        c.drawArc(-17f, 2f, 17f, 24f, 20f, 140f, false, ink)
      }
    } else
        for (i in -3..3) {
          val amp =
              when (phase) {
                VoicePhase.LISTENING -> 2f + 12f * VoiceService.level
                VoicePhase.SPEAKING -> 9f
                else -> 2f
              }
          val h = 4f + (3 - abs(i)) * 4 + amp * (1 + sin(t * 4 + i * 2))
          c.drawLine(i * 8f, -h, i * 8f, h, ink)
        }
    if (moving && isShown() && windowVisibility == VISIBLE)
        postInvalidateDelayed(if (phase == VoicePhase.OFF || phase == VoicePhase.STANDBY) 80L else 33L)
  }
}
