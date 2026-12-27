package com.example.game

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.data.ArenaTheme
import com.example.data.HeadgearStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private data class AmbientMote(
  val seedX: Float,
  val seedY: Float,
  val speedY: Float,
  val sway: Float,
  val radius: Float,
  val alpha: Float,
)

private data class Pose2D(
  val hipY: Float = -82f,
  val torsoLean: Float = 8f,
  val headOffsetX: Float = 4f,
  val headOffsetY: Float = -58f,
  val frontElbow: Offset = Offset(28f, -34f),
  val frontHand: Offset = Offset(48f, -50f),
  val backElbow: Offset = Offset(-18f, -30f),
  val backHand: Offset = Offset(10f, -44f),
  val frontKnee: Offset = Offset(24f, 40f),
  val frontFoot: Offset = Offset(32f, 82f),
  val backKnee: Offset = Offset(-20f, 42f),
  val backFoot: Offset = Offset(-32f, 82f),
  val showGuardShield: Boolean = false,
  val specialGlow: Float = 0f,
)

@Composable
fun ArenaCanvas(
  arena: ArenaTheme,
  player: FighterState,
  enemy: FighterState,
  enemyHeadgear: HeadgearStyle,
  enemySashColorHex: Long,
  particles: List<ParticleFx>,
  rings: List<ShockRingFx>,
  swingArcs: List<SwingArcFx>,
  floatingTexts: List<FloatingTextFx>,
  shakeOffset: Offset,
  ambientTime: Float,
  frameTick: Long,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val bgBitmap = ImageBitmap.imageResource(id = arena.backgroundRes)
  val ambientMotes = remember(arena) {
    List(22) { idx ->
      AmbientMote(
        seedX = ((idx * 173) % 1280).toFloat(),
        seedY = ((idx * 251) % 580).toFloat(),
        speedY = 14f + (idx % 5) * 9f,
        sway = 18f + (idx % 4) * 10f,
        radius = 2.2f + (idx % 4) * 1.4f,
        alpha = 0.25f + (idx % 5) * 0.12f,
      )
    }
  }
  val textPaint = remember(context) {
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      textAlign = Paint.Align.CENTER
      typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
    }
  }
  val rimColor = Color(arena.rimColorHex)
  val floorLineColor = Color(arena.floorLineHex)
  val particleColor = Color(arena.particleHex)

  Canvas(modifier = modifier.fillMaxSize()) {
    // Reading frameTick guarantees smooth 60fps redraw of mutable engine lists
    @Suppress("UNUSED_EXPRESSION")
    frameTick

    val viewW = size.width
    val viewH = size.height
    if (viewW <= 1f || viewH <= 1f) return@Canvas

    // 1. Full-bleed arena background with gentle center-crop
    drawArenaBackground(bgBitmap, viewW, viewH, shakeOffset)

    // 2. Subtle atmospheric vignette for dramatic silhouette contrast
    drawRect(
      brush = Brush.verticalGradient(
        colors = listOf(
          Color(0x660D0A10),
          Color(0x000D0A10),
          Color(0x280D0A10),
          Color(0xB809070C),
        ),
      ),
      size = size,
    )

    // Scale virtual 1280x720 world cleanly to fill screen width & keep floor aligned across aspect ratios
    val scaleX = viewW / ArenaBounds.WIDTH
    val scaleY = viewH / ArenaBounds.HEIGHT
    val worldScale = if (scaleX >= scaleY) {
      maxOf(scaleX, scaleY).coerceAtMost(scaleY * 1.18f)
    } else {
      scaleX
    }
    val offsetX = (viewW - ArenaBounds.WIDTH * worldScale) * 0.5f + shakeOffset.x * worldScale
    val offsetY = (viewH - ArenaBounds.HEIGHT * worldScale) * 0.72f + shakeOffset.y * worldScale

    fun wx(x: Float): Float = offsetX + x * worldScale
    fun wy(y: Float): Float = offsetY + y * worldScale

    // 3. Drifting ambient embers / bamboo mist motes
    for (mote in ambientMotes) {
      val my = ((mote.seedY - ambientTime * mote.speedY) % 590f + 590f) % 590f
      val mx = mote.seedX + sin(ambientTime * 1.1f + mote.seedY * 0.02f) * mote.sway
      drawCircle(
        color = particleColor.copy(alpha = mote.alpha),
        radius = mote.radius * worldScale,
        center = Offset(wx(mx), wy(my)),
      )
    }

    // 4. Crisp subtle horizon line on stone floor
    drawLine(
      color = floorLineColor.copy(alpha = 0.65f),
      start = Offset(0f, wy(ArenaBounds.FLOOR_Y + 2f)),
      end = Offset(viewW, wy(ArenaBounds.FLOOR_Y + 2f)),
      strokeWidth = 2.5f * worldScale,
    )

    // 5. Ground contact shadows (shrink & soften during jump)
    drawGroundShadow(player, ::wx, ::wy, worldScale)
    drawGroundShadow(enemy, ::wx, ::wy, worldScale)

    // 6. Special full-energy aura behind fighter
    if (player.energy >= FighterEngine.MAX_ENERGY) {
      drawEnergyAura(player, Color(0xFFFFB703), ::wx, ::wy, worldScale, ambientTime)
    }
    if (enemy.energy >= FighterEngine.MAX_ENERGY) {
      drawEnergyAura(enemy, Color(enemySashColorHex), ::wx, ::wy, worldScale, ambientTime)
    }

    // 7. Draw swing motion arcs behind fighters
    for (arc in swingArcs) {
      val alpha = (arc.life / arc.maxLife).coerceIn(0f, 1f)
      val rad = arc.radius * worldScale
      val left = wx(arc.x) - rad
      val top = wy(arc.y) - rad
      val start = if (arc.facingRight) arc.startDeg else 180f - arc.startDeg - arc.sweepDeg
      drawArc(
        color = Color(arc.colorHex).copy(alpha = alpha * 0.78f),
        startAngle = start,
        sweepAngle = arc.sweepDeg,
        useCenter = false,
        topLeft = Offset(left, top),
        size = Size(rad * 2f, rad * 2f),
        style = Stroke(width = arc.thickness * worldScale * alpha, cap = StrokeCap.Round),
      )
    }

    // 8. Articulated silhouette fighters (enemy behind if player attacking)
    if (player.isAttacking && !enemy.isAttacking) {
      drawFighterSilhouette(enemy, enemyHeadgear, Color(enemySashColorHex), rimColor, ::wx, ::wy, worldScale)
      drawFighterSilhouette(player, HeadgearStyle.HEADBAND, Color(0xFFE63946), rimColor, ::wx, ::wy, worldScale)
    } else {
      drawFighterSilhouette(player, HeadgearStyle.HEADBAND, Color(0xFFE63946), rimColor, ::wx, ::wy, worldScale)
      drawFighterSilhouette(enemy, enemyHeadgear, Color(enemySashColorHex), rimColor, ::wx, ::wy, worldScale)
    }

    // 9. Shockwave rings
    for (ring in rings) {
      val alpha = (ring.life / ring.maxLife).coerceIn(0f, 1f)
      drawCircle(
        color = Color(ring.colorHex).copy(alpha = alpha * 0.85f),
        radius = ring.radius * worldScale,
        center = Offset(wx(ring.x), wy(ring.y)),
        style = Stroke(width = ring.strokeWidth * worldScale * alpha),
      )
    }

    // 10. Impact & ember particles
    for (p in particles) {
      val alpha = (p.life / p.maxLife).coerceIn(0f, 1f)
      drawCircle(
        color = Color(p.colorHex).copy(alpha = alpha),
        radius = p.size * worldScale * (0.4f + 0.6f * alpha),
        center = Offset(wx(p.x), wy(p.y)),
      )
    }

    // 11. Floating combat text popups ("BLOCK", "3 HIT!", "DUSK WAVE!")
    drawIntoCanvas { canvas ->
      for (ft in floatingTexts) {
        val alpha = ((ft.life / ft.maxLife) * 1.4f).coerceIn(0f, 1f)
        val sizePx = (if (ft.isBig) 34f else 24f) * worldScale
        textPaint.textSize = sizePx
        // Dark ink shadow for crisp readability
        textPaint.color = android.graphics.Color.argb((alpha * 220).toInt(), 12, 8, 16)
        canvas.nativeCanvas.drawText(ft.text, wx(ft.x) + 2f, wy(ft.y) + 2f, textPaint)
        val c = Color(ft.colorHex).copy(alpha = alpha)
        textPaint.color = c.toArgb()
        canvas.nativeCanvas.drawText(ft.text, wx(ft.x), wy(ft.y), textPaint)
      }
    }
  }
}

