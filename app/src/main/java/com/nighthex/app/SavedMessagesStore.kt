package com.nighthex.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import java.security.KeyStore
import java.time.Duration
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

object SavedMessagesStore {
    private const val PREFS = "nighthex_saved_messages"
    private const val ENTRY = "encrypted_messages"
    private const val KEY_ALIAS = "nighthex_saved_messages_key"
    private const val LAST_CLEANUP_DAY = "last_tehran_cleanup_day"
    private val TEHRAN_ZONE: ZoneId = ZoneId.of("Asia/Tehran")

    internal fun millisUntilNextTehranMidnight(
        now: ZonedDateTime = ZonedDateTime.now(TEHRAN_ZONE)
    ): Long {
        val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay(TEHRAN_ZONE)
        return Duration.between(now, nextMidnight).toMillis().coerceAtLeast(1L)
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    fun load(context: Context): List<String> {
        val packedText = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(ENTRY, null) ?: return emptyList()
        return try {
            val packed = Base64.decode(packedText, Base64.NO_WRAP)
            if (packed.size <= 12) return emptyList()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                key(),
                GCMParameterSpec(128, packed.copyOfRange(0, 12))
            )
            val json = String(cipher.doFinal(packed.copyOfRange(12, packed.size)), Charsets.UTF_8)
            val array = JSONArray(json)
            buildList {
                for (i in 0 until array.length()) add(array.getString(i))
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /** Clears local saved messages once the Tehran calendar day changes. */
    fun clearForNewTehranDay(context: Context): Boolean {
        val today = java.time.LocalDate.now(TEHRAN_ZONE).toString()
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val previousDay = prefs.getString(LAST_CLEANUP_DAY, null)
        if (previousDay == null) {
            prefs.edit().putString(LAST_CLEANUP_DAY, today).apply()
            return false
        }
        if (previousDay == today) return false
        prefs.edit()
            .remove(ENTRY)
            .putString(LAST_CLEANUP_DAY, today)
            .apply()
        return true
    }

    fun save(context: Context, messages: List<String>) {
        try {
            val array = JSONArray()
            messages.forEach { array.put(it) }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key())
            val packed = cipher.iv + cipher.doFinal(array.toString().toByteArray(Charsets.UTF_8))
            val encoded = Base64.encodeToString(packed, Base64.NO_WRAP)
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(ENTRY, encoded).apply()
        } catch (_: Exception) {
            // Do not fall back to storing private notes as plaintext.
        }
    }
}
