package com.pxr.beatball.ai

import com.pxr.beatball.engine.PathStyle
import com.pxr.beatball.engine.RunPlan
import org.json.JSONArray
import org.json.JSONObject

internal data class SavedRun(
    val seconds: Int, val interval: Int, val seed: Long, val path: PathStyle, val plan: RunPlan?
) {
    val count get() = (seconds + interval - 1) / interval

    init {
        require(seconds in 8..180 && interval in 3..120)
        require(plan == null || plan.scenes.size == count)
    }
}

internal enum class RunPart(val fields: List<String> = emptyList()) {
    FULL,
    MUSIC(listOf("instrument", "rhythm", "transpose", "melody")),
    DESIGN(listOf("path", "floor", "motion", "palette", "marble", "framing")),
    BACKGROUND(listOf("floor")),
    TILES(listOf("palette")),
    MARBLE(listOf("marble")),
    TRACK(listOf("path", "motion")),
    CAMERA(listOf("framing"))
}

internal object RunFile {
    fun encode(run: SavedRun, part: RunPart): String {
        val file = JSONObject().put("format", "beatball").put("version", 1).put("part", part.name)
            .put("seconds", run.seconds).put("interval", run.interval)
        if (part == RunPart.FULL) {
            file.put("seed", run.seed.toString()).put("path", run.path.name)
            run.plan?.let { file.put("plan", GeminiPlanner.encode(it)) }
        } else {
            val plan = GeminiPlanner.encode(requireNotNull(run.plan))
            val scenes = plan.getJSONArray("scenes")
            for (i in 0 until scenes.length()) {
                val scene = scenes.getJSONObject(i)
                (RunPart.MUSIC.fields + RunPart.DESIGN.fields).filterNot { it in part.fields }
                    .forEach { scene.remove(it) }
            }
            if (part != RunPart.MUSIC) globalMusic.forEach { plan.remove(it) }
            file.put("plan", plan)
        }
        return file.toString(2)
    }

    fun decode(text: String, current: SavedRun?): SavedRun {
        val file = JSONObject(text)
        require(file.getString("format") == "beatball" && file.getInt("version") == 1)
        val part = RunPart.valueOf(file.getString("part"))
        if (part == RunPart.FULL) {
            val seconds = file.getInt("seconds")
            val interval = file.getInt("interval")
            require(seconds in 8..180 && interval in 3..120)
            val plan = file.optJSONObject("plan")?.let {
                GeminiPlanner.decode(it, (seconds + interval - 1) / interval)
            }
            return SavedRun(seconds, interval, file.getString("seed").toLong(), PathStyle.valueOf(file.getString("path")), plan)
        }

        val target = requireNotNull(current)
        val plan = GeminiPlanner.encode(requireNotNull(target.plan))
        val source = file.getJSONObject("plan")
        val sourceScenes = source.getJSONArray("scenes")
        require(sourceScenes.length() in 1..60)
        val targetScenes = plan.getJSONArray("scenes")
        val fields = part.fields
        if (part == RunPart.MUSIC) globalMusic.forEach { field -> plan.put(field, source.get(field)) }
        val updated = JSONArray()
        for (i in 0 until targetScenes.length()) {
            val scene = targetScenes.getJSONObject(i)
            val incoming = sourceScenes.getJSONObject(i % sourceScenes.length())
            fields.forEach { field -> scene.put(field, incoming.get(field)) }
            updated.put(scene)
        }
        plan.put("scenes", updated)
        return target.copy(plan = GeminiPlanner.decode(plan, target.count))
    }

    private val globalMusic = listOf("bpm", "rootMidi", "scale")
}
