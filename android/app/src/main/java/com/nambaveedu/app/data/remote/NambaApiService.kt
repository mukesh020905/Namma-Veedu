package com.nambaveedu.app.data.remote

import com.nambaveedu.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class HouseholdDto(
    val id: String,
    val name: String,
    val address: String? = null,
    val member_uids: List<String> = emptyList(),
    val admin_uids: List<String> = emptyList()
)

data class MemberDto(
    val uid: String,
    val display_name: String,
    val email: String,
    val role: String,
    val status: String
)

/**
 * Lightweight HTTP client for FastAPI (/api/v1) using JDK HttpURLConnection.
 * Sends Firebase ID Token in Authorization: Bearer <token> and X-Household-Id.
 */
class NambaApiClient(private val baseUrl: String = BuildConfig.API_BASE_URL) {

    suspend fun requestJson(
        method: String,
        path: String,
        bearerToken: String,
        householdId: String? = null,
        bodyJson: JSONObject? = null,
        idempotencyKey: String? = null
    ): Result<JSONObject> = withContext(Dispatchers.IO) {
        try {
            val cleanBase = baseUrl.trimEnd('/')
            val cleanPath = if (path.startsWith("/")) path else "/$path"
            val conn = (URL("$cleanBase$cleanPath").openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 8_000
                readTimeout = 12_000
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer $bearerToken")
                if (householdId != null) setRequestProperty("X-Household-Id", householdId)
                if (idempotencyKey != null) setRequestProperty("X-Idempotency-Key", idempotencyKey)
                if (bodyJson != null) {
                    doOutput = true
                    outputStream.use { it.write(bodyJson.toString().toByteArray(Charsets.UTF_8)) }
                }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.readText().orEmpty()
            if (code in 200..299) {
                Result.success(if (text.isBlank()) JSONObject() else JSONObject(text))
            } else {
                Result.failure(IllegalStateException("HTTP $code: $text"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun postJson(
        path: String,
        bearerToken: String,
        bodyJson: JSONObject,
        householdId: String? = null,
        idempotencyKey: String? = null
    ): Result<JSONObject> = requestJson("POST", path, bearerToken, householdId, bodyJson, idempotencyKey)
}
