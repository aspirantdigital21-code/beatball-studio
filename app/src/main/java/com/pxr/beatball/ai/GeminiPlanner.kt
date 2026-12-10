package com.pxr.beatball.ai

import com.pxr.beatball.engine.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URL
import javax.net.ssl.HttpsURLConnection

internal object GeminiPlanner {
    enum class Failure { KEY, MISSING, FORMAT, STORAGE, ACCESS, QUOTA, MODEL, NETWORK, RESPONSE, SERVICE }
    class RequestError(
        val failure: Failure,
        val httpStatus: Int? = null,
        val reason: String? = null
    ) : IOException()

    fun plan(key: String, model: String, prompt: String, seconds: Int, sceneCount: Int, previous: RunPlan?): RunPlan {
        val brief = buildString {
            appendLine("Design an original marble music run for BeatBall. Total duration: $seconds seconds.")
            appendLine("You control the complete run: melody contour, instruments, floors, tile palettes, marble materials, framing and track mechanisms.")
            appendLine("For multi-scene runs use visibly different mechanisms: BOUNCE, RAIL (roll), CHUTE (curved channel), LADDER (stepped rungs). Respect the user's preferences and use coherent visual palettes.")
            appendLine("Return exactly $sceneCount ordered scenes. Keep the notes original and use only supported options.")
            appendLine("If editing, preserve all settings and scenes except where the user requests a change.")
            appendLine("User brief: $prompt")
            previous?.let { appendLine("Previous plan: ${encode(it)}") }
        }
        val config = JSONObject().put("responseMimeType", "application/json")
            .put("responseSchema", schema(sceneCount)).put("maxOutputTokens", 8192)
        val body = JSONObject().put("contents", JSONArray().put(JSONObject().put(
            "parts", JSONArray().put(JSONObject().put("text", brief))
        ))).put("generationConfig", config)
        val response = request(key, model, "POST", body)
        try {
            val candidate = response.getJSONArray("candidates").getJSONObject(0)
            require(candidate.optString("finishReason") == "STOP")
            val parts = candidate.getJSONObject("content").getJSONArray("parts")
            val json = (0 until parts.length()).map { parts.getJSONObject(it) }
                .filterNot { it.optBoolean("thought") }.joinToString("") { it.optString("text") }
            return decode(JSONObject(json), sceneCount)
        } catch (e: Exception) {
            throw RequestError(Failure.RESPONSE)
        }
    }

    fun test(key: String, model: String) {
        val data = request(key, model, "GET", null)
        val methods = data.optJSONArray("supportedGenerationMethods") ?: throw RequestError(Failure.MODEL)
        if ((0 until methods.length()).none { methods.optString(it) == "generateContent" }) {
            throw RequestError(Failure.MODEL)
        }
    }

    fun availableModels(key: String): List<String> {
        val models = mutableSetOf<String>()
        var next = ""
        do {
            val token = if (next.isEmpty()) "" else "&pageToken=" + java.net.URLEncoder.encode(next, "UTF-8")
            val page = request(key, null, "GET", null, "?pageSize=100" + token)
            val entries = page.optJSONArray("models") ?: JSONArray()
            for (index in 0 until entries.length()) {
                val entry = entries.getJSONObject(index)
                val name = entry.optString("name").removePrefix("models/")
                val methods = entry.optJSONArray("supportedGenerationMethods") ?: continue
                if (GeminiSettings.MODEL_PATTERN.matches(name) &&
                    (0 until methods.length()).any { methods.optString(it) == "generateContent" }
                ) models.add(name)
            }
            next = page.optString("nextPageToken")
        } while (next.isNotEmpty())
        if (models.isEmpty()) throw RequestError(Failure.MODEL)
        return models.sortedWith(compareBy<String> { !it.contains("flash") }.thenByDescending { it })
    }