private fun DrawScope.drawArenaBackground(
  bitmap: ImageBitmap,
  viewW: Float,
  viewH: Float,
  shake: Offset,
) {
  val pad = maxOf(48f, maxOf(viewW, viewH) * 0.04f)
  val targetW = viewW + pad * 2f
  val targetH = viewH + pad * 2f
  val coverScale = maxOf(targetW / bitmap.width.toFloat(), targetH / bitmap.height.toFloat())
  val dstW = ceil(bitmap.width * coverScale).toInt()
  val dstH = ceil(bitmap.height * coverScale).toInt()
  val dstX = ((viewW - dstW) / 2f + shake.x * 0.55f).toInt()
  val dstY = ((viewH - dstH) / 2f + shake.y * 0.55f).toInt()
  drawImage(
    image = bitmap,
    srcOffset = IntOffset.Zero,
    srcSize = IntSize(bitmap.width, bitmap.height),
    dstOffset = IntOffset(dstX, dstY),
    dstSize = IntSize(dstW, dstH),
  )
}

private fun DrawScope.drawGroundShadow(
  f: FighterState,
  wx: (Float) -> Float,
  wy: (Float) -> Float,
  scale: Float,
) {
  val altitude = (ArenaBounds.FLOOR_Y - f.y).coerceAtLeast(0f)
  val factor = (1f - altitude / 420f).coerceIn(0.32f, 1f)
  val w = 108f * factor * scale
  val h = 18f * factor * scale
  drawOval(
    color = Color(0xFF050408).copy(alpha = 0.58f * factor),
    topLeft = Offset(wx(f.x) - w / 2f, wy(ArenaBounds.FLOOR_Y) - h * 0.35f),
    size = Size(w, h),
  )
}

