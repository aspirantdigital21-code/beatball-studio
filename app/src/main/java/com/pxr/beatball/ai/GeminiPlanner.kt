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
    ) : IOException(listOfNotNull(failure.name,httpStatus?.let{"HTTP $it"},reason).joinToString(" • "))

    fun plan(key: String, model: String, prompt: String, seconds: Int, sceneCount: Int, previous: RunPlan?): RunPlan {
        val brief = buildString {
            appendLine("You are a musical composer and visual director for BeatBall, a 3D musical marble-run video app (like viral piano/marimba marble Shorts).")
            appendLine("Design an original, catchy, genuinely musical run. Total duration: $seconds seconds across exactly $sceneCount ordered scenes.")
            appendLine("CRITICAL MUSICAL RULES:")
            appendLine("- For EVERY scene, compose a memorable 16-step melody in `notes` (16 integers on an 8th-note grid over 2 bars).")
            appendLine("- In `notes`: use -1 for a rest, and 0..11 for scale degrees across 2 octaves (0=root, 2=3rd, 4=5th, 7=octave, etc.).")
            appendLine("- Write real musical phrases with breathing room (rests), step-wise motion, hooks, and climax — NEVER spam the same note or random jumps.")
            appendLine("- Include a 4-element `chords` array of semitone offsets (e.g. [0, -4, -2, -5] or [-3, -7, 0, -5]) so harmony evolves across bars.")
            appendLine("- Structure the scenes like a real track: intro/hook -> groove/buildup -> energetic drop/climax -> satisfying outro.")
            appendLine("- Vary instruments, paths (including FALL_ZIGZAG for falling marble drops), floors, palettes, marble materials, framing, and mechanisms (BOUNCE, RAIL, CHUTE, LADDER) to match the user's mood.")
            appendLine("- Give a short punchy Shorts-style `title` (2-5 words, e.g. 'Midnight Glass Drop').")
            appendLine("If editing a previous plan, preserve everything except what the user asked to change.")
            appendLine("User brief: $prompt")
            previous?.let { appendLine("Previous plan: ${encode(it)}") }
        }
        val config = JSONObject()
            .put("responseMimeType", "application/json")
            .put("responseSchema", schema(sceneCount))
            .put("maxOutputTokens", 8192)
            .put("temperature", 0.85)
        val body = JSONObject().put("contents", JSONArray().put(JSONObject().put(
            "parts", JSONArray().put(JSONObject().put("text", brief))
        ))).put("generationConfig", config)
        val response = request(key, model, "POST", body)
        try {
            val candidate = response.getJSONArray("candidates").getJSONObject(0)
            val finish = candidate.optString("finishReason")
            require(finish == "STOP" || finish.isEmpty())
            val parts = candidate.getJSONObject("content").getJSONArray("parts")
            val raw = (0 until parts.length()).map { parts.getJSONObject(it) }
                .filterNot { it.optBoolean("thought") }.joinToString("") { it.optString("text") }.trim()
            val cleaned = raw.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
            return decode(JSONObject(cleaned), sceneCount)
        } catch (e: RequestError) {
            throw e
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

    fun directProps(key: String,model: String,brief: String): PropDirection {
        require(brief.trim().length in 1..1200)
        fun choices(values: List<Enum<*>>) = JSONObject().put("type","STRING").put("enum",JSONArray(values.map{it.name}))
        val fields=JSONObject()
            .put("kind",choices(PropDirection.Kind.entries))
            .put("density",choices(PropDirection.Density.entries))
            .put("arrangement",choices(PropDirection.Arrangement.entries))
            .put("finish",choices(PropDirection.Finish.entries))
        val schema=JSONObject().put("type","OBJECT").put("properties",fields)
            .put("required",JSONArray(listOf("kind","density","arrangement","finish")))
        val prompt="You are a visual art director for BeatBall. Select a restrained decorative shelf composition " +
            "using only existing 3D speakers and figurines. Choose NONE if a clean scene is better. " +
            "Keep the marble corridor empty; the engine places all props. Do not invent new models, coordinates, " +
            "physics, paths or camera settings. Return only the requested JSON fields. User brief: ${brief.trim()}"
        val body=JSONObject().put("contents",JSONArray().put(JSONObject().put("parts",
            JSONArray().put(JSONObject().put("text",prompt)))))
            .put("generationConfig",JSONObject().put("responseMimeType","application/json")
                .put("responseSchema",schema).put("maxOutputTokens",2048).put("temperature",.4))
        val response=request(key,model,"POST",body)
        try {
            val candidate=response.getJSONArray("candidates").getJSONObject(0)
            require(candidate.optString("finishReason") in listOf("STOP",""))
            val parts=candidate.getJSONObject("content").getJSONArray("parts")
            val raw=(0 until parts.length()).map{parts.getJSONObject(it)}.filterNot{it.optBoolean("thought")}
                .joinToString(""){it.optString("text")}.trim()
            val json=JSONObject(raw)
            return PropDirection(PropDirection.Kind.valueOf(json.getString("kind")),
                PropDirection.Density.valueOf(json.getString("density")),
                PropDirection.Arrangement.valueOf(json.getString("arrangement")),
                PropDirection.Finish.valueOf(json.getString("finish")))
        } catch(e: Exception) { throw RequestError(Failure.RESPONSE) }
    }

    internal fun requestImage(key: String,model: String,prompt: String): JSONObject {
        val body=JSONObject().put("contents",JSONArray().put(JSONObject().put("parts",
            JSONArray().put(JSONObject().put("text",prompt)))))
            .put("generationConfig",JSONObject().put("responseModalities",JSONArray().put("TEXT").put("IMAGE"))
                .put("imageConfig",JSONObject().put("aspectRatio","1:1").put("imageSize","1K")))
        return request(key,model,"POST",body,maxChars=16_000_000,readTimeoutMs=120_000)
    }

    internal fun request(key: String, model: String?, method: String, body: JSONObject?, query: String = "",
                        maxChars: Int = 200_000,readTimeoutMs: Int = 45_000): JSONObject {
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
            connection.readTimeout = readTimeoutMs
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
                val known = setOf(
                    "API_KEY_INVALID", "API_KEY_EXPIRED", "API_KEY_SERVICE_BLOCKED",
                    "API_KEY_HTTP_REFERRER_BLOCKED", "API_KEY_ANDROID_APP_BLOCKED",
                    "API_KEY_IP_ADDRESS_BLOCKED", "SERVICE_DISABLED", "CONSUMER_INVALID",
                    "BILLING_DISABLED", "RATE_LIMIT_EXCEEDED"
                )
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
                val message=runCatching {
                    val error=JSONObject(bodyText).getJSONObject("error")
                    val status=error.optString("status")
                    val detail=error.optString("message").replace(key,"[redacted]")
                        .replace(Regex("[\\r\\n\\t]+")," ").take(420)
                    listOf(status,detail).filter{it.isNotBlank()}.joinToString(": ")
                }.getOrDefault("")
                throw RequestError(failure,code,listOfNotNull(reason,message.takeIf{it.isNotBlank()})
                    .distinct().joinToString(" • ").takeIf{it.isNotBlank()})
            }
            val raw = connection.inputStream.bufferedReader().use { reader ->
                val buffer = CharArray(4096)
                val result = StringBuilder()
                var count = reader.read(buffer)
                while (count >= 0 && result.length + count <= maxChars) {
                    result.append(buffer, 0, count)
                    count = reader.read(buffer)
                }
                if (count >= 0) throw RequestError(Failure.RESPONSE)
                result.toString()
            }
            return JSONObject(raw)
        } catch (e: RequestError) {
            throw e
        } catch (e: java.net.SocketTimeoutException) {
            throw RequestError(Failure.NETWORK,reason="Request timed out")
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
        fun intList(arr: JSONArray?, min: Int, max: Int): List<Int> {
            if (arr == null) return emptyList()
            return List(arr.length()) { arr.optInt(it, min).coerceIn(min, max) }
        }
        return RunPlan(
            json.getString("title").trim().take(80).ifEmpty { "BeatBall Run" },
            json.getInt("bpm").coerceIn(65, 160),
            json.getInt("rootMidi").coerceIn(48, 72),
            MusicalScale.valueOf(json.getString("scale")),
            List(count) { index ->
                val scene = scenes.getJSONObject(index)
                PlannedScene(
                    Instrument.valueOf(scene.getString("instrument")),
                    Rhythm.valueOf(scene.getString("rhythm")),
                    PathStyle.valueOf(scene.getString("path")),
                    SceneFloor.valueOf(scene.getString("floor")),
                    scene.getInt("transpose").coerceIn(-7, 7),
                    Motion.valueOf(scene.optString("motion", "BOUNCE")),
                    ScenePalette.valueOf(scene.optString("palette", "WORKSHOP")),
                    MarbleLook.valueOf(scene.optString("marble", "CHROME")),
                    Framing.valueOf(scene.optString("framing", "FOLLOW")),
                    MelodyContour.valueOf(scene.optString("melody", "WAVE")),
                    intList(scene.optJSONArray("notes"), -1, 11),
                    intList(scene.optJSONArray("chords"), -12, 12)
                )
            }
        )
    }

    internal fun encode(plan: RunPlan) = JSONObject()
        .put("title", plan.title).put("bpm", plan.bpm).put("rootMidi", plan.rootMidi).put("scale", plan.scale.name)
        .put("scenes", JSONArray(plan.scenes.map { scene ->
            JSONObject().put("instrument", scene.instrument.name).put("rhythm", scene.rhythm.name)
                .put("path", scene.path.name).put("floor", scene.floor.name).put("transpose", scene.transpose)
                .put("motion", scene.motion.name).put("palette", scene.palette.name)
                .put("marble", scene.marble.name).put("framing", scene.framing.name).put("melody", scene.melody.name)
                .apply {
                    if (scene.notes.isNotEmpty()) put("notes", JSONArray(scene.notes))
                    if (scene.chords.isNotEmpty()) put("chords", JSONArray(scene.chords))
                }
        }))

    private fun schema(count: Int): JSONObject {
        fun type(name: String) = JSONObject().put("type", name)
        fun integer(low: Int, high: Int) = type("INTEGER").put("minimum", low).put("maximum", high)
        fun intArray(low: Int, high: Int, minItems: Int, maxItems: Int) =
            type("ARRAY").put("items", integer(low, high)).put("minItems", minItems).put("maxItems", maxItems)
        fun choices(values: List<Enum<*>>) = type("STRING").put("enum", JSONArray(values.map { it.name }))
        fun obj(vararg fields: Pair<String, JSONObject>) = type("OBJECT")
            .put("properties", JSONObject(fields.toMap())).put("required", JSONArray(fields.map { it.first }))
        val scene = obj(
            "instrument" to choices(Instrument.entries),
            "rhythm" to choices(Rhythm.entries),
            "path" to choices(PathStyle.entries.filter { it != PathStyle.CLASSIC }),
            "floor" to choices(SceneFloor.entries),
            "transpose" to integer(-7, 7),
            "motion" to choices(Motion.entries),
            "palette" to choices(ScenePalette.entries),
            "marble" to choices(MarbleLook.entries),
            "framing" to choices(Framing.entries),
            "melody" to choices(MelodyContour.entries),
            "notes" to intArray(-1, 11, 16, 16),
            "chords" to intArray(-12, 12, 4, 4)
        )
        return obj(
            "title" to type("STRING"),
            "bpm" to integer(65, 160),
            "rootMidi" to integer(48, 72),
            "scale" to choices(MusicalScale.entries),
            "scenes" to type("ARRAY").put("items", scene).put("minItems", count).put("maxItems", count)
        )
    }
}
