package com.pxr.beatball.ai

import java.security.MessageDigest

internal object BackgroundPrompt {
    const val DEFAULT_MODEL="gemini-3.1-flash-lite-image"
    fun compose(brief: String): String {
        require(brief.trim().length in 1..1200)
        return "Create one square seamless tileable wall material texture for a premium musical marble machine. " +
            "User art direction: ${brief.trim()}. " +
            "Front-on orthographic flat albedo, repeatable on all four edges, uniform illumination, fine material detail. " +
            "No perspective, no baked shadows or highlights, no text, no logo, no marble, no instruments, no shelves or props. " +
            "Keep the material legible behind moving objects. Output one opaque 1K square image."
    }
    fun cacheId(model: String,prompt: String): String =
        MessageDigest.getInstance("SHA-256").digest(("wall-v1\n$model\n$prompt").toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 255) }
}
