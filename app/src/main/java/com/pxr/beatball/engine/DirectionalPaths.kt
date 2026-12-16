package com.pxr.beatball.engine

import kotlin.math.*

/** Explicit opt-in routes in existing Timeline world coordinates (+Y down). */
internal object DirectionalPaths {
    private const val MIN_WORLD = 145.0
    private const val MIN_PROJECTED = 90.0
    private const val NON_ADJ = 116.0
    private const val TILT = 0.6
    val styles = listOf(PathStyle.HORIZONTAL_LTR, PathStyle.HORIZONTAL_RTL,
        PathStyle.HORIZONTAL_ZIGZAG, PathStyle.HORIZONTAL_WAVE,
        PathStyle.VERTICAL_DOWN, PathStyle.VERTICAL_UP, PathStyle.VERTICAL_ZIGZAG,
        PathStyle.VERTICAL_CASCADE, PathStyle.DIAGONAL_STAIRS, PathStyle.CROSS_DIAGONALS,
        PathStyle.OMNI_ROAM, PathStyle.COMPASS_SWEEP, PathStyle.FIGURE_EIGHT,
        PathStyle.DIRECTIONAL_SPIRAL)
    fun supports(style: PathStyle) = style in styles
    fun label(style: PathStyle): String = when (style) {
        PathStyle.HORIZONTAL_LTR -> "Horizontal • Left to right"
        PathStyle.HORIZONTAL_RTL -> "Horizontal • Right to left"
        PathStyle.HORIZONTAL_ZIGZAG -> "Horizontal • Zigzag rows"
        PathStyle.HORIZONTAL_WAVE -> "Horizontal • Wave"
        PathStyle.VERTICAL_DOWN -> "Vertical • Top to bottom"
        PathStyle.VERTICAL_UP -> "Vertical • Bottom to top"
        PathStyle.VERTICAL_ZIGZAG -> "Vertical • Zigzag"
        PathStyle.VERTICAL_CASCADE -> "Vertical • Cascade"
        PathStyle.DIAGONAL_STAIRS -> "Diagonal • Stairs"
        PathStyle.CROSS_DIAGONALS -> "Diagonal • Cross sweep"
        PathStyle.OMNI_ROAM -> "All directions • Free roam"
        PathStyle.COMPASS_SWEEP -> "All directions • Compass"
        PathStyle.FIGURE_EIGHT -> "All directions • Open figure eight"
        PathStyle.DIRECTIONAL_SPIRAL -> "All directions • Spiral"
        else -> style.name
    }
    private data class Point(val x: Double, val y: Double)
    private fun heading(style: PathStyle, i: Int, phase: Double, spiral: Double): Double = when (style) {
        PathStyle.HORIZONTAL_LTR -> 0.0
        PathStyle.HORIZONTAL_RTL -> PI
        PathStyle.HORIZONTAL_ZIGZAG -> if (i % 5 == 4) PI/2 else if ((i/5)%2==0) 0.0 else PI
        PathStyle.HORIZONTAL_WAVE -> 0.58 * sin(i * 0.43 + phase)
        PathStyle.VERTICAL_DOWN -> PI/2
        PathStyle.VERTICAL_UP -> -PI/2
        PathStyle.VERTICAL_ZIGZAG -> PI/2 + if (i%2==0) 0.56 else -0.56
        PathStyle.VERTICAL_CASCADE -> PI/2 + if ((i/3)%2==0) 0.86 else -0.86
        PathStyle.DIAGONAL_STAIRS -> if (i%2==0) 0.0 else PI/2
        PathStyle.CROSS_DIAGONALS -> if ((i/4)%2==0) PI/4 else 3*PI/4
        PathStyle.OMNI_ROAM -> i*0.34 + 0.83*sin(i*0.31+phase)
        PathStyle.COMPASS_SWEEP -> ((i/3)%8)*PI/4
        PathStyle.FIGURE_EIGHT -> atan2(1.1*cos(i*.42), 0.58+cos(i*.21))
        PathStyle.DIRECTIONAL_SPIRAL -> spiral
        else -> error("Not a directional path: $style")
    }
    fun build(beats: DoubleArray, style: PathStyle, seed: Long): Array<Timeline.Pad> {
        require(supports(style))
        if (beats.isEmpty()) return emptyArray()
        val points = ArrayList<Point>(beats.size)
        val phase = (seed and 255L) * PI/128
        var spiral = phase
        points.add(Point(0.0, 0.0))
        // Spatial buckets in projected coordinates keep dense/long tracks cheap.
        val buckets = HashMap<Pair<Int, Int>, MutableList<Int>>()
        fun cell(x: Double, y: Double) = floor(x/MIN_WORLD).toInt() to floor(y*TILT/MIN_WORLD).toInt()
        fun add(index: Int, p: Point) { buckets.getOrPut(cell(p.x,p.y)) { ArrayList() }.add(index) }
        add(0,points[0])
        fun clear(p: Point, prev: Point): Boolean {
            if (hypot(p.x-prev.x,p.y-prev.y)<MIN_WORLD-1e-6 || hypot(p.x-prev.x,(p.y-prev.y)*TILT)<MIN_PROJECTED-1e-6) return false
            val (cx,cy)=cell(p.x,p.y)
            for (x in cx-1..cx+1) for (y in cy-1..cy+1) for (index in buckets[x to y].orEmpty()) {
                if (index == points.lastIndex) continue
                val q=points[index]
                if (hypot(p.x-q.x,(p.y-q.y)*TILT)<NON_ADJ || hypot(p.x-q.x,p.y-q.y)<MIN_WORLD) return false
            }
            return true
        }
        for (i in 0 until beats.lastIndex) {
            val prev=points.last()
            val desired=heading(style,i,phase,spiral)
            val distance=((beats[i+1]-beats[i])*285).coerceIn(150.0,320.0)
            var result: Point?=null
            var ring=0
            // Try heading first, then nearby headings. Increase radius only when clearance demands it.
            while (result==null && ring<=24) {
                for (j in 0..16) {
                    val delta=if(j==0) 0.0 else ((j+1)/2)*PI/16*(if(j%2==1) 1 else -1)
                    val a=desired+delta
                    val ux=cos(a); val uy=sin(a)
                    val step=max(distance,MIN_PROJECTED/hypot(ux,uy*TILT)+2.0)+ring*32
                    val candidate=Point(prev.x+ux*step,prev.y+uy*step)
                    if(clear(candidate,prev)) { result=candidate; break }
                }
                ring++
            }
            if(result==null){
                val (x,y)=OutwardPlacement.choose(points.map{it.x to it.y},prev.x,prev.y,desired,max(MIN_WORLD,NON_ADJ),TILT)
                result=Point(x,y)
                check(clear(result,prev))
            }
            points.add(checkNotNull(result));add(points.lastIndex,points.last())
            spiral += 0.45/(1+i*.026)
        }
        return Array(points.size) { i ->
            val a=points[i];val b=points.getOrElse(i+1){a};val prev=points.getOrElse(i-1){a}
            val angle=if(i==points.lastIndex) atan2(a.y-prev.y,a.x-prev.x) else atan2(b.y-a.y,b.x-a.x)
            Timeline.Pad(a.x,a.y,angle+PI/2,Math.floorMod(seed.toInt()+i*17,50))
        }
    }
}
