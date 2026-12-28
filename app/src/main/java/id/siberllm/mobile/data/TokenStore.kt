package id.siberllm.mobile.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class TokenStore(context: Context, service: String, private val prefix: String = "") {
    private val preferences = context.getSharedPreferences(service, Context.MODE_PRIVATE)
    private val alias = if (service == "hub") "siberllm.huggingface" else "siberllm.$service"
    private val keys get() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    val saved get() = preferences.contains("ciphertext")

    fun save(token: String) {
        require(token.startsWith(prefix) && token.length > prefix.length && token.none { it.isWhitespace() })
        val key = keys.getKey(alias, null) as? SecretKey ?: KeyGenerator
            .getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
                init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256).build())
                generateKey()
            }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val encrypted = cipher.doFinal(token.toByteArray())
        check(preferences.edit().putString("ciphertext", Base64.encodeToString(encrypted, Base64.NO_WRAP))
            .putString("iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP)).commit())
    }

    fun read(): String? {
        val encoded = preferences.getString("ciphertext", null) ?: return null
        val iv = Base64.decode(preferences.getString("iv", null), Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, keys.getKey(alias, null), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(Base64.decode(encoded, Base64.NO_WRAP)), Charsets.UTF_8)
    }

    fun delete() {
        check(preferences.edit().clear().commit())
        keys.deleteEntry(alias)
    }
}


fun HubToken(context: Context) = TokenStore(context, "hub", "hf_")
fun NgrokToken(context: Context) = TokenStore(context, "ngrok")
