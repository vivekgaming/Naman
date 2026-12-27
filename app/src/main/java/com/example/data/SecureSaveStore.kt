package com.example.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey

/**
 * Pure encoding/verification logic separated from Android Keystore for JVM unit testing.
 */
object SaveCodec {
  private const val VERSION = "v1"
  private const val MAX_STAGES = 5

  fun encodePayload(data: SaveData): String {
    val stars = data.starsByStage.entries
      .filter { it.key in 1..MAX_STAGES && it.value in 0..3 }
      .sortedBy { it.key }
      .joinToString(",") { "${it.key}:${it.value}" }
    val clampedStage = data.highestUnlockedStage.coerceIn(1, MAX_STAGES)
    val clampedWins = data.totalWins.coerceAtLeast(0)
    val clampedCombo = data.bestCombo.coerceAtLeast(0)
    val soundFlag = if (data.soundEnabled) 1 else 0
    return "$VERSION|$clampedStage|$clampedWins|$clampedCombo|$soundFlag|$stars"
  }

  fun decodePayload(payload: String): SaveData? {
    val parts = payload.split("|")
    if (parts.size != 6 || parts[0] != VERSION) return null
    val highestStage = parts[1].toIntOrNull() ?: return null
    val totalWins = parts[2].toIntOrNull() ?: return null
    val bestCombo = parts[3].toIntOrNull() ?: return null
    val soundFlag = parts[4].toIntOrNull() ?: return null

    if (highestStage !in 1..MAX_STAGES) return null
    if (totalWins < 0 || totalWins > 100_000) return null
    if (bestCombo < 0 || bestCombo > 500) return null
    if (soundFlag != 0 && soundFlag != 1) return null

    val starsMap = mutableMapOf<Int, Int>()
    if (parts[5].isNotEmpty()) {
      for (entry in parts[5].split(",")) {
        val kv = entry.split(":")
        if (kv.size != 2) return null
        val stageId = kv[0].toIntOrNull() ?: return null
        val stars = kv[1].toIntOrNull() ?: return null
        if (stageId !in 1..MAX_STAGES || stars !in 0..3) return null
        starsMap[stageId] = stars
      }
    }

    return SaveData(
      highestUnlockedStage = highestStage,
      starsByStage = starsMap,
      bestCombo = bestCombo,
      totalWins = totalWins,
      soundEnabled = soundFlag == 1,
    )
  }

  fun computeHmac(payload: String, macFactory: () -> Mac): ByteArray {
    val mac = macFactory()
    return mac.doFinal(payload.toByteArray(StandardCharsets.UTF_8))
  }

  fun verifyAndDecode(
    payload: String,
    expectedSignature: ByteArray,
    macFactory: () -> Mac,
  ): SaveData? {
    return runCatching {
      val actual = computeHmac(payload, macFactory)
      if (!MessageDigest.isEqual(actual, expectedSignature)) return null
      decodePayload(payload)
    }.getOrNull()
  }
}

/**
 * Tamper-protected offline save storage backed by an Android Keystore HMAC-SHA256 key.
 * Detects external edits to SharedPreferences XML and resets cleanly if tampered.
 */
class SecureSaveStore(context: Context) {
  private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  private fun getOrCreateKey(): SecretKey? {
    return runCatching {
      val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
      val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
      if (existing != null) return existing

      val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, ANDROID_KEYSTORE)
      val spec = KeyGenParameterSpec.Builder(
        KEY_ALIAS,
        KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY,
      ).build()
      keyGenerator.init(spec)
      keyGenerator.generateKey()
    }.getOrNull()
  }

  private fun createMac(key: SecretKey): Mac {
    return Mac.getInstance(HMAC_ALGO).apply { init(key) }
  }

  fun load(): SaveLoadResult {
    val payload = prefs.getString(KEY_PAYLOAD, null)
    val signatureB64 = prefs.getString(KEY_SIGNATURE, null)

    if (payload == null && signatureB64 == null) {
      return SaveLoadResult(SaveData(), integrityFailed = false)
    }

    if (payload.isNullOrEmpty() || signatureB64.isNullOrEmpty()) {
      clear()
      return SaveLoadResult(SaveData(), integrityFailed = true)
    }

    val key = getOrCreateKey() ?: return SaveLoadResult(
      SaveCodec.decodePayload(payload) ?: SaveData(),
      integrityFailed = false,
    )

    val signatureBytes = runCatching {
      Base64.decode(signatureB64, Base64.NO_WRAP)
    }.getOrNull()

    if (signatureBytes == null) {
      clear()
      return SaveLoadResult(SaveData(), integrityFailed = true)
    }

    val decoded = SaveCodec.verifyAndDecode(payload, signatureBytes) { createMac(key) }
    return if (decoded != null) {
      SaveLoadResult(decoded, integrityFailed = false)
    } else {
      clear()
      SaveLoadResult(SaveData(), integrityFailed = true)
    }
  }

  fun save(data: SaveData) {
    val payload = SaveCodec.encodePayload(data)
    val key = getOrCreateKey()
    val signatureB64 = if (key != null) {
      val sig = SaveCodec.computeHmac(payload) { createMac(key) }
      Base64.encodeToString(sig, Base64.NO_WRAP)
    } else {
      ""
    }
    prefs.edit()
      .putString(KEY_PAYLOAD, payload)
      .putString(KEY_SIGNATURE, signatureB64)
      .apply()
  }

  fun clear() {
    prefs.edit()
      .remove(KEY_PAYLOAD)
      .remove(KEY_SIGNATURE)
      .apply()
  }

  companion object {
    private const val PREFS_NAME = "duskblade_secure_save"
    private const val KEY_PAYLOAD = "save_payload"
    private const val KEY_SIGNATURE = "save_hmac"
    private const val KEY_ALIAS = "duskblade_save_hmac_v1"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val HMAC_ALGO = "HmacSHA256"
  }
}
