package dev.somaflo.app.research

import dev.somaflo.app.security.SecureKeyStore
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

enum class CloudProvider(val key: String, val label: String) {
    OPENAI("openai", "OpenAI"),
    ANTHROPIC("anthropic", "Anthropic"),
    GEMINI("gemini", "Google Gemini")
}

class ResearchClient(private val keys: SecureKeyStore) {
    fun answer(question: String, provider: CloudProvider): String {
        val searchKey = keys.read(TAVILY_KEY)
            ?.takeIf(String::isNotBlank)
            ?: throw IllegalStateException("Add a Tavily search key in Settings to use live research.")
        val aiKey = keys.read(provider.key)
            ?.takeIf(String::isNotBlank)
            ?: throw IllegalStateException("Add a ${provider.label} API key in Settings to use live research.")

        val sources = search(question, searchKey)
        if (sources.isEmpty()) throw IOException("The web search returned no sources for that question.")
        val sourceText = sources.joinToString("\n\n") { (title, url, content) ->
            "Title: $title\nURL: $url\nExcerpt: $content"
        }
        val summary = summarize(question, sourceText, provider, aiKey)
        val citations = sources.joinToString("\n") { (title, url) -> "• $title — $url" }
        return "$summary\n\nSources\n$citations"
    }

    private fun search(question: String, apiKey: String): List<Triple<String, String, String>> {
        val body = JSONObject()
            .put("api_key", apiKey)
            .put("query", question)
            .put("search_depth", "advanced")
            .put("max_results", 5)
            .put("include_answer", false)
        val response = request(
            "https://api.tavily.com/search",
            body,
            mapOf("Content-Type" to "application/json")
        )
        val results = response.optJSONArray("results") ?: JSONArray()
        return (0 until results.length()).mapNotNull { index ->
            val item = results.optJSONObject(index) ?: return@mapNotNull null
            val url = item.optString("url").takeIf(String::isNotBlank) ?: return@mapNotNull null
            Triple(
                item.optString("title", "Source"),
                url,
                item.optString("content").take(1800)
            )
        }
    }

    private fun summarize(
        question: String,
        sources: String,
        provider: CloudProvider,
        apiKey: String
    ): String {
        val instruction =
            "Answer the user's question using only the provided search excerpts. " +
                "Be concise, identify uncertainty, and do not invent facts or URLs. " +
                "Citations will be listed separately."
        val prompt = "Question: $question\n\nSearch excerpts:\n$sources"
        val response = when (provider) {
            CloudProvider.OPENAI -> request(
                "https://api.openai.com/v1/chat/completions",
                JSONObject()
                    .put("model", "gpt-4o-mini")
                    .put("messages", JSONArray()
                        .put(JSONObject().put("role", "system").put("content", instruction))
                        .put(JSONObject().put("role", "user").put("content", prompt))),
                mapOf("Authorization" to "Bearer $apiKey", "Content-Type" to "application/json")
            ).getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")

            CloudProvider.ANTHROPIC -> request(
                "https://api.anthropic.com/v1/messages",
                JSONObject()
                    .put("model", "claude-3-5-haiku-latest")
                    .put("max_tokens", 900)
                    .put("system", instruction)
                    .put("messages", JSONArray()
                        .put(JSONObject().put("role", "user").put("content", prompt))),
                mapOf(
                    "x-api-key" to apiKey,
                    "anthropic-version" to "2023-06-01",
                    "Content-Type" to "application/json"
                )
            ).getJSONArray("content").getJSONObject(0).getString("text")

            CloudProvider.GEMINI -> {
                request(
                    "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent",
                    JSONObject()
                        .put("systemInstruction", JSONObject().put(
                            "parts",
                            JSONArray().put(JSONObject().put("text", instruction))
                        ))
                        .put("contents", JSONArray().put(
                            JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))
                        )),
                    mapOf("Content-Type" to "application/json", "x-goog-api-key" to apiKey)
                ).getJSONArray("candidates").getJSONObject(0)
                    .getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text")
            }
        }
        return response.trim().ifEmpty { "The selected AI provider returned an empty answer." }
    }

    private fun request(
        endpoint: String,
        body: JSONObject,
        headers: Map<String, String>
    ): JSONObject {
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            instanceFollowRedirects = false
            connectTimeout = 15_000
            readTimeout = 60_000
            doOutput = true
            headers.forEach { (name, value) -> setRequestProperty(name, value) }
        }
        try {
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val responseBody = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                val detail = try {
                    JSONObject(responseBody).optJSONObject("error")?.optString("message")
                } catch (_: JSONException) {
                    null
                }?.takeIf(String::isNotBlank)
                    ?: "HTTP $status"
                throw IOException("Online research request failed: $detail")
            }
            return JSONObject(responseBody)
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        const val TAVILY_KEY = "tavily"
    }
}
