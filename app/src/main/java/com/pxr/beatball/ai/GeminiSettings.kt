package com.pxr.beatball.ai

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

internal class GeminiSettings(context: Context) {
    private val prefs = context.getSharedPreferences("gemini_settings", Context.MODE_PRIVATE)
    val model: String get() = prefs.getString("model", null) ?: DEFAULT_MODEL
    val hasKey: Boolean get() = prefs.contains("ciphertext")

    fun readKey(): String? = try {
        decryptKey()
    } catch (e: Exception) {
        throw GeminiPlanner.RequestError(GeminiPlanner.Failure.STORAGE)
    }

    private fun decryptKey(): String? {
        val encrypted = prefs.getString("ciphertext", null) ?: return null
        val iv = requireNotNull(prefs.getString("iv", null))
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, keyStore().getKey(ALIAS, null) as SecretKey,
            GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)))
        return cipher.doFinal(Base64.decode(encrypted, Base64.NO_WRAP)).toString(Charsets.UTF_8)
    }

    fun save(model: String, replacement: String) {
        require(MODEL_PATTERN.matches(model))
        if (replacement.isNotEmpty() && !canSendKey(replacement)) {
            throw GeminiPlanner.RequestError(GeminiPlanner.Failure.FORMAT)
        }
        val editor = prefs.edit().putString("model", model)
        if (replacement.isNotEmpty()) {
            val store = keyStore()
            val key = store.getKey(ALIAS, null) as? SecretKey ?: KeyGenerator
                .getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
                    init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .build())
                    generateKey()
                }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key)
            editor.putString("ciphertext", Base64.encodeToString(cipher.doFinal(replacement.toByteArray()), Base64.NO_WRAP))
            editor.putString("iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
        }
        check(editor.commit())
    }

    fun clearKey() {
        check(prefs.edit().remove("ciphertext").remove("iv").commit())
    }

    private fun keyStore() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    companion object {
        const val DEFAULT_MODEL = "gemini-3.5-flash-lite"
        fun normalizeKey(value: String): String = value
            .filterNot { it.isWhitespace() || it in '\u200B'..'\u200F' || it == '\uFEFF' }
            .removeSurrounding("\"").removeSurrounding("'")

        // Let Google validate the credential format. Only enforce safe HTTP header characters here.
        fun canSendKey(value: String): Boolean =
            value.isNotEmpty() && value.length <= 4096 && value.all { it in '!'..'~' }
        val MODEL_PATTERN = Regex("gemini-[a-z0-9][a-z0-9.-]{1,79}")
        private const val ALIAS = "beatball-gemini-api"
    }
}
