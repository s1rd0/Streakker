package pl.streakker.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Only a completed guest choice or an encrypted session survives a process restart. */
internal class SessionVault(context: Context, private val namespace: String) {
    private val preferences = context.getSharedPreferences("${namespace}_account", Context.MODE_PRIVATE)
    private val alias = "${namespace}_session_v1"
    private val aad = (alias + BuildConfig.SUPABASE_URL).toByteArray()
    val hasSession: Boolean get() = preferences.contains("session")
    val isGuest: Boolean get() = preferences.getBoolean("guest", false)
    val sawIntro: Boolean get() = preferences.getBoolean("introduced", false)

    fun chooseGuest() = preferences.edit {
        clear()
        putBoolean("guest", true)
        putBoolean("introduced", true)
    }

    fun clear() = preferences.edit {
        clear()
        putBoolean("introduced", true)
    }

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val old = store.getKey(alias, null) as? SecretKey
        if (old != null) return old
        val purpose = KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        val options = KeyGenParameterSpec.Builder(alias, purpose)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
            .apply { init(options) }.generateKey()
    }

    /** Encrypt off the main thread. A cancelled operation must never resurrect a signed-out user. */
    suspend fun save(session: Session) {
        val encrypted = withContext(Dispatchers.IO) {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key())
            cipher.updateAAD(aad)
            val bytes = cipher.doFinal(session.json().toString().toByteArray())
            check(cipher.iv.size == 12)
            Base64.encodeToString(cipher.iv + bytes, Base64.NO_WRAP)
        }
        preferences.edit {
            clear()
            putBoolean("introduced", true)
            putString("session", encrypted)
        }
    }

    suspend fun read(): Session = withContext(Dispatchers.IO) {
        val bytes = Base64.decode(requireNotNull(preferences.getString("session", null)), Base64.NO_WRAP)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 0, 12))
        cipher.updateAAD(aad)
        Session.parse(JSONObject(String(cipher.doFinal(bytes, 12, bytes.size - 12), Charsets.UTF_8)))
    }
}
