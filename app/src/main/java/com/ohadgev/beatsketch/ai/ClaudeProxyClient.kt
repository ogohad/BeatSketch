package com.ohadgev.beatsketch.ai

import com.ohadgev.beatsketch.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets

class ClaudeProxyClient(
    private val proxyBaseUrl: String = BuildConfig.CLAUDE_PROXY_BASE_URL,
    private val proxyToken: String = BuildConfig.CLAUDE_PROXY_TOKEN
) {

    suspend fun sendUserMessage(
        prompt: String,
        maxTokens: Int = 512
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            require(proxyBaseUrl.isNotBlank()) {
                "CLAUDE_PROXY_BASE_URL is missing. Set it in local.properties or environment."
            }
            require(prompt.isNotBlank()) { "Prompt must not be blank." }

            val endpoint = proxyBaseUrl.trimEnd('/') + "/api/claude"
            val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                setRequestProperty("content-type", "application/json")
                if (proxyToken.isNotBlank()) {
                    setRequestProperty("x-proxy-token", proxyToken)
                }
                connectTimeout = 15000
                readTimeout = 45000
            }

            try {
                val requestBody = JSONObject().apply {
                    put("prompt", prompt)
                    put("maxTokens", maxTokens)
                }.toString()

                connection.outputStream.use { stream ->
                    stream.write(requestBody.toByteArray(StandardCharsets.UTF_8))
                }

                val statusCode = connection.responseCode
                val responseText = (
                    if (statusCode in 200..299) connection.inputStream else connection.errorStream
                    )?.bufferedReader()?.use { it.readText() }.orEmpty()

                if (statusCode !in 200..299) {
                    val details = runCatching {
                        JSONObject(responseText).optString("error")
                    }.getOrNull().orEmpty().ifBlank { responseText.ifBlank { "unknown error" } }
                    error("Claude proxy request failed ($statusCode): $details")
                }

                val text = JSONObject(responseText).optString("text").trim()
                if (text.isBlank()) {
                    error("Claude proxy response did not include text.")
                }
                text
            } finally {
                connection.disconnect()
            }
        }
    }
}
