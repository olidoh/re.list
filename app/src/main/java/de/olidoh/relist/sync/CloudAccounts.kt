package de.olidoh.relist.sync

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Wohin re.list synchronisiert. Es ist immer höchstens ein Ziel verbunden. */
enum class Provider(val label: String) {
    ONEDRIVE("OneDrive"),
    GOOGLE_DRIVE("Google Drive"),
    NEXTCLOUD("Nextcloud"),
    SYNOLOGY("Synology NAS"),
    ;

    /** Ort der Listen, wie er in den Einstellungen angezeigt wird. */
    val folderHint: String
        get() = when (this) {
            ONEDRIVE -> "OneDrive › Apps › re.list"
            GOOGLE_DRIVE -> "Google Drive › Meine Ablage › re.list"
            NEXTCLOUD -> "Nextcloud › Apps › re.list"
            SYNOLOGY -> "freigegebener Ordner › Apps › re.list"
        }
}

/** Zugangsdaten für Nextcloud oder Synology (WebDAV). */
data class WebDavAccount(val baseUrl: String, val user: String, val password: String)

/**
 * Merkt sich das gewählte Sync-Ziel und die WebDAV-Zugangsdaten. Das Passwort wird mit einem Schlüssel im
 * Android-Keystore verschlüsselt. Bestehende Installationen ohne Eintrag, die bei Microsoft angemeldet sind,
 * gelten als „OneDrive“.
 */
class CloudAccounts(context: Context, oneDriveSignedIn: Boolean) {
    private val prefs = context.getSharedPreferences("cloud", Context.MODE_PRIVATE)

    private val _provider = MutableStateFlow(
        prefs.getString(KEY_PROVIDER, null)?.let { runCatching { Provider.valueOf(it) }.getOrNull() }
            ?: if (oneDriveSignedIn) Provider.ONEDRIVE else null,
    )
    /** Gewähltes Ziel oder null, wenn re.list nur auf dem Gerät speichert. */
    val provider: StateFlow<Provider?> = _provider.asStateFlow()

    init {
        // Ältere Version war nur mit OneDrive verbunden: einmalig festhalten
        if (!prefs.contains(KEY_PROVIDER) && _provider.value == Provider.ONEDRIVE) setProvider(Provider.ONEDRIVE)
    }

    fun setProvider(p: Provider?) {
        prefs.edit().apply { if (p == null) remove(KEY_PROVIDER) else putString(KEY_PROVIDER, p.name) }.apply()
        _provider.value = p
    }

    fun webDav(): WebDavAccount? {
        val url = prefs.getString(KEY_URL, null) ?: return null
        val user = prefs.getString(KEY_USER, null) ?: return null
        val enc = prefs.getString(KEY_PASSWORD, null) ?: return null
        val password = runCatching { decrypt(enc) }.getOrNull() ?: return null
        return WebDavAccount(url, user, password)
    }

    fun saveWebDav(account: WebDavAccount) {
        prefs.edit()
            .putString(KEY_URL, account.baseUrl)
            .putString(KEY_USER, account.user)
            .putString(KEY_PASSWORD, encrypt(account.password))
            .apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
        _provider.value = null
    }

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build(),
        )
        return gen.generateKey()
    }

    private fun encrypt(text: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key()) }
        val data = cipher.iv + cipher.doFinal(text.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(data, Base64.NO_WRAP)
    }

    private fun decrypt(value: String): String {
        val data = Base64.decode(value, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, data, 0, 12))
        return cipher.doFinal(data, 12, data.size - 12).toString(Charsets.UTF_8)
    }

    companion object {
        private const val KEY_PROVIDER = "provider"
        private const val KEY_URL = "webdav_url"
        private const val KEY_USER = "webdav_user"
        private const val KEY_PASSWORD = "webdav_password"
        private const val ALIAS = "relist-cloud"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
