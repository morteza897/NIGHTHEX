package com.nighthex.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import java.security.KeyStore
import java.security.MessageDigest
import java.time.Duration
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

object SavedMessagesStore {
    private const val PREFS = "nighthex_saved_messages"
    private const val ENTRY_PREFIX = "encrypted_messages_"
    private const val KEY_ALIAS_PREFIX = "nighthex_saved_messages_key_"
    private const val CLEANUP_PREFIX = "last_tehran_cleanup_day_"
    private const val LEGACY_ENTRY = "encrypted_messages"
    private const val LEGACY_KEY_ALIAS = "nighthex_saved_messages_key"
    private val TEHRAN_ZONE: ZoneId = ZoneId.of("Asia/Tehran")

    internal fun millisUntilNextTehranMidnight(
        now: ZonedDateTime = ZonedDateTime.now(TEHRAN_ZONE)
    ): Long {
        val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay(TEHRAN_ZONE)
        return Duration.between(now, nextMidnight).toMillis().coerceAtLeast(1L)
    }

    internal fun accountStorageSuffix(accountId: String): String {
        val bytes = MessageDigest.getInstance("SHA-256")
            .digest(accountId.trim().toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun keyForAlias(alias: String): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    private fun key(accountId: String): SecretKey =
        keyForAlias(KEY_ALIAS_PREFIX + accountStorageSuffix(accountId))

    /** Migrates the old encrypted single-account store to the first signed-in account. */
    private fun migrateLegacyData(context: Context, accountId: String) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val suffix = accountStorageSuffix(accountId)
        val targetKey = ENTRY_PREFIX + suffix
        if (prefs.contains(targetKey)) return
        if (prefs.all.keys.any { it.startsWith(ENTRY_PREFIX) && it != LEGACY_ENTRY }) return

        val legacyText = prefs.getString(LEGACY_ENTRY, null)
        if (legacyText != null) {
            try {
                val packed = Base64.decode(legacyText, Base64.NO_WRAP)
                require(packed.size > 12)
                val decryptor = Cipher.getInstance("AES/GCM/NoPadding")
                decryptor.init(
                    Cipher.DECRYPT_MODE,
                    keyForAlias(LEGACY_KEY_ALIAS),
                    GCMParameterSpec(128, packed.copyOfRange(0, 12))
                )
                val plaintext = decryptor.doFinal(packed.copyOfRange(12, packed.size))
                val encryptor = Cipher.getInstance("AES/GCM/NoPadding")
                encryptor.init(Cipher.ENCRYPT_MODE, key(accountId))
                val encrypted = encryptor.iv + encryptor.doFinal(plaintext)
                val editor = prefs.edit().putString(targetKey, Base64.encodeToString(encrypted, Base64.NO_WRAP))
                prefs.getString("last_tehran_cleanup_day", null)?.let {
                    editor.putString(CLEANUP_PREFIX + suffix, it)
                }
                editor.remove(LEGACY_ENTRY).remove("last_tehran_cleanup_day").apply()
                runCatching {
                    KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(LEGACY_KEY_ALIAS)
                }
            } catch (_: Exception) {
                // Preserve old ciphertext and key if authenticated migration fails.
            }
        } else {
            prefs.getString("last_tehran_cleanup_day", null)?.let {
                prefs.edit().putString(CLEANUP_PREFIX + suffix, it)
                    .remove("last_tehran_cleanup_day").apply()
            }
        }
    }

    fun load(context: Context, accountId: String): List<String> {
        if (accountId.isBlank()) return emptyList()
        migrateLegacyData(context, accountId)
        val suffix = accountStorageSuffix(accountId)
        val packedText = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(ENTRY_PREFIX + suffix, null) ?: return emptyList()
        return try {
            val packed = Base64.decode(packedText, Base64.NO_WRAP)
            if (packed.size <= 12) return emptyList()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                key(accountId),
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

    /** Clears this account's local saved messages when the Tehran calendar day changes. */
    fun clearForNewTehranDay(context: Context, accountId: String): Boolean {
        if (accountId.isBlank()) return false
        migrateLegacyData(context, accountId)
        val suffix = accountStorageSuffix(accountId)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val dayKey = CLEANUP_PREFIX + suffix
        val previousDay = prefs.getString(dayKey, null)
        val today = java.time.LocalDate.now(TEHRAN_ZONE).toString()
        if (previousDay == null) {
            prefs.edit().putString(dayKey, today).apply()
            return false
        }
        if (previousDay == today) return false
        prefs.edit()
            .remove(ENTRY_PREFIX + suffix)
            .putString(dayKey, today)
            .apply()
        return true
    }

    fun save(context: Context, accountId: String, messages: List<String>) {
        if (accountId.isBlank()) return
        migrateLegacyData(context, accountId)
        try {
            val suffix = accountStorageSuffix(accountId)
            val array = JSONArray()
            messages.forEach { array.put(it) }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key(accountId))
            val packed = cipher.iv + cipher.doFinal(array.toString().toByteArray(Charsets.UTF_8))
            val encoded = Base64.encodeToString(packed, Base64.NO_WRAP)
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(ENTRY_PREFIX + suffix, encoded).apply()
        } catch (_: Exception) {
            // Never fall back to storing private notes as plaintext.
        }
    }
}
