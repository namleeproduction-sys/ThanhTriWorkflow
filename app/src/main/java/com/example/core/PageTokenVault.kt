package com.example.core

import android.content.Context
import android.util.Log
import com.example.core.security.HardwareCryptoEngine
import com.example.data.ai.ThanhTriAiModel
import com.example.model.PersonalFacebookProfile
import org.json.JSONObject

/**
 * Stores sensitive Facebook Page Access Tokens & Admin Personal Profile User Tokens
 * encrypted via StrongBox/TEE AES-256-GCM + AAD, plus per-user Thanh Trì AI model preference.
 */
class PageTokenVault(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME_V2,
        Context.MODE_PRIVATE
    )

    fun savePageToken(userId: String, fbPageId: String, token: String) {
        val cleaned = token.trim()
        if (userId.isBlank() || fbPageId.isBlank() || cleaned.isBlank()) return
        try {
            val encrypted = HardwareCryptoEngine.encrypt(cleaned, aadFor(userId, fbPageId))
            prefs.edit().putString(keyFor(userId, fbPageId), encrypted).apply()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to encrypt Facebook page token")
        }
    }

    fun getPageToken(userId: String, fbPageId: String): String? {
        val stored = prefs.getString(keyFor(userId, fbPageId), null) ?: return null
        return HardwareCryptoEngine.decrypt(stored, aadFor(userId, fbPageId))
    }

    fun hasPageToken(userId: String, fbPageId: String): Boolean {
        if (userId.isBlank() || fbPageId.isBlank()) return false
        return !prefs.getString(keyFor(userId, fbPageId), null).isNullOrBlank()
    }

    fun getStoredPageTokenIds(userId: String): Set<String> {
        if (userId.isBlank()) return emptySet()
        val prefix = "tok_${userId}_"
        return prefs.all.keys
            .filter { it.startsWith(prefix) && !prefs.getString(it, null).isNullOrBlank() }
            .map { it.removePrefix(prefix) }
            .toSet()
    }

    fun removePageToken(userId: String, fbPageId: String) {
        prefs.edit().remove(keyFor(userId, fbPageId)).apply()
    }

    // ---- ADMIN PERSONAL FACEBOOK PROFILE (HARDWARE-ENCRYPTED USER TOKEN) ----

    fun savePersonalProfile(
        userId: String,
        fbUserId: String,
        name: String,
        avatarUrl: String,
        userAccessToken: String,
        selectedForBroadcast: Boolean = true,
    ) {
        val cleanToken = userAccessToken.trim()
        val cleanFbId = fbUserId.trim()
        if (userId.isBlank() || cleanFbId.isBlank() || cleanToken.isBlank()) return
        try {
            val encryptedToken = HardwareCryptoEngine.encrypt(cleanToken, personalTokenAad(userId))
            val metaJson = JSONObject().apply {
                put("fbUserId", cleanFbId)
                put("name", name.ifBlank { "Trang cá nhân Facebook" }.take(120))
                put("avatarUrl", avatarUrl.take(500))
                put("selected", selectedForBroadcast)
            }.toString()
            val encryptedMeta = HardwareCryptoEngine.encrypt(metaJson, personalMetaAad(userId))
            prefs.edit()
                .putString(personalTokenKey(userId), encryptedToken)
                .putString(personalMetaKey(userId), encryptedMeta)
                .apply()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to encrypt personal Facebook profile credentials")
        }
    }

    fun getPersonalProfile(userId: String): PersonalFacebookProfile? {
        if (userId.isBlank()) return null
        val encMeta = prefs.getString(personalMetaKey(userId), null) ?: return null
        val rawMeta = HardwareCryptoEngine.decrypt(encMeta, personalMetaAad(userId)) ?: return null
        val hasTok = !getPersonalToken(userId).isNullOrBlank()
        return try {
            val obj = JSONObject(rawMeta)
            val fbId = obj.optString("fbUserId", "")
            if (fbId.isBlank()) null else PersonalFacebookProfile(
                fbUserId = fbId,
                name = obj.optString("name", "Trang cá nhân Facebook"),
                avatarUrl = obj.optString("avatarUrl", ""),
                selectedForBroadcast = obj.optBoolean("selected", true),
                hasToken = hasTok,
            )
        } catch (_: Exception) {
            null
        }
    }

    fun getPersonalToken(userId: String): String? {
        if (userId.isBlank()) return null
        val stored = prefs.getString(personalTokenKey(userId), null) ?: return null
        return HardwareCryptoEngine.decrypt(stored, personalTokenAad(userId))
    }

    fun setPersonalProfileSelectedForBroadcast(userId: String, selected: Boolean) {
        val existing = getPersonalProfile(userId) ?: return
        val token = getPersonalToken(userId) ?: return
        savePersonalProfile(
            userId = userId,
            fbUserId = existing.fbUserId,
            name = existing.name,
            avatarUrl = existing.avatarUrl,
            userAccessToken = token,
            selectedForBroadcast = selected,
        )
    }

    fun removePersonalProfile(userId: String) {
        prefs.edit()
            .remove(personalTokenKey(userId))
            .remove(personalMetaKey(userId))
            .apply()
    }

    // ---- THANH TRÌ AI MODEL PREFERENCE ----

    fun saveSelectedAiModel(userId: String, model: ThanhTriAiModel) {
        if (userId.isBlank()) return
        prefs.edit().putString("ai_model_$userId", model.id).apply()
    }

    fun getSelectedAiModel(userId: String): ThanhTriAiModel {
        if (userId.isBlank()) return ThanhTriAiModel.THANH_TRI_INTELLIGENT
        return ThanhTriAiModel.fromId(prefs.getString("ai_model_$userId", null))
    }

    fun saveSelectedThinkingLevel(userId: String, level: com.example.data.ai.AiThinkingLevel) {
        if (userId.isBlank()) return
        prefs.edit().putString("ai_thinking_$userId", level.id).apply()
    }

    fun getSelectedThinkingLevel(userId: String): com.example.data.ai.AiThinkingLevel {
        if (userId.isBlank()) return com.example.data.ai.AiThinkingLevel.LOW
        return com.example.data.ai.AiThinkingLevel.fromId(prefs.getString("ai_thinking_$userId", null))
    }

    // ---- REMOTE AUTO-UPDATE PREFERENCES (AUTO-CONFIGURED BY DEFAULT) ----

    fun isAutoUpdateEnabled(): Boolean = prefs.getBoolean(KEY_AUTO_UPDATE_ENABLED, true)

    fun setAutoUpdateEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_UPDATE_ENABLED, enabled).apply()
    }

    fun isWifiOnlyUpdate(): Boolean = prefs.getBoolean(KEY_WIFI_ONLY_UPDATE, false)

    fun setWifiOnlyUpdate(wifiOnly: Boolean) {
        prefs.edit().putBoolean(KEY_WIFI_ONLY_UPDATE, wifiOnly).apply()
    }

    fun getGitHubRepoSlug(): String =
        prefs.getString(KEY_GITHUB_REPO_SLUG, "")?.trim().orEmpty()

    fun setGitHubRepoSlug(slug: String) {
        prefs.edit().putString(KEY_GITHUB_REPO_SLUG, slug.trim().take(200)).apply()
    }

    fun getCustomUpdateFeedUrl(): String =
        prefs.getString(KEY_CUSTOM_UPDATE_URL, "")?.trim().orEmpty()

    fun setCustomUpdateFeedUrl(url: String) {
        prefs.edit().putString(KEY_CUSTOM_UPDATE_URL, url.trim().take(500)).apply()
    }

    fun getLastUpdateCheckMillis(): Long = prefs.getLong(KEY_LAST_UPDATE_CHECK, 0L)

    fun setLastUpdateCheckMillis(millis: Long) {
        prefs.edit().putLong(KEY_LAST_UPDATE_CHECK, millis).apply()
    }

    fun getLastNotifiedRemoteVersionCode(): Long = prefs.getLong(KEY_LAST_NOTIFIED_VERSION, 0L)

    fun setLastNotifiedRemoteVersionCode(versionCode: Long) {
        prefs.edit().putLong(KEY_LAST_NOTIFIED_VERSION, versionCode).apply()
    }

    fun clearAllForUser(userId: String) {
        val prefix = "tok_${userId}_"
        val editor = prefs.edit()
        prefs.all.keys.filter { it.startsWith(prefix) }.forEach { editor.remove(it) }
        editor.remove(personalTokenKey(userId))
        editor.remove(personalMetaKey(userId))
        editor.apply()
    }

    private fun keyFor(userId: String, fbPageId: String) = "tok_${userId}_${fbPageId}"
    private fun aadFor(userId: String, fbPageId: String) = "pagepulse:fb_token:$userId:$fbPageId"
    private fun personalTokenKey(userId: String) = "personal_tok_$userId"
    private fun personalMetaKey(userId: String) = "personal_meta_$userId"
    private fun personalTokenAad(userId: String) = "pagepulse:fb_personal_token:$userId"
    private fun personalMetaAad(userId: String) = "pagepulse:fb_personal_meta:$userId"

    private companion object {
        const val TAG = "PageTokenVault"
        const val PREFS_NAME_V2 = "pagepulse_secure_token_vault_v2"
        const val KEY_AUTO_UPDATE_ENABLED = "ota_auto_update_enabled"
        const val KEY_WIFI_ONLY_UPDATE = "ota_wifi_only_update"
        const val KEY_GITHUB_REPO_SLUG = "ota_github_repo_slug"
        const val KEY_CUSTOM_UPDATE_URL = "ota_custom_feed_url"
        const val KEY_LAST_UPDATE_CHECK = "ota_last_check_millis"
        const val KEY_LAST_NOTIFIED_VERSION = "ota_last_notified_version_code"
    }
}
