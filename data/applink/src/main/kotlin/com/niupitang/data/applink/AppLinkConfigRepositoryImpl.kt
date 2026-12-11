package com.niupitang.data.applink

import android.content.Context
import com.niupitang.domain.model.AppLinkConfig
import com.niupitang.domain.model.AppLinkConfigRepository
import com.niupitang.domain.model.AppLinkEntry
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
private data class AppLinkFile(
    val version: Int = 0,
    val updatedAt: String = "",
    val apps: List<AppLinkApp> = emptyList(),
)

@Serializable
private data class AppLinkApp(
    val `package`: String,
    val label: String,
    val primary: String? = null,
    val fallbacks: List<String> = emptyList(),
    val needsParam: List<String> = emptyList(),
)

@Singleton
class AppLinkConfigRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
) : AppLinkConfigRepository {
    private val json = Json { ignoreUnknownKeys = true }
    private var cached: AppLinkConfig? = null

    override suspend fun config(): AppLinkConfig = withContext(Dispatchers.IO) {
        cached ?: loadCachedOrBuiltIn().also { cached = it }
    }

    override suspend fun refresh(): Boolean = withContext(Dispatchers.IO) {
        val url = runCatching {
            context.getSharedPreferences("applink", Context.MODE_PRIVATE).getString("config_url", null)
        }.getOrNull() ?: return@withContext false
        runCatching {
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
                requestMethod = "GET"
            }
            val text = connection.inputStream.bufferedReader().use { it.readText() }
            connection.disconnect()
            val parsed = parse(text)
            cacheFile().writeText(text)
            cached = parsed
            true
        }.getOrDefault(false)
    }

    private fun loadCachedOrBuiltIn(): AppLinkConfig {
        val cachedFile = cacheFile()
        if (cachedFile.exists()) {
            val parsed = runCatching { parse(cachedFile.readText()) }.getOrNull()
            if (parsed != null) return parsed
        }
        val builtIn = context.assets.open("applink_config.json").bufferedReader().use { it.readText() }
        return parse(builtIn)
    }

    private fun parse(text: String): AppLinkConfig {
        val file = json.decodeFromString<AppLinkFile>(text)
        return AppLinkConfig(
            version = file.version,
            updatedAt = file.updatedAt,
            apps = file.apps.map {
                AppLinkEntry(
                    pkg = it.`package`,
                    label = it.label,
                    primary = it.primary,
                    fallbacks = it.fallbacks,
                    needsParam = it.needsParam,
                )
            },
        )
    }

    private fun cacheFile(): File = File(context.filesDir, "applink_cache.json")
}
