package com.scrambledbytes.canseicctv.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Stores DVR profiles and preferences locally. Passwords are encrypted with a
 * hardware-backed Android Keystore key; no data ever leaves the device.
 */
class ProfileStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val vault = SecretVault()

    fun loadSettings(): AppSettings {
        val profiles = loadProfiles()
        val activeId = prefs.getString(KEY_ACTIVE_ID, null)
        val quality = when (prefs.getString(KEY_QUALITY, null)) {
            StreamQuality.SUB.name -> StreamQuality.SUB
            else -> StreamQuality.MAIN
        }
        val prefsModel = AppPreferences(
            defaultQuality = quality,
            autoRefreshWall = prefs.getBoolean(KEY_AUTO_REFRESH, true),
        )
        return AppSettings(
            profiles = profiles,
            activeProfileId = activeId?.takeIf { id -> profiles.any { it.id == id } }
                ?: profiles.firstOrNull()?.id,
            preferences = prefsModel,
        )
    }

    fun saveSettings(settings: AppSettings) {
        prefs.edit()
            .putString(KEY_PROFILES, serializeProfiles(settings.profiles))
            .putString(KEY_ACTIVE_ID, settings.activeProfileId)
            .putString(KEY_QUALITY, settings.preferences.defaultQuality.name)
            .putBoolean(KEY_AUTO_REFRESH, settings.preferences.autoRefreshWall)
            .apply()
    }

    private fun loadProfiles(): List<DvrProfile> {
        val raw = prefs.getString(KEY_PROFILES, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    add(profileFromJson(obj))
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun profileFromJson(obj: JSONObject): DvrProfile {
        val brand = runCatching {
            DvrBrand.valueOf(obj.optString("brand", DvrBrand.AUTO.name))
        }.getOrDefault(DvrBrand.AUTO)
        val namesArray = obj.optJSONArray("channelNames") ?: JSONArray()
        val names = buildList {
            for (i in 0 until namesArray.length()) {
                add(namesArray.optString(i, ""))
            }
        }
        return DvrProfile(
            id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
            name = obj.optString("name", "DVR"),
            brand = brand,
            host = obj.optString("host", ""),
            httpPort = obj.optInt("httpPort", 80),
            rtspPort = obj.optInt("rtspPort", 554),
            dvrPort = obj.optInt("dvrPort", 34567),
            username = obj.optString("username", ""),
            password = vault.decrypt(obj.optString("password", "")),
            channelCount = obj.optInt("channelCount", 4).coerceIn(1, 64),
            channelNames = names,
            livePathTemplate = obj.optString("livePathTemplate", ""),
            model = obj.optString("model", ""),
            isDemo = obj.optBoolean("isDemo", false),
            createdAt = obj.optLong("createdAt", 0L),
        )
    }

    private fun serializeProfiles(profiles: List<DvrProfile>): String {
        val array = JSONArray()
        profiles.forEach { profile ->
            val obj = JSONObject()
            obj.put("id", profile.id)
            obj.put("name", profile.name)
            obj.put("brand", profile.brand.name)
            obj.put("host", profile.host)
            obj.put("httpPort", profile.httpPort)
            obj.put("rtspPort", profile.rtspPort)
            obj.put("dvrPort", profile.dvrPort)
            obj.put("username", profile.username)
            obj.put("password", if (profile.isDemo) "" else vault.encrypt(profile.password))
            obj.put("channelCount", profile.channelCount)
            obj.put("channelNames", JSONArray(profile.channelNames))
            obj.put("livePathTemplate", profile.livePathTemplate)
            obj.put("model", profile.model)
            obj.put("isDemo", profile.isDemo)
            obj.put("createdAt", profile.createdAt)
            array.put(obj)
        }
        return array.toString()
    }

    private companion object {
        const val PREFS_NAME = "cansei_cctv_store"
        const val KEY_PROFILES = "profiles_json"
        const val KEY_ACTIVE_ID = "active_profile_id"
        const val KEY_QUALITY = "default_quality"
        const val KEY_AUTO_REFRESH = "auto_refresh_wall"
    }
}
