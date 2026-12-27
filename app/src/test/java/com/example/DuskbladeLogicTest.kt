package com.example

import com.example.data.SaveCodec
import com.example.data.SaveData
import com.example.data.StageCatalog
import com.example.game.ArenaBounds
import com.example.game.ControlInput
import com.example.game.FighterAction
import com.example.game.FighterEngine
import com.example.game.MatchPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

class DuskbladeLogicTest {

  private fun testMac(): Mac {
    val key = SecretKeySpec("duskblade-test-hmac-key-32-bytes".toByteArray(), "HmacSHA256")
    return Mac.getInstance("HmacSHA256").apply { init(key) }
  }

  @Test
  fun saveCodec_validRoundTripAndHmacVerify() {
    val original = SaveData(
      highestUnlockedStage = 3,
      starsByStage = mapOf(1 to 3, 2 to 2),
      bestCombo = 4,
      totalWins = 5,
      soundEnabled = false,
    )
    val payload = SaveCodec.encodePayload(original)
    val signature = SaveCodec.computeHmac(payload, ::testMac)
    val decoded = SaveCodec.verifyAndDecode(payload, signature, ::testMac)

    assertNotNull(decoded)
    assertEquals(original, decoded)
  }

  @Test
  fun saveCodec_detectsTamperedPayload() {
    val original = SaveData(highestUnlockedStage = 1, starsByStage = mapOf(1 to 1))
    val payload = SaveCodec.encodePayload(original)
    val signature = SaveCodec.computeHmac(payload, ::testMac)

    // Attacker edits stage unlock from 1 to 5 without valid HMAC key
    val tampered = payload.replace("v1|1|", "v1|5|")
    val result = SaveCodec.verifyAndDecode(tampered, signature, ::testMac)
    assertNull(result)
  }

  @Test
  fun saveCodec_rejectsOutOfBoundsStars() {
    assertNull(SaveCodec.decodePayload("v1|2|1|2|1|1:9"))
    assertNull(SaveCodec.decodePayload("v1|99|1|2|1|1:3"))
  }

  @Test
  fun fighterEngine_transitionsFromIntroToFighting() {
    val engine = FighterEngine(StageCatalog.byId(1))
    assertEquals(MatchPhase.ROUND_INTRO, engine.phase)
    repeat(120) {
      engine.step(1f / 60f, ControlInput())
    }
    assertEquals(MatchPhase.FIGHTING, engine.phase)
  }

  @Test
  fun fighterEngine_playerWalksAndRespectsBounds() {
    val engine = FighterEngine(StageCatalog.byId(1))
    repeat(120) { engine.step(1f / 60f, ControlInput()) }

    val startX = engine.player.x
    repeat(20) { engine.step(1f / 60f, ControlInput(moveRight = true)) }
    assertTrue(engine.player.x > startX)

    // Push hard left to confirm left wall clamp
    repeat(180) { engine.step(1f / 60f, ControlInput(moveLeft = true)) }
    assertTrue(engine.player.x >= ArenaBounds.LEFT_WALL - 0.1f)
  }

  @Test
  fun fighterEngine_jumpAndGravityLandOnFloor() {
    val engine = FighterEngine(StageCatalog.byId(1))
    repeat(120) { engine.step(1f / 60f, ControlInput()) }

    engine.step(1f / 60f, ControlInput(jumpPressed = true))
    assertTrue(engine.player.y < ArenaBounds.FLOOR_Y)

    repeat(90) { engine.step(1f / 60f, ControlInput()) }
    assertEquals(ArenaBounds.FLOOR_Y, engine.player.y, 0.5f)
  }

  @Test
  fun fighterEngine_punchHitReducesEnemyHpAndBuildsEnergy() {
    val engine = FighterEngine(StageCatalog.byId(1))
    repeat(120) { engine.step(1f / 60f, ControlInput()) }

    // Walk into melee range
    repeat(90) {
      if (engine.enemy.x - engine.player.x > 110f) {
        engine.step(1f / 60f, ControlInput(moveRight = true))
      } else {
        engine.step(1f / 60f, ControlInput())
      }
    }

    val enemyHpBefore = engine.enemy.hp
    val playerEnergyBefore = engine.player.energy
    engine.step(1f / 60f, ControlInput(punchPressed = true))
    assertEquals(FighterAction.PUNCH, engine.player.action)

    repeat(25) { engine.step(1f / 60f, ControlInput()) }
    // Either connected cleanly (HP dropped & energy gained) or AI blocked (chip HP dropped & energy gained)
    assertTrue("Expected enemy HP to drop after melee punch", engine.enemy.hp < enemyHpBefore)
    assertTrue("Expected player energy to increase", engine.player.energy > playerEnergyBefore)
  }

  @Test
  fun fighterEngine_specialActivatesOnlyAtFullEnergy() {
    val engine = FighterEngine(StageCatalog.byId(1))
    repeat(120) { engine.step(1f / 60f, ControlInput()) }

    // Below 100 energy -> special should NOT trigger
    engine.player.energy = 60f
    engine.step(1f / 60f, ControlInput(specialPressed = true))
    assertTrue(engine.player.action != FighterAction.SPECIAL)

    // At 100 energy -> special triggers and consumes energy
    engine.player.energy = 100f
    engine.step(1f / 60f, ControlInput(specialPressed = true))
    assertEquals(FighterAction.SPECIAL, engine.player.action)
    assertEquals(0f, engine.player.energy, 0.1f)
  }
}
