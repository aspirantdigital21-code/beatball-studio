package com.pxr.beatball.render3d

/** Fixed scratch space for nearest visible pads. Stable ties preserve source
 * order, final traversal is chronological (same slot order as old sorting). */
internal class VisiblePadSelection(private val capacity:Int) {
    init { require(capacity>0) }
    private val ids=IntArray(capacity)
    private val distances=DoubleArray(capacity)
    var size=0
        private set
    fun reset(){size=0}
    fun offer(index:Int,distance:Double){
        if(!distance.isFinite())return
        var pos=size
        while(pos>0 && (distance<distances[pos-1] ||
            distance==distances[pos-1] && index<ids[pos-1]))pos--
        if(pos>=capacity)return
        val end=minOf(size,capacity-1)
        for(i in end downTo pos+1){ids[i]=ids[i-1];distances[i]=distances[i-1]}
        ids[pos]=index;distances[pos]=distance
        size=minOf(capacity,size+1)
    }
    fun chronological(){
        // Course pads are already ordered by original contact time.
        java.util.Arrays.sort(ids,0,size)
    }
    operator fun get(i:Int):Int {require(i in 0 until size);return ids[i]}
}
