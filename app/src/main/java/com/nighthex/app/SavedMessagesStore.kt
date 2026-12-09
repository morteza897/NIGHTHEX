package com.nighthex.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

object SavedMessagesStore {
    private const val PREFS = "nighthex_saved_messages"
    private const val ENTRY_PREFIX = "encrypted_messages_"
    private const val KEY_ALIAS_PREFIX = "nighthex_saved_messages_key_"
    private const val LEGACY_ENTRY = "encrypted_messages"
    private const val LEGACY_KEY_ALIAS = "nighthex_saved_messages_key"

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
    private fun migrateLegacyData(context: Context, accountId: String): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val suffix = accountStorageSuffix(accountId)
        val targetKey = ENTRY_PREFIX + suffix
        // Once this account has a Tehran-day marker, legacy migration has already
        // been considered. Never resurrect legacy ciphertext after a daily purge.
        if (prefs.contains("last_tehran_cleanup_day_" + suffix)) return true
        if (prefs.contains(targetKey)) return true
        if (prefs.all.keys.any { it.startsWith(ENTRY_PREFIX) && it != LEGACY_ENTRY }) return true

        val legacyText = prefs.getString(LEGACY_ENTRY, null)
        if (legacyText == null) return true
        return try {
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
                val committed = prefs.edit()
                    .putString(targetKey, Base64.encodeToString(encrypted, Base64.NO_WRAP))
                    .remove(LEGACY_ENTRY)
                    .remove("last_tehran_cleanup_day")
                    .commit()
                if (committed) {
                    runCatching {
                        KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
                            .deleteEntry(LEGACY_KEY_ALIAS)
                    }
                }
                committed
            } catch (_: Exception) {
                // Preserve old ciphertext and key if authenticated migration fails.
                false
            }
        }

    private fun decryptMessages(packedText: String, accountId: String): List<String>? {
        return try {
            val packed = Base64.decode(packedText, Base64.NO_WRAP)
            if (packed.size <= 12) {
                null
            } else {
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(
                    Cipher.DECRYPT_MODE,
                    key(accountId),
                    GCMParameterSpec(128, packed.copyOfRange(0, 12))
                )
                val json = String(
                    cipher.doFinal(packed.copyOfRange(12, packed.size)),
                    Charsets.UTF_8
                )
                val array = JSONArray(json)
                buildList {
                    for (i in 0 until array.length()) add(array.getString(i))
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Clears this account's encrypted saved-message cache once the Tehran calendar day changes.
     * The first observation only initializes the day marker, preserving existing installations.
     */
    fun clearIfTehranDayChanged(context: Context, accountId: String, nowMillis: Long): Boolean {
        if (accountId.isBlank()) return false
        val suffix = accountStorageSuffix(accountId)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val marker = "last_tehran_cleanup_day_" + suffix
        val currentDay = tehranCalendarDayKey(nowMillis)
        val previousDay = prefs.getString(marker, null)

        if (previousDay == null) {
            prefs.edit().putString(marker, currentDay).commit()
            return false
        }
        if (previousDay == currentDay) return false

        val committed = prefs.edit()
            .remove(ENTRY_PREFIX + suffix)
            .putString(marker, currentDay)
            .commit()
        if (!committed) return false

        runCatching {
            KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
                .deleteEntry(KEY_ALIAS_PREFIX + suffix)
        }
        return true
    }

    fun load(context: Context, accountId: String): List<String> {
        if (accountId.isBlank()) return emptyList()
        if (!migrateLegacyData(context, accountId)) return emptyList()
        clearIfTehranDayChanged(context, accountId, System.currentTimeMillis())
        val suffix = accountStorageSuffix(accountId)
        val packedText = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(ENTRY_PREFIX + suffix, null) ?: return emptyList()
        return decryptMessages(packedText, accountId) ?: emptyList()
    }

    fun save(context: Context, accountId: String, messages: List<String>): Boolean {
        if (accountId.isBlank()) return false
        if (!migrateLegacyData(context, accountId)) return false
        clearIfTehranDayChanged(context, accountId, System.currentTimeMillis())
        val suffix = accountStorageSuffix(accountId)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val existing = prefs.getString(ENTRY_PREFIX + suffix, null)
        if (existing != null && decryptMessages(existing, accountId) == null) return false
        return try {
            val array = JSONArray()
            messages.forEach { array.put(it) }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key(accountId))
            val packed = cipher.iv + cipher.doFinal(array.toString().toByteArray(Charsets.UTF_8))
            val encoded = Base64.encodeToString(packed, Base64.NO_WRAP)
            prefs.edit().putString(ENTRY_PREFIX + suffix, encoded).commit()
        } catch (_: Exception) {
            // Never fall back to storing private notes as plaintext.
            false
        }
    }
}
