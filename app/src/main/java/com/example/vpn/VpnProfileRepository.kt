package com.example.vpn

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

private val Context.vpnDataStore: DataStore<Preferences> by preferencesDataStore(name = "nekoayu_vpn")

class VpnProfileRepository(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private object Keys {
        val PROFILES_JSON = stringPreferencesKey("vpn_profiles_json")
        val SELECTED_ID = stringPreferencesKey("vpn_selected_id")
    }

    val profiles: Flow<List<VpnProfile>> = context.vpnDataStore.data.map { prefs ->
        prefs[Keys.PROFILES_JSON]?.let { raw ->
            runCatching { json.decodeFromString<List<VpnProfile>>(raw) }.getOrNull()
        }.orEmpty()
    }

    val selectedProfileId: Flow<String?> = context.vpnDataStore.data.map { prefs ->
        prefs[Keys.SELECTED_ID]
    }

    suspend fun addProfiles(newProfiles: List<VpnProfile>) {
        if (newProfiles.isEmpty()) return
        context.vpnDataStore.edit { prefs ->
            val current = prefs[Keys.PROFILES_JSON]?.let {
                runCatching { json.decodeFromString<List<VpnProfile>>(it) }.getOrNull()
            }.orEmpty()
            val merged = (newProfiles + current).distinctBy { it.rawUri }
            prefs[Keys.PROFILES_JSON] = json.encodeToString(merged)
            if (prefs[Keys.SELECTED_ID] == null || current.isEmpty()) {
                val firstRetainedNewProfile = merged.firstOrNull { candidate ->
                    newProfiles.any { it.id == candidate.id }
                }
                prefs[Keys.SELECTED_ID] = firstRetainedNewProfile?.id ?: merged.first().id
            }
        }
    }

    suspend fun selectProfile(profileId: String) {
        context.vpnDataStore.edit { prefs ->
            prefs[Keys.SELECTED_ID] = profileId
        }
    }

    suspend fun removeProfile(profileId: String) {
        context.vpnDataStore.edit { prefs ->
            val current = prefs[Keys.PROFILES_JSON]?.let {
                runCatching { json.decodeFromString<List<VpnProfile>>(it) }.getOrNull()
            }.orEmpty()
            val updated = current.filterNot { it.id == profileId }
            prefs[Keys.PROFILES_JSON] = json.encodeToString(updated)
            if (prefs[Keys.SELECTED_ID] == profileId) {
                if (updated.isEmpty()) {
                    prefs.remove(Keys.SELECTED_ID)
                } else {
                    prefs[Keys.SELECTED_ID] = updated.first().id
                }
            }
        }
    }

    suspend fun fetchSubscriptionText(url: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(url.trim())
                .header("User-Agent", "NekoAyu/1.0 (sing-box; Android)")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful()) error("HTTP ${resp.code()}")
                resp.body()?.string().orEmpty()
            }
        }
    }

    companion object {
        private val _status = MutableStateFlow(VpnStatusSnapshot())
        val status: StateFlow<VpnStatusSnapshot> = _status.asStateFlow()

        fun updateStatus(snapshot: VpnStatusSnapshot) {
            _status.value = snapshot
        }
    }
}
