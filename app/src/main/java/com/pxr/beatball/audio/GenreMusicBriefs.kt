package com.pxr.beatball.audio

/** Local, editable genre briefs. No API call is needed to change a genre. */
object GenreMusicBriefs {
    private val briefs=mapOf(
        "ASMR / Marble" to "Kalimba, glass mallets, santoor and soft wood percussion. Pentatonic hooks, interlocking short phrases, clean accents, contrasting rests and satisfying resolutions. Keep bass subtle, avoid constant percussion and leave genuine silence.",
        "Bollywood Romantic" to "Santoor, bansuri, strings, piano and gentle tabla. Lyrical Indian-inspired motifs, expressive slides, warm changing chords, call-and-response and an emotional melodic climax.",
        "South Mass" to "Chenda, thavil, dhol, nadaswaram, brass and deep bass. Bold motifs, staggered drum rolls, syncopated accents, tension breaks and explosive rhythmic drops.",
        "Bhojpuri Dance" to "Dholak, harmonium, manjira, bansuri and bass. Catchy Bhojpuri folk-inspired hooks, lively keherwa-inspired accents, playful call-and-response, alternating drum strokes, energetic fills and breaks.",
        "Punjabi Bhangra" to "Dhol, tumbi, algoza, chimta and bass. Bhangra-inspired strong and offbeat accents, tumbi hooks, contrasting drum fills, energetic phrase endings and a memorable refrain.",
        "Indian Classical Inspired" to "Sitar, bansuri, tanpura and tabla. Raga-inspired melodic contour, measured ornamentation, sustained drone, evolving rhythmic cycles, space for improvisatory phrases and a clear resolution.",
        "Indian Fusion" to "Santoor, sitar, bansuri, tabla and warm bass. Raga-inspired motifs, expressive ornaments, syncopation, changing harmony, contrasting percussion cycles and a strong melodic climax.",
        "Western Pop" to "Piano, guitar, synth, bass and tight drums. Memorable hook, verse contrast, evolving four-chord harmony, syncopated bass, a breakdown and a satisfying final refrain.",
        "EDM / House" to "Synth arpeggios, sub bass, punchy kick, hats and airy pads. Build and release tension, use changing basslines, filtered-style breakdowns, rhythmic subdivisions and powerful drops.",
        "Lo-fi / Chill" to "Soft electric keys, mellow guitar, muted bass, gentle rim and hats. Relaxed syncopation, jazzy voicings, sparse expressive melody, warm dynamics and natural breathing room.",
        "Hip-hop / Trap" to "Bell, keys, sub bass, kick, snare and hats. Half-time pocket, syncopated kicks, variable hat rolls, melodic counterphrases, sparse breaks and changing bass accents.",
        "Cinematic" to "Strings, piano, brass, deep percussion and atmospheric pads. Develop a recognizable motif, dynamic swells, dramatic pauses, tension and a decisive climax, then resolve.",
        "Jazz Inspired" to "Electric keys, bass, guitar, ride-like hats and rim. Swing-inspired phrasing, extended chord voicings, walking bass variations, call-and-response and tasteful syncopation.",
        "Latin / Tropical" to "Marimba, guitar, bass, conga and shaker. Interlocking syncopated percussion, clave-inspired accents, bright melodic hooks and alternating rhythmic patterns.",
        "Ambient / Meditation" to "Soft bells, bansuri, tanpura and pads. Sparse spacious phrases, long warm tones, gentle melodic evolution, subtle dynamics and meaningful quiet gaps.",
        "Garba / Dandiya" to "Dhol, dholak, manjira, harmonium and bansuri. Circular dance rhythms, alternating stick-like accents, bright regional-inspired hooks, call-and-response and energetic fills.",
        "Sufi Inspired" to "Harmonium, oud, tabla, bansuri and drone. Expressive ascending phrases, repeated motifs with ornamented variations, evolving hand percussion and a contemplative resolution.",
        "Rock / Indie" to "Guitar, bass, piano, kick, snare and hats. Distinct riff, changing chord progression, syncopated drum fills, contrast between quiet verses and energetic refrains.",
        "Orchestral Adventure" to "Strings, brass, flute-like bansuri, timpani-style low percussion and piano. Motivic development, layered ostinatos, changing register, dramatic rests and triumphant resolution.",
        "Afrobeat Inspired" to "Marimba, guitar, bass, conga, shaker and rim. Interlocking polyrhythmic accents, short repeated hooks with variations, conversational percussion and syncopated bass.",
        "8-bit / Gaming" to "Chip lead, synth bass, arpeggios and short noise percussion. Playful chiptune hooks, precise subdivisions, changing patterns, short rests and energetic level-like transitions.",
        "Arabic / Middle Eastern" to "Oud, reed, strings, darbuka and bass. Modal melodic phrasing, ornamental turns, alternating drum accents, expressive rests and a memorable hook.",
        "Reggae Inspired" to "Guitar, keys, bass, rim and kick. Offbeat chord stabs, laid-back one-drop-inspired rhythm, melodic bass variations, spacious breaks and a warm refrain.",
        "K-pop Inspired" to "Synth, keys, bass, kick, snare and hats. Contrasting hooks, syncopated bass, energetic transitions, harmonic lifts and a polished final refrain.",
        "Phonk Inspired" to "Cowbell, sub bass, synth, kick, snare and hats. Dark modal hooks, sparse aggressive accents, variable drum subdivisions, breakdown and a strong final drop.",
        "Marathi Folk / Lavani" to "Dholki, tuntune, harmonium, manjira and bansuri. Lavani-inspired lilting phrases, lively alternating drum strokes, regional-style hooks and dramatic rhythmic pauses.",
        "Devotional Inspired" to "Bansuri, harmonium, tabla, manjira and tanpura. Peaceful devotional-inspired instrumental motifs, gentle rhythmic cycles, a gradual rise and a calm melodic resolution."
    )
    val complexities=listOf("Simple & satisfying","Balanced & expressive","Complex & unpredictable","Cinematic & dramatic")
    fun brief(style:String):String=(briefs[style] ?: error("Unknown genre: $style")) +
        " Compose original instrumental music only, no vocals. Develop the hook rather than looping it unchanged; use intentional rests, dynamic accents and coherent musical phrasing. Suitable for a satisfying mechanical marble animation."
    fun supported(style:String)=briefs.containsKey(style)
}
