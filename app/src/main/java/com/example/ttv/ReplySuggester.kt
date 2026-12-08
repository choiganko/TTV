package com.example.ttv

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.Proxy
import java.net.URI
import java.net.URISyntaxException
import java.util.Locale

internal object ReplySuggester {
    const val REPLY_INSTRUCTION = """상대방 발화에 답할 수 있는 짧고 공손한 한국어 답변 후보를 정확히 3개 만드세요. 질문·확인·요청 또는 서로 다른 선택지를 상황에 맞게 제시하세요. 사용자의 취향, 증상, 동의, 구매 의사를 이미 결정된 사실처럼 전제하지 마세요. 답변은 사용자가 선택하고 수정할 후보이며 자동 전송하지 않습니다. 불명확한 발화에는 재확인을 요청하세요. JSON 객체 {"추천답변": ["답변1", "답변2", "답변3"]}만 출력하세요."""

    private val englishWord = Regex("[A-Za-z]+(?:-[A-Za-z]+)*")
    private val allowedCharacters = Regex("""[ -~ᄀ-ᇿㄱ-ㆎ가-힣\p{P}]+""")
    private val medicalWords = setOf("CT", "MRI", "X-RAY", "PET", "ECG", "EKG", "ICU", "ENT")

    fun normalizeAddress(input: String): String? {
        val uri = try {
            URI(input.trim())
        } catch (_: URISyntaxException) {
            return null
        }
        val scheme = uri.scheme?.lowercase(Locale.ROOT)
        if (scheme !in setOf("http", "https") || uri.host == null ||
            uri.rawUserInfo != null || uri.rawQuery != null || uri.rawFragment != null ||
            uri.rawPath !in listOf("", "/") || (uri.port != -1 && uri.port !in 1..65535)
        ) return null
        return "$scheme://" + uri.rawAuthority
    }

    suspend fun isReady(address: String): Boolean =
        request(address, "/health", timeoutMs = 5_000).optString("status") == "ok"

    suspend fun suggest(address: String, utterance: String): List<String> {
        val message = JSONObject()
            .put("role", "user")
            .put("content", "$REPLY_INSTRUCTION\n\n상대방 발화: $utterance")
        val body = JSONObject()
            .put("messages", JSONArray().put(message))
            .put("temperature", 0)
            .put("top_k", 1)
            .put("max_tokens", 160)
            .put("stream", false)
        val response = request(address, "/v1/chat/completions", timeoutMs = 60_000, body = body)
        val content = response.getJSONArray("choices").getJSONObject(0)
            .getJSONObject("message").getString("content")
        val candidates = JSONObject(content).getJSONArray("추천답변")

        return (0 until candidates.length())
            .mapNotNull { (candidates.opt(it) as? String)?.trim() }
            .filter { it.length in 1..100 && allowedCharacters.matches(it) }
            .filterNot { phrase ->
                englishWord.findAll(phrase).any { match ->
                    val word = match.value
                    word.uppercase(Locale.ROOT) !in medicalWords &&
                        word.split('-').any { part -> part.length >= 3 && part.all { it in 'a'..'z' } }
                }
            }
            .distinct()
            .take(3)
    }

    private suspend fun request(
        address: String, path: String, timeoutMs: Int, body: JSONObject? = null
    ): JSONObject = withContext(Dispatchers.IO) {
        val server = normalizeAddress(address) ?: throw IOException("Invalid server address")
        val connection = URI(server + path).toURL().openConnection(Proxy.NO_PROXY) as HttpURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 5_000
            connection.readTimeout = timeoutMs
            connection.setRequestProperty("Accept", "application/json")
            if (body != null) {
                val bytes = body.toString().toByteArray(Charsets.UTF_8)
                connection.requestMethod = "POST"
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                connection.setFixedLengthStreamingMode(bytes.size)
                connection.outputStream.use { it.write(bytes) }
            }
            val status = connection.responseCode
            if (status !in 200..299) throw ServerResponseException(status)
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                val buffer = CharArray(65_536)
                var length = 0
                while (length < buffer.size) {
                    val read = reader.read(buffer, length, buffer.size - length)
                    if (read == -1) break
                    length += read
                }
                if (length == buffer.size && reader.read() != -1) throw JSONException("Response too large")
                JSONObject(String(buffer, 0, length))
            }
        } finally {
            connection.disconnect()
        }
    }

    class ServerResponseException(val status: Int) : IOException("HTTP $status")
}
