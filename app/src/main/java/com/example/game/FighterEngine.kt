package com.example.game

import com.example.data.StageConfig
import com.example.data.StageTaskType
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure deterministic 60 FPS fighting game simulation engine with no Android UI dependencies.
 * Drives physics, hitboxes, input buffering, combo tracking, fair AI, particles, and round flow.
 */
class FighterEngine(
  var stage: StageConfig,
  private val onSound: (SoundEvent) -> Unit = {},
  private val rng: Random = Random(1337),
) {
  var phase: MatchPhase = MatchPhase.ROUND_INTRO
    private set
  var roundNumber: Int = 1
    private set
  var playerRoundsWon: Int = 0
    private set
  var enemyRoundsWon: Int = 0
    private set
  var roundTimer: Float = stage.roundDurationSeconds.toFloat()
    private set
  var phaseTimer: Float = 1.45f
    private set
  var bannerText: String = "ROUND 1"
    private set
  var hitstopTimer: Float = 0f
    private set
  var shakeTimer: Float = 0f
    private set
  var shakeIntensity: Float = 0f
    private set
  var matchElapsedSeconds: Float = 0f
    private set
  var specialsLandedByPlayer: Int = 0
    private set
  var blocksByPlayer: Int = 0
    private set
  var bestComboByPlayer: Int = 0
    private set
  var matchResult: MatchResult? = null
    private set

  var player: FighterState = createFighter(isPlayer = true, maxHp = PLAYER_MAX_HP)
    private set
  var enemy: FighterState = createFighter(isPlayer = false, maxHp = stage.opponentMaxHp)
    private set

  val particles = mutableListOf<ParticleFx>()
  val rings = mutableListOf<ShockRingFx>()
  val floatingTexts = mutableListOf<FloatingTextFx>()
  val swingArcs = mutableListOf<SwingArcFx>()

  // Input buffer so taps right before an action ends feel silky-smooth
  private var bufferedAttack: AttackButton? = null
  private var bufferTimer: Float = 0f

  // AI state
  private var aiDecisionTimer: Float = 0.5f
  private var aiWalkDir: Int = 0 // -1 left, 0 stand, 1 right
  private var aiBlocking: Boolean = false
  private var aiCrouching: Boolean = false
  private var aiBlockHoldTimer: Float = 0f
  private var roundIntroGongPlayed: Boolean = false

  init {
    resetMatch(stage)
  }

  fun resetMatch(newStage: StageConfig = stage) {
    stage = newStage
    roundNumber = 1
    playerRoundsWon = 0
    enemyRoundsWon = 0
    matchElapsedSeconds = 0f
    specialsLandedByPlayer = 0
    blocksByPlayer = 0
    bestComboByPlayer = 0
    matchResult = null
    startRound(1)
  }

  private fun startRound(number: Int) {
    roundNumber = number
    roundTimer = stage.roundDurationSeconds.toFloat()
    phase = MatchPhase.ROUND_INTRO
    phaseTimer = 1.45f
    bannerText = "ROUND $number"
    roundIntroGongPlayed = false
    hitstopTimer = 0f
    shakeTimer = 0f
    shakeIntensity = 0f
    bufferedAttack = null
    bufferTimer = 0f
    aiDecisionTimer = 0.6f
    aiWalkDir = 0
    aiBlocking = false
    aiCrouching = false
    aiBlockHoldTimer = 0f

    player = createFighter(isPlayer = true, maxHp = PLAYER_MAX_HP)
    enemy = createFighter(isPlayer = false, maxHp = stage.opponentMaxHp)
    particles.clear()
    rings.clear()
    floatingTexts.clear()
    swingArcs.clear()
  }

  private fun createFighter(isPlayer: Boolean, maxHp: Float): FighterState {
    val startX = if (isPlayer) 390f else 890f
    val facing = isPlayer
    val scarf = MutableList(6) { idx ->
      val offset = if (facing) -idx * 14f else idx * 14f
      ScarfNode(startX + offset, ArenaBounds.FLOOR_Y - 156f)
    }
    return FighterState(
      isPlayer = isPlayer,
      x = startX,
      y = ArenaBounds.FLOOR_Y,
      facingRight = facing,
      maxHp = maxHp,
      hp = maxHp,
      ghostHp = maxHp,
      energy = if (isPlayer) 20f else 10f,
      scarf = scarf,
    )
  }

  fun queueBufferedButton(button: AttackButton) {
    bufferedAttack = button
    bufferTimer = INPUT_BUFFER_WINDOW
  }

  fun step(dtRaw: Float, input: ControlInput) {
    val dt = dtRaw.coerceIn(0f, 0.05f)
    if (dt <= 0f) return

    updateEffects(dt)

    if (shakeTimer > 0f) {
      shakeTimer = (shakeTimer - dt).coerceAtLeast(0f)
    }

    // Smooth ghost health bar drain even during hitstop
    drainGhostHp(player, dt)
    drainGhostHp(enemy, dt)

    if (hitstopTimer > 0f) {
      hitstopTimer = (hitstopTimer - dt).coerceAtLeast(0f)
      return
    }

    if (bufferTimer > 0f) {
      bufferTimer = (bufferTimer - dt).coerceAtLeast(0f)
      if (bufferTimer == 0f) bufferedAttack = null
    }

    // Record fresh edge-triggered button presses into buffer
    if (input.specialPressed) queueBufferedButton(AttackButton.SPECIAL)
    else if (input.kickPressed) queueBufferedButton(AttackButton.KICK)
    else if (input.punchPressed) queueBufferedButton(AttackButton.PUNCH)
    else if (input.jumpPressed) queueBufferedButton(AttackButton.JUMP)

    when (phase) {
      MatchPhase.ROUND_INTRO -> {
        phaseTimer -= dt
        player.animClock += dt
        enemy.animClock += dt
        updateScarf(player, dt)
        updateScarf(enemy, dt)
        if (!roundIntroGongPlayed && phaseTimer < 0.72f) {
          bannerText = "FIGHT!"
          roundIntroGongPlayed = true
          onSound(SoundEvent.GONG)
        }
        if (phaseTimer <= 0f) {
          phase = MatchPhase.FIGHTING
          bannerText = ""
        }
      }

      MatchPhase.FIGHTING -> {
        matchElapsedSeconds += dt
        roundTimer = (roundTimer - dt).coerceAtLeast(0f)

        updateFacing(player, enemy)
        updateFacing(enemy, player)

        val aiInput = computeAiInput(dt)
        updateFighter(player, input, useBuffer = true, dt = dt)
        updateFighter(enemy, aiInput, useBuffer = false, dt = dt)

        resolveBodySeparation()
        resolveAttackHit(attacker = player, defender = enemy)
        resolveAttackHit(attacker = enemy, defender = player)

        updateScarf(player, dt)
        updateScarf(enemy, dt)

        checkRoundOutcome()
      }

      MatchPhase.ROUND_END -> {
        phaseTimer -= dt
        player.animClock += dt
        enemy.animClock += dt
        applyPhysics(player, dt)
        applyPhysics(enemy, dt)
        updateScarf(player, dt)
        updateScarf(enemy, dt)
        if (phaseTimer <= 0f) {
          if (playerRoundsWon >= stage.roundsToWin || enemyRoundsWon >= stage.roundsToWin) {
            finalizeMatch()
          } else {
            startRound(roundNumber + 1)
          }
        }
      }

      MatchPhase.MATCH_OVER -> {
        player.animClock += dt
        enemy.animClock += dt
        updateScarf(player, dt)
        updateScarf(enemy, dt)
      }
    }
  }

  private fun updateFacing(f: FighterState, other: FighterState) {
    if (!f.isAttacking && !f.isStunned && f.isGrounded) {
      f.facingRight = other.x >= f.x
    }
  }

  private fun updateFighter(
    f: FighterState,
    input: ControlInput,
    useBuffer: Boolean,
    dt: Float,
  ) {
    f.animClock += dt
    if (f.flashTimer > 0f) f.flashTimer = (f.flashTimer - dt).coerceAtLeast(0f)

    // Passive small energy trickle during active fight to keep momentum lively
    f.energy = (f.energy + 1.8f * dt).coerceAtMost(MAX_ENERGY)

    if (f.isStunned) {
      f.stunTimer -= dt
      f.vx *= (1f - 7.5f * dt).coerceAtLeast(0f)
      if (f.stunTimer <= 0f) {
        if (f.action == FighterAction.HITSTUN) {
          // Combo ended on this fighter -> reset attacker's combo count
          val attacker = if (f.isPlayer) enemy else player
          attacker.comboCount = 0
        }
        f.action = FighterAction.IDLE
        f.actionTimer = 0f
      }
      applyPhysics(f, dt)
      return
    }

    val moveSpec = MoveCatalog.forAction(f.action)
    if (moveSpec != null) {
      f.actionTimer += dt

      // Forward lunge during active frames for crisp martial-arts momentum
      if (f.actionTimer >= moveSpec.startup && f.actionTimer <= moveSpec.startup + moveSpec.active) {
        val dir = if (f.facingRight) 1f else -1f
        if (moveSpec.action == FighterAction.SPECIAL) {
          f.vx = dir * moveSpec.lungeSpeed
          if (rng.nextFloat() < 0.7f) {
            spawnParticle(
              x = f.x - dir * 18f,
              y = f.y - 95f + (rng.nextFloat() - 0.5f) * 60f,
              vx = -dir * (120f + rng.nextFloat() * 140f),
              vy = (rng.nextFloat() - 0.5f) * 80f,
              size = 5f + rng.nextFloat() * 7f,
              life = 0.28f,
              colorHex = 0xFFFFB74D,
              gravity = -40f,
            )
          }
        } else if (f.isGrounded && !f.hasConnectedThisMove) {
          f.vx = dir * moveSpec.lungeSpeed * 0.5f
        }
      } else if (f.isGrounded) {
        f.vx *= (1f - 10f * dt).coerceAtLeast(0f)
      }

      // Allow responsive cancel from punch hit into kick or special!
      val canCancel = f.action == FighterAction.PUNCH &&
        f.hasConnectedThisMove &&
        f.actionTimer >= moveSpec.startup + 0.04f

      if (canCancel) {
        val nextBtn = if (useBuffer) bufferedAttack else when {
          input.specialPressed -> AttackButton.SPECIAL
          input.kickPressed -> AttackButton.KICK
          else -> null
        }
        if (nextBtn == AttackButton.SPECIAL && f.energy >= MAX_ENERGY) {
          if (useBuffer) bufferedAttack = null
          startMove(f, FighterAction.SPECIAL)
          return
        } else if (nextBtn == AttackButton.KICK) {
          if (useBuffer) bufferedAttack = null
          startMove(f, if (input.crouch) FighterAction.CROUCH_KICK else FighterAction.KICK)
          return
        }
      }

      if (f.action == FighterAction.JUMP_KICK && f.isGrounded) {
        f.action = FighterAction.IDLE
        f.actionTimer = 0f
      } else if (f.actionTimer >= moveSpec.totalDuration) {
        f.action = if (input.crouch && f.isGrounded) FighterAction.CROUCH else FighterAction.IDLE
        f.actionTimer = 0f
        f.hasConnectedThisMove = false
      }

      applyPhysics(f, dt)
      return
    }

    // Airborne jump attack handling
    if (!f.isGrounded) {
      val airBtn = if (useBuffer) bufferedAttack else when {
        input.kickPressed || input.punchPressed -> AttackButton.KICK
        else -> null
      }
      if (airBtn == AttackButton.KICK || airBtn == AttackButton.PUNCH) {
        if (useBuffer) bufferedAttack = null
        startMove(f, FighterAction.JUMP_KICK)
      } else {
        // Gentle air drift
        val moveDir = (if (input.moveRight) 1 else 0) - (if (input.moveLeft) 1 else 0)
        f.vx += moveDir * 300f * dt
        f.vx = f.vx.coerceIn(-AIR_SPEED, AIR_SPEED)
      }
      applyPhysics(f, dt)
      return
    }

    // Grounded neutral state — check buffered or direct attack presses
    val triggerBtn = if (useBuffer) bufferedAttack else when {
      input.specialPressed -> AttackButton.SPECIAL
      input.kickPressed -> AttackButton.KICK
      input.punchPressed -> AttackButton.PUNCH
      input.jumpPressed -> AttackButton.JUMP
      else -> null
    }

    when (triggerBtn) {
      AttackButton.SPECIAL -> {
        if (f.energy >= MAX_ENERGY) {
          if (useBuffer) bufferedAttack = null
          startMove(f, FighterAction.SPECIAL)
          applyPhysics(f, dt)
          return
        } else if (useBuffer) {
          bufferedAttack = null
        }
      }
      AttackButton.KICK -> {
        if (useBuffer) bufferedAttack = null
        startMove(f, if (input.crouch) FighterAction.CROUCH_KICK else FighterAction.KICK)
        applyPhysics(f, dt)
        return
      }
      AttackButton.PUNCH -> {
        if (useBuffer) bufferedAttack = null
        startMove(f, FighterAction.PUNCH)
        applyPhysics(f, dt)
        return
      }
      AttackButton.JUMP -> {
        if (useBuffer) bufferedAttack = null
        val moveDir = (if (input.moveRight) 1 else 0) - (if (input.moveLeft) 1 else 0)
        f.vy = JUMP_VELOCITY
        f.vx = moveDir * WALK_SPEED * 0.92f
        f.y = ArenaBounds.FLOOR_Y - 2f
        f.action = FighterAction.JUMP
        f.actionTimer = 0f
        onSound(SoundEvent.WHOOSH)
        spawnDust(f.x, ArenaBounds.FLOOR_Y, 5)
        applyPhysics(f, dt)
        return
      }
      null -> Unit
    }

    // Block / Crouch / Walk
    val moveDir = (if (input.moveRight) 1 else 0) - (if (input.moveLeft) 1 else 0)
    when {
      input.block && input.crouch -> {
        f.action = FighterAction.CROUCH_BLOCK
        f.vx = 0f
      }
      input.block -> {
        f.action = FighterAction.BLOCK
        f.vx = 0f
      }
      input.crouch -> {
        f.action = FighterAction.CROUCH
        f.vx = 0f
      }
      moveDir != 0 -> {
        val movingForward = (moveDir > 0 && f.facingRight) || (moveDir < 0 && !f.facingRight)
        f.action = if (movingForward) FighterAction.WALK_FORWARD else FighterAction.WALK_BACK
        f.vx = moveDir * if (movingForward) WALK_SPEED else BACK_WALK_SPEED
      }
      else -> {
        f.action = FighterAction.IDLE
        f.vx = 0f
      }
    }

    applyPhysics(f, dt)
  }

  private fun startMove(f: FighterState, move: FighterAction) {
    f.action = move
    f.actionTimer = 0f
    f.hasConnectedThisMove = false
    val dir = if (f.facingRight) 1f else -1f

    if (move == FighterAction.SPECIAL) {
      f.energy = 0f
      onSound(SoundEvent.SPECIAL)
      rings.add(
        ShockRingFx(
          x = f.x,
          y = f.y - 102f,
          radius = 18f,
          maxRadius = 155f,
          life = 0.34f,
          maxLife = 0.34f,
          colorHex = 0xFFFFCA5A,
          strokeWidth = 9f,
        )
      )
      swingArcs.add(
        SwingArcFx(
          x = f.x + dir * 32f,
          y = f.y - 104f,
          facingRight = f.facingRight,
          radius = 148f,
          startDeg = -75f,
          sweepDeg = 145f,
          life = 0.28f,
          maxLife = 0.28f,
          colorHex = 0xFFFFA726,
          thickness = 22f,
        )
      )
    } else {
      onSound(SoundEvent.WHOOSH)
      val arcColor = if (f.isPlayer) 0xFFFFD8A8 else 0xFFFF9E9E
      when (move) {
        FighterAction.PUNCH -> swingArcs.add(
          SwingArcFx(f.x + dir * 18f, f.y - 130f, f.facingRight, 94f, -45f, 80f, 0.14f, 0.14f, arcColor, 8f)
        )
        FighterAction.KICK -> swingArcs.add(
          SwingArcFx(f.x + dir * 14f, f.y - 98f, f.facingRight, 132f, -30f, 95f, 0.18f, 0.18f, arcColor, 12f)
        )
        FighterAction.CROUCH_KICK -> swingArcs.add(
          SwingArcFx(f.x + dir * 16f, f.y - 34f, f.facingRight, 126f, 15f, 65f, 0.17f, 0.17f, arcColor, 11f)
        )
        FighterAction.JUMP_KICK -> swingArcs.add(
          SwingArcFx(f.x + dir * 16f, f.y - 84f, f.facingRight, 120f, -20f, 85f, 0.18f, 0.18f, arcColor, 11f)
        )
        else -> Unit
      }
    }
  }

  private fun applyPhysics(f: FighterState, dt: Float) {
    val wasAirborne = !f.isGrounded
    f.x += f.vx * dt
    f.y += f.vy * dt

    if (f.y < ArenaBounds.FLOOR_Y) {
      f.vy += GRAVITY * dt
    } else {
      f.y = ArenaBounds.FLOOR_Y
      f.vy = 0f
      if (wasAirborne) {
        spawnDust(f.x, ArenaBounds.FLOOR_Y, 6)
        if (f.action == FighterAction.JUMP || f.action == FighterAction.JUMP_KICK) {
          f.action = FighterAction.IDLE
          f.actionTimer = 0f
        }
      }
    }

    f.x = f.x.coerceIn(ArenaBounds.LEFT_WALL, ArenaBounds.RIGHT_WALL)
  }

  private fun resolveBodySeparation() {
    val dx = enemy.x - player.x
    val dist = abs(dx)
    val verticalGap = abs(enemy.y - player.y)
    if (dist < ArenaBounds.MIN_SEPARATION && verticalGap < 95f) {
      val overlap = (ArenaBounds.MIN_SEPARATION - dist) * 0.5f
      val pushSign = if (dx >= 0f) 1f else -1f
      player.x = (player.x - pushSign * overlap).coerceIn(ArenaBounds.LEFT_WALL, ArenaBounds.RIGHT_WALL)
      enemy.x = (enemy.x + pushSign * overlap).coerceIn(ArenaBounds.LEFT_WALL, ArenaBounds.RIGHT_WALL)
    }
  }

  private fun resolveAttackHit(attacker: FighterState, defender: FighterState) {
    if (attacker.hasConnectedThisMove) return
    val spec = MoveCatalog.forAction(attacker.action) ?: return
    if (attacker.actionTimer < spec.startup || attacker.actionTimer > spec.startup + spec.active) {
      return
    }

    val dir = if (attacker.facingRight) 1f else -1f
    val dx = (defender.x - attacker.x) * dir
    if (dx < -24f || dx > spec.reach) return

    // Vertical check so crouching ducks under high punches and jumping vaults over low sweeps
    val defBottom = defender.y
    val defTop = defender.y - if (defender.isCrouching) 105f else 180f
    val hitY = when (spec.height) {
      MoveHeight.HIGH -> attacker.y - 144f
      MoveHeight.MID -> attacker.y - 102f
      MoveHeight.LOW -> attacker.y - 34f
    }
    if (hitY < defTop - 22f || hitY > defBottom + 18f) return

    attacker.hasConnectedThisMove = true

    val canBlock = defender.isBlocking &&
      ((spec.height == MoveHeight.LOW && defender.action == FighterAction.CROUCH_BLOCK) ||
        (spec.height != MoveHeight.LOW && defender.isBlocking))

    val damageScale = if (attacker.isPlayer) 1f else stage.aiDamageScale
    val impactX = defender.x - dir * 20f
    val impactY = hitY.coerceIn(defender.y - 165f, defender.y - 24f)

    if (canBlock) {
      val chip = (spec.damage * damageScale * 0.2f).coerceAtLeast(1f)
      defender.hp = (defender.hp - chip).coerceAtLeast(0f)
      defender.action = if (defender.action == FighterAction.CROUCH_BLOCK) {
        FighterAction.BLOCKSTUN
      } else {
        FighterAction.BLOCKSTUN
      }
      defender.stunTimer = spec.blockstun
      defender.vx = dir * spec.knockbackX * 0.45f
      attacker.energy = (attacker.energy + spec.energyGainBlock).coerceAtMost(MAX_ENERGY)
      defender.energy = (defender.energy + 10f).coerceAtMost(MAX_ENERGY)
      hitstopTimer = spec.hitstop * 0.7f
      triggerShake(spec.shakePower * 0.45f, 0.08f)
      onSound(SoundEvent.BLOCK)
      if (defender.isPlayer) {
        blocksByPlayer++
      }
      spawnBlockSparks(impactX, impactY, dir)
      floatingTexts.add(
        FloatingTextFx("BLOCK", impactX, impactY - 26f, -65f, 0.55f, 0.55f, 0xFF60D8D0)
      )
    } else {
      val isCounter = defender.isAttacking && defender.actionTimer < (MoveCatalog.forAction(defender.action)?.startup ?: 0f) + 0.06f
      val rawDmg = spec.damage * damageScale * if (isCounter) 1.2f else 1f
      defender.hp = (defender.hp - rawDmg).coerceAtLeast(0f)
      defender.action = FighterAction.HITSTUN
      defender.stunTimer = spec.hitstun
      defender.flashTimer = 0.14f
      defender.vx = dir * spec.knockbackX
      if (spec.action == FighterAction.SPECIAL) {
        defender.vy = -210f
      }
      attacker.energy = (attacker.energy + spec.energyGainHit).coerceAtMost(MAX_ENERGY)
      defender.energy = (defender.energy + 11f).coerceAtMost(MAX_ENERGY)
      attacker.comboCount++

      if (attacker.isPlayer) {
        if (attacker.comboCount > bestComboByPlayer) {
          bestComboByPlayer = attacker.comboCount
        }
        if (spec.action == FighterAction.SPECIAL) {
          specialsLandedByPlayer++
        }
      }

      hitstopTimer = spec.hitstop
      triggerShake(spec.shakePower, if (spec.action == FighterAction.SPECIAL) 0.24f else 0.12f)
      onSound(
        when (spec.action) {
          FighterAction.SPECIAL -> SoundEvent.SPECIAL
          FighterAction.PUNCH -> SoundEvent.LIGHT_HIT
          else -> SoundEvent.HEAVY_HIT
        }
      )

      spawnHitSparks(impactX, impactY, dir, heavy = spec.action != FighterAction.PUNCH)
      if (spec.action == FighterAction.SPECIAL) {
        rings.add(ShockRingFx(impactX, impactY, 16f, 180f, 0.35f, 0.35f, 0xFFFFCA5A, 10f))
        floatingTexts.add(
          FloatingTextFx("DUSK WAVE!", impactX, impactY - 46f, -72f, 0.85f, 0.85f, 0xFFFFCA5A, isBig = true)
        )
      } else if (isCounter) {
        floatingTexts.add(
          FloatingTextFx("COUNTER!", impactX, impactY - 38f, -68f, 0.65f, 0.65f, 0xFFFF6B57)
        )
      } else if (attacker.comboCount >= 2) {
        floatingTexts.add(
          FloatingTextFx("${attacker.comboCount} HIT!", impactX, impactY - 38f, -70f, 0.72f, 0.72f, 0xFFFFDA6B, isBig = attacker.comboCount >= 3)
        )
      }
    }
  }

  private fun computeAiInput(dt: Float): ControlInput {
    aiDecisionTimer -= dt
    if (aiBlockHoldTimer > 0f) {
      aiBlockHoldTimer -= dt
      if (aiBlockHoldTimer <= 0f) aiBlocking = false
    }

    val dist = abs(player.x - enemy.x)
    val playerToLeft = player.x < enemy.x

    var wantPunch = false
    var wantKick = false
    var wantSpecial = false
    var wantJump = false

    // Fair reaction check: occasionally blocks if player swings nearby
    if (player.isAttacking && dist < 210f && !aiBlocking && rng.nextFloat() < stage.aiBlockChance * dt * 2.2f) {
      aiBlocking = true
      aiBlockHoldTimer = 0.28f + rng.nextFloat() * 0.24f
    }

    if (aiDecisionTimer <= 0f) {
      aiDecisionTimer = stage.aiDecisionInterval * (0.78f + rng.nextFloat() * 0.45f)
      aiCrouching = false

      if (!aiBlocking) {
        when {
          enemy.energy >= MAX_ENERGY && dist < 225f && rng.nextFloat() < stage.aiSpecialChance -> {
            wantSpecial = true
          }
          dist > 180f -> {
            // Close distance most of the time, sometimes pause fairly
            aiWalkDir = when {
              rng.nextFloat() < 0.78f -> if (playerToLeft) -1 else 1
              rng.nextFloat() < 0.3f -> if (playerToLeft) 1 else -1
              else -> 0
            }
            if (dist > 260f && rng.nextFloat() < 0.10f) wantJump = true
          }
          dist in 90f..180f -> {
            val roll = rng.nextFloat()
            when {
              roll < stage.aiAggression * 0.55f -> wantPunch = true
              roll < stage.aiAggression -> {
                wantKick = true
                if (rng.nextFloat() < 0.28f) aiCrouching = true
              }
              roll < stage.aiAggression + 0.16f -> aiWalkDir = if (playerToLeft) 1 else -1
              else -> aiWalkDir = 0
            }
          }
          else -> {
            // Very close range
            val roll = rng.nextFloat()
            when {
              roll < stage.aiAggression * 0.65f -> wantPunch = true
              roll < stage.aiAggression -> wantKick = true
              roll < stage.aiAggression + 0.22f -> aiWalkDir = if (playerToLeft) 1 else -1
              else -> aiWalkDir = 0
            }
          }
        }
      }
    }

    return ControlInput(
      moveLeft = !aiBlocking && aiWalkDir < 0,
      moveRight = !aiBlocking && aiWalkDir > 0,
      crouch = aiCrouching,
      block = aiBlocking,
      jumpPressed = wantJump,
      punchPressed = wantPunch,
      kickPressed = wantKick,
      specialPressed = wantSpecial,
    )
  }

  private fun checkRoundOutcome() {
    val playerKo = player.hp <= 0f
    val enemyKo = enemy.hp <= 0f
    val timeUp = roundTimer <= 0f

    if (!playerKo && !enemyKo && !timeUp) return

    phase = MatchPhase.ROUND_END
    phaseTimer = 1.65f
    onSound(SoundEvent.GONG)

    if (playerKo && enemyKo) {
      bannerText = "DOUBLE K.O."
    } else if (enemyKo) {
      playerRoundsWon++
      bannerText = "K.O.!"
      enemy.action = FighterAction.KNOCKDOWN
      player.action = FighterAction.VICTORY
      rings.add(ShockRingFx(enemy.x, enemy.y - 90f, 20f, 220f, 0.55f, 0.55f, 0xFFFFCA5A, 12f))
    } else if (playerKo) {
      enemyRoundsWon++
      bannerText = "K.O.!"
      player.action = FighterAction.KNOCKDOWN
      enemy.action = FighterAction.VICTORY
      rings.add(ShockRingFx(player.x, player.y - 90f, 20f, 220f, 0.55f, 0.55f, 0xFFE63946, 12f))
    } else {
      // Time up — compare remaining health ratio fairly
      bannerText = "TIME UP"
      val pRatio = player.hp / player.maxHp
      val eRatio = enemy.hp / enemy.maxHp
      if (pRatio > eRatio) {
        playerRoundsWon++
        player.action = FighterAction.VICTORY
      } else if (eRatio > pRatio) {
        enemyRoundsWon++
        enemy.action = FighterAction.VICTORY
      }
    }
  }

  private fun finalizeMatch() {
    phase = MatchPhase.MATCH_OVER
    val won = playerRoundsWon > enemyRoundsWon
    val draw = playerRoundsWon == enemyRoundsWon
    val hpPct = ((player.hp / player.maxHp) * 100f).toInt().coerceIn(0, 100)
    val taskDone = won && isTaskSatisfied(hpPct)
    val cleanWin = won && (enemyRoundsWon == 0 || hpPct >= 50)
    val stars = when {
      !won -> 0
      taskDone && cleanWin -> 3
      taskDone || cleanWin -> 2
      else -> 1
    }
    bannerText = when {
      won -> "VICTORY"
      draw -> "DRAW"
      else -> "DEFEAT"
    }
    matchResult = MatchResult(
      playerWon = won,
      isDraw = draw,
      stageId = stage.id,
      starsEarned = stars,
      taskCompleted = taskDone,
      taskDescription = stage.task.description,
      bestCombo = bestComboByPlayer,
      clearTimeSeconds = matchElapsedSeconds,
      remainingHpPercent = hpPct,
    )
  }

  fun isTaskSatisfied(hpPct: Int = ((player.hp / player.maxHp) * 100f).toInt()): Boolean {
    return when (stage.task) {
      StageTaskType.LAND_SPECIAL -> specialsLandedByPlayer >= 1
      StageTaskType.BLOCK_ATTACKS -> blocksByPlayer >= 3
      StageTaskType.WIN_WITH_HP -> hpPct >= 40
      StageTaskType.COMBO_3 -> bestComboByPlayer >= 3
      StageTaskType.WIN_FAST -> matchElapsedSeconds <= 45f
    }
  }

  fun liveTaskProgressLabel(): String = when (stage.task) {
    StageTaskType.LAND_SPECIAL -> "${specialsLandedByPlayer.coerceAtMost(1)}/1"
    StageTaskType.BLOCK_ATTACKS -> "${blocksByPlayer.coerceAtMost(3)}/3"
    StageTaskType.WIN_WITH_HP -> "${((player.hp / player.maxHp) * 100f).toInt().coerceIn(0, 100)}%"
    StageTaskType.COMBO_3 -> "${bestComboByPlayer.coerceAtMost(3)}/3"
    StageTaskType.WIN_FAST -> "${matchElapsedSeconds.toInt()}s/45s"
  }

  private fun triggerShake(intensity: Float, duration: Float) {
    shakeIntensity = intensity.coerceAtLeast(shakeIntensity)
    shakeTimer = duration.coerceAtLeast(shakeTimer)
  }

  private fun drainGhostHp(f: FighterState, dt: Float) {
    if (f.ghostHp > f.hp) {
      f.ghostHp = (f.ghostHp - 38f * dt).coerceAtLeast(f.hp)
    } else {
      f.ghostHp = f.hp
    }
  }

  private fun updateScarf(f: FighterState, dt: Float) {
    if (f.scarf.isEmpty()) return
    val dir = if (f.facingRight) 1f else -1f
    val crouchDrop = if (f.isCrouching) 64f else 0f
    val anchorX = f.x - dir * 8f
    val anchorY = f.y - 160f + crouchDrop
    f.scarf[0].x = anchorX
    f.scarf[0].y = anchorY

    val windX = -dir * 45f - f.vx * 0.2f
    val segLen = 13f
    for (i in 1 until f.scarf.size) {
      val prev = f.scarf[i - 1]
      val node = f.scarf[i]
      val wave = sin(f.animClock * 9.5f - i * 0.85f) * 32f
      node.x += windX * dt
      node.y += (wave + 28f) * dt
      val dx = node.x - prev.x
      val dy = node.y - prev.y
      val len = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(0.001f)
      node.x = prev.x + (dx / len) * segLen
      node.y = prev.y + (dy / len) * segLen
    }
  }

  private fun spawnParticle(
    x: Float,
    y: Float,
    vx: Float,
    vy: Float,
    size: Float,
    life: Float,
    colorHex: Long,
    gravity: Float = 420f,
  ) {
    if (particles.size > 90) return
    particles.add(ParticleFx(x, y, vx, vy, life, life, size, colorHex, gravity))
  }

  private fun spawnHitSparks(x: Float, y: Float, dir: Float, heavy: Boolean) {
    val count = if (heavy) 16 else 10
    val color = if (heavy) 0xFFFFCA5A else 0xFFFFF1C9
    for (i in 0 until count) {
      val angle = (rng.nextFloat() - 0.5f) * 2.2f
      val speed = (if (heavy) 240f else 170f) + rng.nextFloat() * 280f
      spawnParticle(
        x = x,
        y = y,
        vx = dir * cos(angle) * speed,
        vy = sin(angle) * speed - 60f,
        size = (if (heavy) 5f else 3.5f) + rng.nextFloat() * 4f,
        life = 0.25f + rng.nextFloat() * 0.2f,
        colorHex = if (i % 3 == 0) 0xFFFF5C57 else color,
        gravity = 380f,
      )
    }
    rings.add(ShockRingFx(x, y, 8f, if (heavy) 95f else 62f, 0.22f, 0.22f, color, if (heavy) 6f else 4f))
  }

  private fun spawnBlockSparks(x: Float, y: Float, dir: Float) {
    for (i in 0 until 8) {
      val angle = (rng.nextFloat() - 0.5f) * 2.6f
      val speed = 150f + rng.nextFloat() * 190f
      spawnParticle(
        x = x,
        y = y,
        vx = -dir * cos(angle) * speed * 0.7f,
        vy = sin(angle) * speed - 40f,
        size = 3.5f + rng.nextFloat() * 3f,
        life = 0.20f + rng.nextFloat() * 0.14f,
        colorHex = 0xFF7BE8DF,
        gravity = 260f,
      )
    }
    rings.add(ShockRingFx(x, y, 6f, 52f, 0.18f, 0.18f, 0xFF7BE8DF, 4f))
  }

  private fun spawnDust(x: Float, y: Float, count: Int) {
    for (i in 0 until count) {
      spawnParticle(
        x = x + (rng.nextFloat() - 0.5f) * 32f,
        y = y - 4f,
        vx = (rng.nextFloat() - 0.5f) * 140f,
        vy = -40f - rng.nextFloat() * 65f,
        size = 7f + rng.nextFloat() * 7f,
        life = 0.30f + rng.nextFloat() * 0.22f,
        colorHex = 0x88D9CFC1,
        gravity = -20f,
      )
    }
  }

  private fun updateEffects(dt: Float) {
    var i = particles.lastIndex
    while (i >= 0) {
      val p = particles[i]
      p.life -= dt
      if (p.life <= 0f) {
        particles.removeAt(i)
      } else {
        p.x += p.vx * dt
        p.y += p.vy * dt
        p.vy += p.gravity * dt
      }
      i--
    }

    var r = rings.lastIndex
    while (r >= 0) {
      val ring = rings[r]
      ring.life -= dt
      if (ring.life <= 0f) {
        rings.removeAt(r)
      } else {
        val progress = 1f - (ring.life / ring.maxLife)
        ring.radius = ring.maxRadius * (1f - (1f - progress) * (1f - progress))
      }
      r--
    }

    var t = floatingTexts.lastIndex
    while (t >= 0) {
      val ft = floatingTexts[t]
      ft.life -= dt
      if (ft.life <= 0f) {
        floatingTexts.removeAt(t)
      } else {
        ft.y += ft.vy * dt
        ft.vy *= (1f - 3f * dt).coerceAtLeast(0f)
      }
      t--
    }

    var a = swingArcs.lastIndex
    while (a >= 0) {
      val arc = swingArcs[a]
      arc.life -= dt
      if (arc.life <= 0f) {
        swingArcs.removeAt(a)
      }
      a--
    }
  }

  companion object {
    const val PLAYER_MAX_HP = 100f
    const val MAX_ENERGY = 100f
    private const val GRAVITY = 2150f
    private const val JUMP_VELOCITY = -790f
    private const val WALK_SPEED = 360f
    private const val BACK_WALK_SPEED = 295f
    private const val AIR_SPEED = 300f
    private const val INPUT_BUFFER_WINDOW = 0.15f
  }
}
