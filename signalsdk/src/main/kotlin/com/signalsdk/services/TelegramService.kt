package com.signalsdk.services

import com.signalsdk.models.TelegramLinkResult
import com.signalsdk.utils.ApiLogger
import com.signalsdk.utils.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/** Requests a Telegram link token: POST {baseUrl}/events/telegram/link-token. */
internal class TelegramService {

    companion object {
        private const val TIMEOUT_MS = 10_000
    }

    suspend fun requestLinkToken(
        userId: String,
        clientId: String,
        clientSecret: String,
        baseUrl: String
    ): TelegramLinkResult = withContext(Dispatchers.IO) {
        val linkUrl = "$baseUrl/events/telegram/link-token"
        val body = JSONObject().put("user_id", userId).toString()
        try {
            Logger.log("linkTelegram → POST $linkUrl")

            val conn = (URL(linkUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = TIMEOUT_MS
                readTimeout    = TIMEOUT_MS
                doOutput       = true
                setRequestProperty("Content-Type",    "application/json")
                setRequestProperty("X-Client-Id",     clientId)
                setRequestProperty("X-Client-Secret", clientSecret)
            }
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { it.write(body) }

            val status   = conn.responseCode
            val response = (if (status in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.readText() ?: ""

            Logger.log("linkTelegram ← $status | $linkUrl")
            ApiLogger.fire(url = linkUrl, method = "POST", requestBody = body, responseStatus = status, responseBody = response)

            if (status in 200..299) {
                val json = JSONObject(response)
                val url = json.optString("url").takeIf { it.isNotEmpty() }
                    ?: return@withContext TelegramLinkResult(false, errorCode = "http_error", error = "Response had no url")
                TelegramLinkResult(
                    success = true,
                    url = url,
                    botUsername = json.optString("bot_username").takeIf { it.isNotEmpty() }
                )
            } else {
                failure(status, response)
            }
        } catch (e: Exception) {
            Logger.error("linkTelegram failed", e)
            ApiLogger.fire(url = linkUrl, method = "POST", requestBody = body, responseStatus = null, responseBody = null)
            TelegramLinkResult(false, errorCode = "network_error", error = e.message ?: "Unknown error")
        }
    }

    // Backend errors look like {"detail": {"code": "...", "message": "..."}}.
    private fun failure(status: Int, response: String): TelegramLinkResult {
        val detail = try { JSONObject(response).optJSONObject("detail") } catch (e: Exception) { null }
        val backendCode = detail?.optString("code")?.takeIf { it.isNotEmpty() }
        val message = detail?.optString("message")?.takeIf { it.isNotEmpty() } ?: "HTTP $status: $response"
        val code = when {
            backendCode == "telegram_not_configured" || backendCode == "user_not_found" -> backendCode
            status == 409 -> "telegram_not_configured"
            status == 404 -> "user_not_found"
            status == 429 -> "rate_limited"
            else -> "http_error"
        }
        return TelegramLinkResult(false, errorCode = code, error = message)
    }
}