    private fun request(key: String, model: String?, method: String, body: JSONObject?, query: String = ""): JSONObject {
        if (model != null && !GeminiSettings.MODEL_PATTERN.matches(model)) throw RequestError(Failure.MODEL)
        if (key.isEmpty()) throw RequestError(Failure.MISSING)
        if (!GeminiSettings.canSendKey(key)) throw RequestError(Failure.FORMAT)
        val action = if (method == "POST") ":generateContent" else ""
        val resource = if (model == null) "models" else "models/$model$action"
        val url = URL("https://generativelanguage.googleapis.com/v1beta/$resource$query")
        val connection = url.openConnection() as HttpsURLConnection
        try {
            connection.requestMethod = method
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 12000
            connection.readTimeout = 45000
            connection.setRequestProperty("x-goog-api-key", key)
            if (body != null) {
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
            val code = connection.responseCode
            if (code !in 200..299) {
                val bodyText = connection.errorStream?.bufferedReader()?.use {
                    val chunk = CharArray(8192)
                    val read = it.read(chunk)
                    if (read > 0) String(chunk, 0, read) else ""
                }.orEmpty()
                val details = runCatching { JSONObject(bodyText).getJSONObject("error").optJSONArray("details") }
                    .getOrNull()
                val known = setOf("API_KEY_INVALID", "API_KEY_EXPIRED", "API_KEY_SERVICE_BLOCKED",
                    "API_KEY_HTTP_REFERRER_BLOCKED", "API_KEY_ANDROID_APP_BLOCKED",
                    "API_KEY_IP_ADDRESS_BLOCKED", "SERVICE_DISABLED", "CONSUMER_INVALID",
                    "BILLING_DISABLED", "RATE_LIMIT_EXCEEDED")
                val reason = (0 until (details?.length() ?: 0))
                    .mapNotNull { details?.optJSONObject(it)?.optString("reason") }
                    .firstOrNull { it in known }
                val failure = when {
                    code == 401 || reason == "API_KEY_INVALID" || reason == "API_KEY_EXPIRED" -> Failure.KEY
                    code == 429 -> Failure.QUOTA
                    code == 404 -> Failure.MODEL
                    code == 403 -> Failure.ACCESS
                    code == 400 -> Failure.RESPONSE
                    else -> Failure.SERVICE
                }
                throw RequestError(failure, code, reason)
            }
            val raw = connection.inputStream.bufferedReader().use { reader ->
                val buffer = CharArray(4096)
                val result = StringBuilder()
                var count = reader.read(buffer)
                while (count >= 0 && result.length + count <= 200_000) {
                    result.append(buffer, 0, count)
                    count = reader.read(buffer)
                }
                if (count >= 0) throw RequestError(Failure.RESPONSE)
                result.toString()
            }
            return JSONObject(raw)
        } catch (e: RequestError) {
            throw e
        } catch (e: IOException) {
            throw RequestError(Failure.NETWORK)
        } catch (e: org.json.JSONException) {
            throw RequestError(Failure.RESPONSE)
        } finally {
            connection.disconnect()
        }
    }

    internal fun decode(json: JSONObject, count: Int): RunPlan {
        val scenes = json.getJSONArray("scenes")
        require(scenes.length() == count)
        return RunPlan(json.getString("title").trim(), json.getInt("bpm"), json.getInt("rootMidi"),
            MusicalScale.valueOf(json.getString("scale")), List(count) { index ->
                val scene = scenes.getJSONObject(index)
                PlannedScene(Instrument.valueOf(scene.getString("instrument")), Rhythm.valueOf(scene.getString("rhythm")),
                    PathStyle.valueOf(scene.getString("path")), SceneFloor.valueOf(scene.getString("floor")),
                    scene.getInt("transpose"), Motion.valueOf(scene.optString("motion", "BOUNCE")),
                    ScenePalette.valueOf(scene.optString("palette", "WORKSHOP")),
                    MarbleLook.valueOf(scene.optString("marble", "CHROME")),
                    Framing.valueOf(scene.optString("framing", "FOLLOW")),
                    MelodyContour.valueOf(scene.optString("melody", "WAVE")))
            })
    }

    internal fun encode(plan: RunPlan) = JSONObject()
        .put("title", plan.title).put("bpm", plan.bpm).put("rootMidi", plan.rootMidi).put("scale", plan.scale.name)
        .put("scenes", JSONArray(plan.scenes.map { scene ->
            JSONObject().put("instrument", scene.instrument.name).put("rhythm", scene.rhythm.name)
                .put("path", scene.path.name).put("floor", scene.floor.name).put("transpose", scene.transpose)
                .put("motion", scene.motion.name).put("palette", scene.palette.name)
                .put("marble", scene.marble.name).put("framing", scene.framing.name).put("melody", scene.melody.name)
        }))

    private fun schema(count: Int): JSONObject {
        fun type(name: String) = JSONObject().put("type", name)
        fun integer(low: Int, high: Int) = type("INTEGER").put("minimum", low).put("maximum", high)
        fun choices(values: List<Enum<*>>) = type("STRING").put("enum", JSONArray(values.map { it.name }))
        fun obj(vararg fields: Pair<String, JSONObject>) = type("OBJECT")
            .put("properties", JSONObject(fields.toMap())).put("required", JSONArray(fields.map { it.first }))
        val scene = obj("instrument" to choices(Instrument.entries), "rhythm" to choices(Rhythm.entries),
            "path" to choices(PathStyle.entries.filter { it != PathStyle.CLASSIC }),
            "floor" to choices(SceneFloor.entries), "transpose" to integer(-7, 7),
            "motion" to choices(Motion.entries), "palette" to choices(ScenePalette.entries),
            "marble" to choices(MarbleLook.entries), "framing" to choices(Framing.entries),
            "melody" to choices(MelodyContour.entries))
        return obj("title" to type("STRING"), "bpm" to integer(65, 160), "rootMidi" to integer(48, 72),
            "scale" to choices(MusicalScale.entries), "scenes" to type("ARRAY").put("items", scene)
                .put("minItems", count).put("maxItems", count))
    }
}