private fun DrawScope.drawEnergyAura(
  f: FighterState,
  color: Color,
  wx: (Float) -> Float,
  wy: (Float) -> Float,
  scale: Float,
  time: Float,
) {
  val pulse = 0.85f + 0.15f * sin(time * 9f)
  val cx = wx(f.x)
  val cy = wy(f.y - 96f)
  val r = 108f * pulse * scale
  drawCircle(
    brush = Brush.radialGradient(
      colors = listOf(color.copy(alpha = 0.34f), Color.Transparent),
      center = Offset(cx, cy),
      radius = r,
    ),
    radius = r,
    center = Offset(cx, cy),
  )
}

private fun DrawScope.drawFighterSilhouette(
  f: FighterState,
  headgear: HeadgearStyle,
  sashColor: Color,
  rimColor: Color,
  wx: (Float) -> Float,
  wy: (Float) -> Float,
  scale: Float,
) {
  val dir = if (f.facingRight) 1f else -1f
  val pose = computePose(f)
  val bodyColor = if (f.flashTimer > 0f) Color(0xFFFFD8A8) else Color(0xFF08070B)
  val rimGlow = if (pose.specialGlow > 0f) Color(0xFFFFCA5A) else rimColor

  // Map local fighter coords to screen
  fun pt(localX: Float, localY: Float): Offset {
    return Offset(wx(f.x + localX * dir), wy(f.y + pose.hipY + localY))
  }

  val hip = pt(0f, 0f)
  val shoulder = pt(pose.torsoLean, -52f)
  val headCenter = pt(pose.torsoLean + pose.headOffsetX, pose.headOffsetY)

  // Flowing Verlet scarf ribbon (drawn behind head/shoulders)
  if (f.scarf.size >= 2) {
    val scarfPath = Path().apply {
      moveTo(wx(f.scarf[0].x), wy(f.scarf[0].y))
      for (i in 1 until f.scarf.size) {
        lineTo(wx(f.scarf[i].x), wy(f.scarf[i].y))
      }
    }
    drawPath(
      path = scarfPath,
      color = sashColor.copy(alpha = 0.94f),
      style = Stroke(width = 10f * scale, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
    drawPath(
      path = scarfPath,
      color = Color.White.copy(alpha = 0.22f),
      style = Stroke(width = 2.2f * scale, cap = StrokeCap.Round),
    )
  }

  // Rim highlight pass (shifted slightly upward/outward for backlight pop)
  val rimShift = Offset(-dir * 2.2f * scale, -2.0f * scale)
  drawSkeletonBody(
    hip = hip + rimShift,
    shoulder = shoulder + rimShift,
    headCenter = headCenter + rimShift,
    f = f,
    pose = pose,
    dir = dir,
    headgear = headgear,
    color = rimGlow.copy(alpha = 0.65f),
    sashColor = sashColor,
    scale = scale * 1.02f,
    drawSashAndDetails = false,
    pt = { lx, ly -> pt(lx, ly) + rimShift },
  )

  // Core crisp obsidian silhouette pass
  drawSkeletonBody(
    hip = hip,
    shoulder = shoulder,
    headCenter = headCenter,
    f = f,
    pose = pose,
    dir = dir,
    headgear = headgear,
    color = bodyColor,
    sashColor = sashColor,
    scale = scale,
    drawSashAndDetails = true,
    pt = ::pt,
  )

  // Glowing eye glint for intense Shadow Fight silhouette identity
  if (f.action != FighterAction.KNOCKDOWN) {
    val eyePos = headCenter + Offset(dir * 9.5f * scale, -1f * scale)
    drawCircle(
      color = if (f.isPlayer) Color(0xFFFFD166) else sashColor.copy(alpha = 0.95f),
      radius = 2.6f * scale,
      center = eyePos,
    )
  }

  // Shimmering guard shield arc when blocking
  if (pose.showGuardShield) {
    val arcCenter = shoulder + Offset(dir * 28f * scale, 16f * scale)
    val shieldR = 46f * scale
    drawArc(
      color = Color(0xFF60D8D0).copy(alpha = 0.72f),
      startAngle = if (f.facingRight) -68f else 112f,
      sweepAngle = 136f,
      useCenter = false,
      topLeft = Offset(arcCenter.x - shieldR, arcCenter.y - shieldR),
      size = Size(shieldR * 2f, shieldR * 2f),
      style = Stroke(width = 5f * scale, cap = StrokeCap.Round),
    )
  }
}

private fun DrawScope.drawSkeletonBody(
  hip: Offset,
  shoulder: Offset,
  headCenter: Offset,
  f: FighterState,
  pose: Pose2D,
  dir: Float,
  headgear: HeadgearStyle,
  color: Color,
  sashColor: Color,
  scale: Float,
  drawSashAndDetails: Boolean,
  pt: (Float, Float) -> Offset,
) {
  // Back limbs
  drawLimb(shoulder, pt(pose.backElbow.x, pose.backElbow.y), pt(pose.backHand.x, pose.backHand.y), 14f * scale, 12f * scale, color)
  drawLimb(hip, pt(pose.backKnee.x, pose.backKnee.y), pt(pose.backFoot.x, pose.backFoot.y), 17f * scale, 13.5f * scale, color)

  // Sculpted martial arts torso polygon
  val torsoPath = Path().apply {
    val sw = 18f * scale
    val hw = 13f * scale
    moveTo(shoulder.x - sw, shoulder.y - 4f * scale)
    lineTo(shoulder.x + sw, shoulder.y - 4f * scale)
    lineTo(hip.x + hw, hip.y + 8f * scale)
    lineTo(hip.x - hw, hip.y + 8f * scale)
    close()
  }
  drawPath(torsoPath, color)

  // Tunic hakama skirt flare for graceful martial-arts silhouette
  val skirtPath = Path().apply {
    val sway = sin(f.animClock * 6f) * 3f * scale
    moveTo(hip.x - 14f * scale, hip.y - 2f * scale)
    lineTo(hip.x + 14f * scale, hip.y - 2f * scale)
    lineTo(hip.x + 26f * scale + sway, hip.y + 30f * scale)
    lineTo(hip.x - 26f * scale + sway, hip.y + 30f * scale)
    close()
  }
  drawPath(skirtPath, color)

  // Waist sash belt highlight
  if (drawSashAndDetails) {
    drawLine(
      color = sashColor,
      start = hip + Offset(-15f * scale, 2f * scale),
      end = hip + Offset(15f * scale, 2f * scale),
      strokeWidth = 7f * scale,
      cap = StrokeCap.Round,
    )
    // Short hanging sash tail
    val tailWave = sin(f.animClock * 8f) * 6f * scale
    drawLine(
      color = sashColor.copy(alpha = 0.9f),
      start = hip + Offset(-dir * 10f * scale, 4f * scale),
      end = hip + Offset(-dir * 20f * scale + tailWave, 34f * scale),
      strokeWidth = 5f * scale,
      cap = StrokeCap.Round,
    )
  }

  // Front limbs
  drawLimb(hip, pt(pose.frontKnee.x, pose.frontKnee.y), pt(pose.frontFoot.x, pose.frontFoot.y), 18f * scale, 14.5f * scale, color)
  drawLimb(shoulder, pt(pose.frontElbow.x, pose.frontElbow.y), pt(pose.frontHand.x, pose.frontHand.y), 15f * scale, 13f * scale, color)

  // Neck + Head
  drawLine(
    color = color,
    start = shoulder + Offset(0f, -2f * scale),
    end = headCenter + Offset(0f, 10f * scale),
    strokeWidth = 12f * scale,
    cap = StrokeCap.Round,
  )
  drawCircle(color = color, radius = 17.5f * scale, center = headCenter)

  // Distinctive headgear silhouette
  when (headgear) {
    HeadgearStyle.HEADBAND -> {
      if (drawSashAndDetails) {
        drawLine(
          color = sashColor,
          start = headCenter + Offset(-16f * scale, -5f * scale),
          end = headCenter + Offset(16f * scale, -5f * scale),
          strokeWidth = 5.5f * scale,
          cap = StrokeCap.Round,
        )
      }
    }
    HeadgearStyle.TOP_KNOT -> {
      drawCircle(color = color, radius = 7.5f * scale, center = headCenter + Offset(-dir * 8f * scale, -18f * scale))
    }
    HeadgearStyle.HAIR_FLOW -> {
      val sway = sin(f.animClock * 7f) * 5f * scale
      val pony = Path().apply {
        moveTo(headCenter.x - dir * 12f * scale, headCenter.y - 6f * scale)
        lineTo(headCenter.x - dir * 34f * scale, headCenter.y + 8f * scale + sway)
        lineTo(headCenter.x - dir * 24f * scale, headCenter.y + 18f * scale + sway)
        lineTo(headCenter.x - dir * 8f * scale, headCenter.y + 6f * scale)
        close()
      }
      drawPath(pony, color)
    }
    HeadgearStyle.CONICAL_HAT -> {
      val hat = Path().apply {
        moveTo(headCenter.x, headCenter.y - 31f * scale)
        lineTo(headCenter.x - 36f * scale, headCenter.y - 5f * scale)
        lineTo(headCenter.x + 36f * scale, headCenter.y - 5f * scale)
        close()
      }
      drawPath(hat, color)
    }
    HeadgearStyle.SPIKED_MASK -> {
      val crest = Path().apply {
        moveTo(headCenter.x - dir * 12f * scale, headCenter.y - 12f * scale)
        lineTo(headCenter.x - dir * 4f * scale, headCenter.y - 28f * scale)
        lineTo(headCenter.x + dir * 8f * scale, headCenter.y - 13f * scale)
        close()
      }
      drawPath(crest, color)
    }
    HeadgearStyle.HORNED_CROWN -> {
      val hornL = Path().apply {
        moveTo(headCenter.x - 10f * scale, headCenter.y - 12f * scale)
        lineTo(headCenter.x - 24f * scale, headCenter.y - 34f * scale)
        lineTo(headCenter.x - 3f * scale, headCenter.y - 16f * scale)
        close()
      }
      val hornR = Path().apply {
        moveTo(headCenter.x + 10f * scale, headCenter.y - 12f * scale)
        lineTo(headCenter.x + 26f * scale, headCenter.y - 34f * scale)
        lineTo(headCenter.x + 3f * scale, headCenter.y - 16f * scale)
        close()
      }
      drawPath(hornL, color)
      drawPath(hornR, color)
    }
  }
}

private fun DrawScope.drawLimb(
  start: Offset,
  mid: Offset,
  end: Offset,
  upperWidth: Float,
  lowerWidth: Float,
  color: Color,
) {
  drawLine(color = color, start = start, end = mid, strokeWidth = upperWidth, cap = StrokeCap.Round)
  drawLine(color = color, start = mid, end = end, strokeWidth = lowerWidth, cap = StrokeCap.Round)
}

private fun computePose(f: FighterState): Pose2D {
  val t = f.animClock
  return when (f.action) {
    FighterAction.IDLE -> {
      val bob = sin(t * 4.2f) * 3.5f
      Pose2D(
        hipY = -82f + bob,
        torsoLean = 9f,
        headOffsetY = -74f,
        frontElbow = Offset(28f, -34f + bob * 0.4f),
        frontHand = Offset(48f, -54f + bob * 0.4f),
        backElbow = Offset(-16f, -32f),
        backHand = Offset(12f, -46f),
        frontKnee = Offset(24f, 40f),
        frontFoot = Offset(34f, 82f - bob),
        backKnee = Offset(-20f, 42f),
        backFoot = Offset(-34f, 82f - bob),
      )
    }

    FighterAction.WALK_FORWARD, FighterAction.WALK_BACK -> {
      val dir = if (f.action == FighterAction.WALK_FORWARD) 1f else -1f
      val cyc = t * 11.5f * dir
      val s1 = sin(cyc)
      val c1 = cos(cyc)
      Pose2D(
        hipY = -82f - abs(s1) * 4f,
        torsoLean = 14f * dir,
        headOffsetY = -74f,
        frontElbow = Offset(22f + c1 * 12f, -34f),
        frontHand = Offset(46f + c1 * 16f, -52f),
        backElbow = Offset(-14f - c1 * 12f, -32f),
        backHand = Offset(14f - c1 * 12f, -44f),
        frontKnee = Offset(s1 * 28f, 38f - maxOf(0f, c1) * 14f),
        frontFoot = Offset(s1 * 42f, 82f - maxOf(0f, c1) * 16f),
        backKnee = Offset(-s1 * 28f, 38f - maxOf(0f, -c1) * 14f),
        backFoot = Offset(-s1 * 42f, 82f - maxOf(0f, -c1) * 16f),
      )
    }

    FighterAction.JUMP -> Pose2D(
      hipY = -84f,
      torsoLean = 12f,
      headOffsetY = -72f,
      frontElbow = Offset(28f, -40f),
      frontHand = Offset(44f, -64f),
      backElbow = Offset(-26f, -30f),
      backHand = Offset(-12f, -52f),
      frontKnee = Offset(34f, 16f),
      frontFoot = Offset(14f, 52f),
      backKnee = Offset(-18f, 30f),
      backFoot = Offset(-36f, 68f),
    )

    FighterAction.CROUCH -> Pose2D(
      hipY = -50f,
      torsoLean = 18f,
      headOffsetY = -66f,
      frontElbow = Offset(30f, -26f),
      frontHand = Offset(46f, -42f),
      backElbow = Offset(-10f, -22f),
      backHand = Offset(18f, -36f),
      frontKnee = Offset(34f, 16f),
      frontFoot = Offset(30f, 50f),
      backKnee = Offset(-16f, 22f),
      backFoot = Offset(-36f, 50f),
    )

    FighterAction.BLOCK, FighterAction.BLOCKSTUN -> Pose2D(
      hipY = -78f,
      torsoLean = -4f,
      headOffsetY = -70f,
      frontElbow = Offset(24f, -32f),
      frontHand = Offset(26f, -68f),
      backElbow = Offset(10f, -34f),
      backHand = Offset(22f, -60f),
      frontKnee = Offset(22f, 40f),
      frontFoot = Offset(30f, 78f),
      backKnee = Offset(-22f, 40f),
      backFoot = Offset(-34f, 78f),
      showGuardShield = true,
    )

    FighterAction.CROUCH_BLOCK -> Pose2D(
      hipY = -48f,
      torsoLean = 6f,
      headOffsetY = -62f,
      frontElbow = Offset(26f, -24f),
      frontHand = Offset(26f, -58f),
      backElbow = Offset(12f, -26f),
      backHand = Offset(24f, -50f),
      frontKnee = Offset(32f, 16f),
      frontFoot = Offset(28f, 48f),
      backKnee = Offset(-18f, 22f),
      backFoot = Offset(-34f, 48f),
      showGuardShield = true,
    )

    FighterAction.PUNCH -> {
      val progress = (f.actionTimer / MoveCatalog.punch.totalDuration).coerceIn(0f, 1f)
      val ext = if (progress < 0.3f) progress / 0.3f else if (progress < 0.6f) 1f else 1f - (progress - 0.6f) / 0.4f
      Pose2D(
        hipY = -82f,
        torsoLean = 12f + ext * 16f,
        headOffsetY = -72f,
        frontElbow = Offset(26f + ext * 34f, -44f),
        frontHand = Offset(48f + ext * 64f, -48f),
        backElbow = Offset(-26f, -28f),
        backHand = Offset(-10f, -42f),
        frontKnee = Offset(30f, 38f),
        frontFoot = Offset(42f, 82f),
        backKnee = Offset(-22f, 42f),
        backFoot = Offset(-38f, 82f),
      )
    }

    FighterAction.KICK -> {
      val progress = (f.actionTimer / MoveCatalog.kick.totalDuration).coerceIn(0f, 1f)
      val ext = if (progress < 0.28f) progress / 0.28f else if (progress < 0.62f) 1f else 1f - (progress - 0.62f) / 0.38f
      Pose2D(
        hipY = -84f,
        torsoLean = 8f - ext * 26f,
        headOffsetX = -6f * ext,
        headOffsetY = -72f,
        frontElbow = Offset(12f, -34f),
        frontHand = Offset(28f, -54f),
        backElbow = Offset(-34f, -22f),
        backHand = Offset(-52f, -12f),
        frontKnee = Offset(24f + ext * 44f, 20f - ext * 48f),
        frontFoot = Offset(34f + ext * 98f, 82f - ext * 116f),
        backKnee = Offset(-8f, 42f),
        backFoot = Offset(-14f, 84f),
      )
    }

    FighterAction.CROUCH_KICK -> {
      val progress = (f.actionTimer / MoveCatalog.crouchKick.totalDuration).coerceIn(0f, 1f)
      val ext = if (progress < 0.28f) progress / 0.28f else if (progress < 0.66f) 1f else 1f - (progress - 0.66f) / 0.34f
      Pose2D(
        hipY = -44f,
        torsoLean = -14f * ext,
        headOffsetY = -64f,
        frontElbow = Offset(-8f, -20f),
        frontHand = Offset(-24f, 24f),
        backElbow = Offset(10f, -28f),
        backHand = Offset(28f, -44f),
        frontKnee = Offset(28f + ext * 40f, 20f),
        frontFoot = Offset(34f + ext * 92f, 36f),
        backKnee = Offset(-18f, 24f),
        backFoot = Offset(-30f, 44f),
      )
    }

    FighterAction.JUMP_KICK -> Pose2D(
      hipY = -84f,
      torsoLean = -18f,
      headOffsetX = -6f,
      headOffsetY = -70f,
      frontElbow = Offset(20f, -32f),
      frontHand = Offset(44f, -46f),
      backElbow = Offset(-32f, -24f),
      backHand = Offset(-50f, -10f),
      frontKnee = Offset(62f, -6f),
      frontFoot = Offset(122f, -14f),
      backKnee = Offset(-26f, 26f),
      backFoot = Offset(-48f, 52f),
    )

    FighterAction.SPECIAL -> {
      val progress = (f.actionTimer / MoveCatalog.special.totalDuration).coerceIn(0f, 1f)
      val ext = if (progress < 0.24f) progress / 0.24f else if (progress < 0.65f) 1f else 1f - (progress - 0.65f) / 0.35f
      Pose2D(
        hipY = -80f,
        torsoLean = 22f + ext * 16f,
        headOffsetY = -70f,
        frontElbow = Offset(36f + ext * 38f, -42f),
        frontHand = Offset(60f + ext * 70f, -44f),
        backElbow = Offset(-28f, -34f),
        backHand = Offset(-52f, -26f),
        frontKnee = Offset(42f, 32f),
        frontFoot = Offset(58f, 80f),
        backKnee = Offset(-36f, 38f),
        backFoot = Offset(-64f, 80f),
        specialGlow = 1f,
      )
    }

    FighterAction.HITSTUN -> Pose2D(
      hipY = -80f,
      torsoLean = -24f,
      headOffsetX = -10f,
      headOffsetY = -68f,
      frontElbow = Offset(8f, -34f),
      frontHand = Offset(20f, -54f),
      backElbow = Offset(-26f, -38f),
      backHand = Offset(-42f, -58f),
      frontKnee = Offset(14f, 40f),
      frontFoot = Offset(18f, 80f),
      backKnee = Offset(-28f, 40f),
      backFoot = Offset(-44f, 80f),
    )

    FighterAction.KNOCKDOWN -> Pose2D(
      hipY = -20f,
      torsoLean = -52f,
      headOffsetX = -30f,
      headOffsetY = -12f,
      frontElbow = Offset(-18f, -12f),
      frontHand = Offset(-6f, 14f),
      backElbow = Offset(-66f, -8f),
      backHand = Offset(-92f, 6f),
      frontKnee = Offset(34f, 4f),
      frontFoot = Offset(68f, 16f),
      backKnee = Offset(24f, 10f),
      backFoot = Offset(58f, 18f),
    )

    FighterAction.VICTORY -> {
      val sway = sin(t * 3.5f) * 3f
      Pose2D(
        hipY = -84f,
        torsoLean = 2f,
        headOffsetY = -74f,
        frontElbow = Offset(24f, -74f + sway),
        frontHand = Offset(28f, -118f + sway),
        backElbow = Offset(-24f, -32f),
        backHand = Offset(-32f, -6f),
        frontKnee = Offset(20f, 42f),
        frontFoot = Offset(26f, 84f),
        backKnee = Offset(-20f, 42f),
        backFoot = Offset(-26f, 84f),
      )
    }
  }
}
