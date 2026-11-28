package com.proxyflow.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.configDataStore: DataStore<Preferences> by preferencesDataStore(name = "proxyflow_config")

class ConfigRepository(private val context: Context) {
    private val gson = Gson()
    private val configsKey = stringPreferencesKey("configs_json")
    private val activeKey = stringPreferencesKey("active_id")
    private val listType = object : TypeToken<List<ProxyConfig>>() {}.type

    val configs: Flow<List<ProxyConfig>> = context.configDataStore.data.map { prefs ->
        runCatching {
            gson.fromJson<List<ProxyConfig>>(prefs[configsKey] ?: "[]", listType) ?: emptyList()
        }.getOrDefault(emptyList())
    }

    val activeId: Flow<String> = context.configDataStore.data.map { it[activeKey] ?: "" }

    private fun parse(json: String?): MutableList<ProxyConfig> {
        val parsed = runCatching {
            gson.fromJson<List<ProxyConfig>>(json ?: "[]", listType)?.toMutableList()
        }.getOrNull()
        return parsed ?: mutableListOf()
    }

    suspend fun saveConfig(config: ProxyConfig) {
        context.configDataStore.edit { prefs ->
            val list = parse(prefs[configsKey])
            val idx = list.indexOfFirst { it.id == config.id }
            if (idx >= 0) list[idx] = config else list.add(config)
            prefs[configsKey] = gson.toJson(list)
            if (prefs[activeKey].isNullOrEmpty()) prefs[activeKey] = config.id
        }
    }

    suspend fun saveConfigs(configs: List<ProxyConfig>) {
        if (configs.isEmpty()) return
        context.configDataStore.edit { prefs ->
            val list = parse(prefs[configsKey])
            configs.forEach { cfg ->
                val idx = list.indexOfFirst { it.id == cfg.id }
                if (idx >= 0) list[idx] = cfg else list.add(cfg)
            }
            prefs[configsKey] = gson.toJson(list)
            if (prefs[activeKey].isNullOrEmpty()) prefs[activeKey] = configs.first().id
        }
    }

    suspend fun deleteConfig(id: String) {
        context.configDataStore.edit { prefs ->
            val list = parse(prefs[configsKey]).filter { it.id != id }
            prefs[configsKey] = gson.toJson(list)
            if (prefs[activeKey] == id) prefs[activeKey] = list.firstOrNull()?.id ?: ""
        }
    }

    suspend fun setActive(id: String) {
        context.configDataStore.edit { it[activeKey] = id }
    }
}
