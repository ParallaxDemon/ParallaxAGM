package ai.antigem.data.agent.parallaxaire

import ai.antigem.domain.model.AiModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

/**
 * Endpoint discovery for ParallaxAGM's RE agent.
 *
 * Supports two server shapes:
 *  - Ollama-style custom proxy: GET /health + POST /api/chat with `message.content`,
 *    `message.thinking` and `message.tool_calls` (this is what the current LAN box runs).
 *  - OpenAI-compatible servers: /v1/chat/completions and /v1/models.
 */
object ParallaxAiReEndpoint {
    enum class Kind { OLLAMA, OPENAI }

    data class Info(
        val kind: Kind,
        val base: String,
        val chatUrl: String,
        val models: List<AiModel>,
        val detail: String = ""
    )

    suspend fun discover(baseInput: String, key: String, http: OkHttpClient): Result<Info> = withContext(Dispatchers.IO) {
        val base = baseInput.trim().trimEnd('/')
        if (base.isBlank()) return@withContext Result.failure(IllegalArgumentException("Base URL is empty"))

        val root = getText(base, key, http)
        val health = getJson("$base/health", key, http)
        val looksOllama = root?.contains("/api/chat") == true ||
            root?.contains("ollama:11434") == true ||
            health?.optBoolean("ok") == true

        if (looksOllama) {
            var detail = "Ollama-style /api/chat"
            var models = ollamaTags(base, key, http)
            if (models.isEmpty() && !root.isNullOrBlank()) {
                models = modelsFromRootHtml(root)
                if (models.isNotEmpty()) detail += " (model from server page)"
            }
            return@withContext Result.success(
                Info(Kind.OLLAMA, base, "$base/api/chat", models, detail)
            )
        }

        for (modelsUrl in openAiModelUrls(base)) {
            val obj = getJson(modelsUrl, key, http) ?: continue
            val arr = obj.optJSONArray("data") ?: continue
            val models = buildList {
                for (i in 0 until arr.length()) {
                    val id = arr.optJSONObject(i)?.optString("id")?.trim().orEmpty()
                    if (id.isNotBlank()) add(AiModel(id = id, displayName = id))
                }
            }
            val chatUrl = if (modelsUrl.contains("/v1/")) "$base/v1/chat/completions" else "$base/chat/completions"
            return@withContext Result.success(
                Info(Kind.OPENAI, base, chatUrl, models, "OpenAI-compatible $modelsUrl")
            )
        }

        Result.failure(IllegalStateException("Could not detect endpoint type at $base. Check the URL."))
    }

    fun openAiChatUrls(base: String): List<String> {
        val b = base.trim().trimEnd('/')
        val noV1 = if (b.endsWith("/v1")) b.removeSuffix("/v1") else b
        return listOf("$noV1/v1/chat/completions", "$noV1/chat/completions", "$noV1/api/v1/chat/completions")
    }

    private fun openAiModelUrls(base: String): List<String> {
        val b = base.trim().trimEnd('/')
        val noV1 = if (b.endsWith("/v1")) b.removeSuffix("/v1") else b
        return listOf("$noV1/v1/models", "$noV1/models", "$noV1/api/v1/models")
    }

    private fun ollamaTags(base: String, key: String, http: OkHttpClient): List<AiModel> {
        val obj = getJson("$base/api/tags", key, http) ?: return emptyList()
        val arr = obj.optJSONArray("models") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val id = arr.optJSONObject(i)?.optString("name")?.trim().orEmpty()
                if (id.isNotBlank()) add(AiModel(id = id, displayName = id))
            }
        }
    }

    /** The LAN proxy page embeds the active model as `model:'qwen-defiant-q4'`; pick it up automatically. */
    fun modelsFromRootHtml(html: String): List<AiModel> {
        val regex = Regex("""model\s*:\s*['\"]([^'\"]+)['\"]""", setOf(RegexOption.IGNORE_CASE))
        return regex.findAll(html)
            .map { it.groupValues[1].trim() }
            .filter { it.isNotBlank() && !it.contains(" ") }
            .distinct()
            .take(20)
            .map { AiModel(id = it, displayName = it) }
            .toList()
    }

    private fun getJson(url: String, key: String, http: OkHttpClient): JSONObject? =
        getText(url, key, http)?.let { runCatching { JSONObject(it) }.getOrNull() }

    private fun getText(url: String, key: String, http: OkHttpClient): String? = runCatching {
        val reqBuilder = Request.Builder().url(url).header("Accept", "application/json, text/html")
        if (key.isNotBlank()) reqBuilder.header("Authorization", "Bearer $key")
        http.newCall(reqBuilder.get().build()).execute().use { resp ->
            if (!resp.isSuccessful) return null
            resp.body?.string()
        }
    }.getOrNull()
}
