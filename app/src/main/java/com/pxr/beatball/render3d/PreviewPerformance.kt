package com.pxr.beatball.render3d

/** Stores the last submitted values, not approximate hashes; unchanged transforms need no JNI call. */
internal class TransformStamp {
    private val a=FloatArray(9)
    private var initialized=false
    fun changed(x:Float,y:Float,z:Float,rx:Float,ry:Float,rz:Float,sx:Float,sy:Float,sz:Float):Boolean {
        if(initialized && a[0]==x && a[1]==y && a[2]==z && a[3]==rx && a[4]==ry && a[5]==rz &&
            a[6]==sx && a[7]==sy && a[8]==sz) return false
        a[0]=x;a[1]=y;a[2]=z;a[3]=rx;a[4]=ry;a[5]=rz;a[6]=sx;a[7]=sy;a[8]=sz
        initialized=true
        return true
    }
}

/** Counts attempted and accepted submissions, not measured GPU presentation FPS. */
internal class PreviewStats {
    private var start=0L
    private var attempts=0
    private var accepted=0
    private var sum=0L
    private var peak=0L
    private var slow=0
    fun record(now:Long,cpuNs:Long,submitted:Boolean):String? {
        if(start==0L) start=now
        attempts++
        if(submitted) accepted++
        sum+=cpuNs
        peak=maxOf(peak,cpuNs)
        if(cpuNs>16_666_667L) slow++
        val elapsed=now-start
        if(elapsed<2_000_000_000L) return null
        val rate=accepted*1e9/elapsed
        val line="attempts=$attempts accepted=$accepted rejected=${attempts-accepted} submitPerSec=${rate.toInt()} " +
            "cpuMeanMs=${sum/attempts/1000000.0} cpuMaxMs=${peak/1000000.0} cpuOver16ms=$slow"
        reset()
        return line
    }
    fun reset(){start=0L;attempts=0;accepted=0;sum=0L;peak=0L;slow=0}
}
