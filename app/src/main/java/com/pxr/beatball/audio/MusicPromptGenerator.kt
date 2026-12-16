package com.pxr.beatball.audio

/** Offline prompt variation. No extra AI request or provider quota used. */
internal object MusicPromptGenerator {
    data class Style(val name:String,val leads:List<String>,val bpm:Int)
    val styles=listOf(
        Style("Cinematic",listOf("felt piano and cello","grand piano and strings","marimba and cinematic brass","harp and chamber strings"),100),
        Style("Indian Fusion",listOf("santoor and tabla","bansuri and tanpura","sitar and dholak","sarod and hand percussion"),108),
        Style("Classical Piano",listOf("solo grand piano","felt piano duet","piano and pizzicato strings","piano and celesta"),96),
        Style("EDM",listOf("plucked synth and sub bass","bright arpeggios and electronic drums","analog keys and kick","melodic synth and bass"),124),
        Style("ASMR Marble",listOf("kalimba and wooden clicks","marimba and glass bells","soft piano and mallets","handpan and muted plucks"),90),
        Style("Lo-fi",listOf("warm keys and brushed drums","electric piano and upright bass","muted guitar and soft percussion","vibraphone and mellow bass"),80),
        Style("Orchestral",listOf("pizzicato strings and timpani","woodwinds and piano","strings and orchestral drums","celesta and brass"),104),
        Style("Jazz inspired",listOf("piano and upright bass","vibraphone and brushed drums","guitar and walking bass","muted brass and piano"),110))
    private val grooves=listOf("clear quarter-note pulse and offbeat accents","syncopated eighth-note motif","alternating legato and staccato phrases","sparse downbeats with short sixteenth-note flourishes")
    private val arcs=listOf("gentle opening, gradual build, one brief rest, strong climax and resolved ending","short playful motif, contrasting quiet phrase, energetic reprise and clean ending","sparse opening, two escalating rhythmic passages, a short breakdown and final accent","warm melodic opening, call-and-response, restrained bass drop and calm outro")
    private val moods=listOf("curious and playful","dramatic and uplifting","warm and reflective","mysterious and energetic")
    private val keys=listOf("C major","A minor","D major","E minor")
    fun prompt(styleIndex:Int,sequence:Long):String{
        require(styleIndex in 0..styles.size && sequence>=0)
        val style=styles[if(styleIndex==0)(sequence%styles.size).toInt() else styleIndex-1]
        var n=if(styleIndex==0)sequence/styles.size else sequence
        // Base-4 digits permuted so adjacent prompts vary on several axes.
        val a=(n%4).toInt();n/=4
        val b=((n%4).toInt()+a)%4;n/=4
        val c=((n%4).toInt()+b)%4;n/=4
        val e=((n%4).toInt()+c)%4;n/=4
        val k=((n%4).toInt()+e)%4
        val bpm=style.bpm+intArrayOf(-8,0,8,16)[b]
        return "Original instrumental, ${style.name}, around $bpm BPM in ${keys[k]}, ${moods[e]}. Lead palette: ${style.leads[a]}. Rhythm: ${grooves[b]}. Arrangement: ${arcs[c]}. Distinct attacks for music-synchronized marble contacts; occasional brief fast ornaments for visual accents, with space between strong beats. Keep bass and melody intelligible, preserve natural dynamics and clean stereo. No vocals, speech or lyrics."
    }
}
