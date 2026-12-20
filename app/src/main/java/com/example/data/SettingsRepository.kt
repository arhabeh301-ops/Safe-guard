package com.example.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest
import java.security.SecureRandom
import android.util.Base64

class SettingsRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("safeguard_prefs", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<ProtectionSettings> = _settings.asStateFlow()

    private fun loadSettings(): ProtectionSettings {
        val pinHash = prefs.getString(KEY_PIN_HASH, null)
        return ProtectionSettings(
            blockAdult = prefs.getBoolean(KEY_BLOCK_ADULT, true),
            blockLiveCams = prefs.getBoolean(KEY_BLOCK_CAMS, true),
            blockExplicitCdn = prefs.getBoolean(KEY_BLOCK_CDN, true),
            blockGambling = prefs.getBoolean(KEY_BLOCK_GAMBLING, false),
            enforceSafeSearch = prefs.getBoolean(KEY_SAFESEARCH, true),
            interceptHardcodedDns = prefs.getBoolean(KEY_INTERCEPT_DNS, true),
            upstreamDns = UpstreamDns.fromId(
                prefs.getString(KEY_UPSTREAM_DNS, UpstreamDns.CLEAN_BROWSING.id)
                    ?: UpstreamDns.CLEAN_BROWSING.id
            ),
            pinEnabled = !pinHash.isNullOrEmpty(),
        )
    }

    fun updateSettings(transform: (ProtectionSettings) -> ProtectionSettings) {
        val next = transform(_settings.value)
        prefs.edit()
            .putBoolean(KEY_BLOCK_ADULT, next.blockAdult)
            .putBoolean(KEY_BLOCK_CAMS, next.blockLiveCams)
            .putBoolean(KEY_BLOCK_CDN, next.blockExplicitCdn)
            .putBoolean(KEY_BLOCK_GAMBLING, next.blockGambling)
            .putBoolean(KEY_SAFESEARCH, next.enforceSafeSearch)
            .putBoolean(KEY_INTERCEPT_DNS, next.interceptHardcodedDns)
            .putString(KEY_UPSTREAM_DNS, next.upstreamDns.id)
            .apply()
        _settings.value = loadSettings()
    }

    fun setPin(pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        val hash = sha256Hex(salt, pin)
        prefs.edit()
            .putString(KEY_PIN_SALT, saltB64)
            .putString(KEY_PIN_HASH, hash)
            .apply()
        _settings.value = loadSettings()
    }

    fun clearPin() {
        prefs.edit()
            .remove(KEY_PIN_SALT)
            .remove(KEY_PIN_HASH)
            .apply()
        _settings.value = loadSettings()
    }

    fun verifyPin(pin: String): Boolean {
        val saltB64 = prefs.getString(KEY_PIN_SALT, null) ?: return true
        val expected = prefs.getString(KEY_PIN_HASH, null) ?: return true
        val salt = Base64.decode(saltB64, Base64.NO_WRAP)
        val actual = sha256Hex(salt, pin)
        return MessageDigest.isEqual(actual.toByteArray(), expected.toByteArray())
    }

    private fun sha256Hex(salt: ByteArray, input: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(salt)
        val bytes = md.digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val KEY_BLOCK_ADULT = "block_adult"
        private const val KEY_BLOCK_CAMS = "block_cams"
        private const val KEY_BLOCK_CDN = "block_cdn"
        private const val KEY_BLOCK_GAMBLING = "block_gambling"
        private const val KEY_SAFESEARCH = "enforce_safesearch"
        private const val KEY_INTERCEPT_DNS = "intercept_hardcoded_dns"
        private const val KEY_UPSTREAM_DNS = "upstream_dns"
        private const val KEY_PIN_SALT = "pin_salt"
        private const val KEY_PIN_HASH = "pin_hash"
    }
}
