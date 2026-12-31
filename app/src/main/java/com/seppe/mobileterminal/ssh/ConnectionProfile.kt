package com.seppe.mobileterminal.ssh

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class AuthType {
    PASSWORD,
    PRIVATE_KEY
}

data class ConnectionProfile(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val host: String,
    val port: Int = 22,
    val username: String,
    val authType: AuthType = AuthType.PASSWORD,
    val saveSecret: Boolean = false
) {
    val label: String get() = name.ifBlank { "$username@$host" }
    val endpoint: String get() = "$username@$host:$port"
}

class ProfileStore(context: Context) {
    private val prefs by lazy {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            "ssh_profiles_encrypted",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    fun loadProfiles(): List<ConnectionProfile> {
        val raw = prefs.getString(KEY_PROFILES, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).map { i ->
                val obj = array.getJSONObject(i)
                ConnectionProfile(
                    id = obj.getString("id"),
                    name = obj.optString("name", ""),
                    host = obj.getString("host"),
                    port = obj.optInt("port", 22),
                    username = obj.getString("username"),
                    authType = runCatching {
                        AuthType.valueOf(obj.optString("authType", AuthType.PASSWORD.name))
                    }.getOrDefault(AuthType.PASSWORD),
                    saveSecret = obj.optBoolean("saveSecret", false)
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveProfile(profile: ConnectionProfile, secret: String?) {
        val existing = loadProfiles().filterNot { it.id == profile.id }.toMutableList()
        existing.add(0, profile)
        val array = JSONArray()
        existing.forEach { p ->
            array.put(JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("host", p.host)
                put("port", p.port)
                put("username", p.username)
                put("authType", p.authType.name)
                put("saveSecret", p.saveSecret)
            })
        }
        prefs.edit().apply {
            putString(KEY_PROFILES, array.toString())
            if (profile.saveSecret && !secret.isNullOrEmpty()) {
                putString(secretKey(profile.id), secret)
            } else {
                remove(secretKey(profile.id))
            }
        }.apply()
    }

    fun loadSecret(profileId: String): String =
        prefs.getString(secretKey(profileId), "").orEmpty()

    fun deleteProfile(profileId: String) {
        val remaining = loadProfiles().filterNot { it.id == profileId }
        val array = JSONArray()
        remaining.forEach { p ->
            array.put(JSONObject().apply {
                put("id", p.id)
                put("name", p.name)
                put("host", p.host)
                put("port", p.port)
                put("username", p.username)
                put("authType", p.authType.name)
                put("saveSecret", p.saveSecret)
            })
        }
        prefs.edit()
            .putString(KEY_PROFILES, array.toString())
            .remove(secretKey(profileId))
            .apply()
    }

    private fun secretKey(id: String) = "secret_$id"

    companion object {
        private const val KEY_PROFILES = "profiles"
    }
}
