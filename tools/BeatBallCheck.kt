import com.pxr.beatball.audio.*
import com.pxr.beatball.engine.*
import kotlin.math.abs
fun main() {
    val sr=44100; val expected=DoubleArray(19){0.5+it*0.5}; val pcm=FloatArray(sr*10)
    expected.forEach{pcm[(it*sr).toInt()]=1f}
    val result=BeatDetector.pick(BeatDetector.analyze(pcm,sr))
    check(result.beats.size==expected.size) { "Detected ${result.beats.size}" }
    val error=expected.indices.maxOf{abs(expected[it]-result.beats[it])}
    check(error<=0.04); check(result.bpm in 118..122)
    println("Click track: ${result.beats.size}/${expected.size}, BPM ${result.bpm}, maximum timing error ${error*1000} ms")
    check(BeatDetector.pick(BeatDetector.analyze(FloatArray(sr),sr)).beats.isEmpty())
    val timeline=Timeline(result.beats)
    timeline.beats.forEachIndexed{i,t-> val p=timeline.ballAt(t); check(p.z==0.0 && p.x==timeline.pads[i].x && p.y==timeline.pads[i].y)}
    println("Exact contact: ${timeline.beats.size}/${timeline.beats.size}")
    val c=CameraController(timeline); val p=Timeline.Position(); c.at(1.1,p); val x=p.x; val y=p.y; c.at(5.0,p); c.at(1.1,p); check(p.x==x && p.y==y)
    println("Silence and deterministic camera seek: PASS")
}
