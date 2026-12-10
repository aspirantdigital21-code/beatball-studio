package com.pxr.beatball.render3d

import com.google.android.filament.Box
import com.google.android.filament.Engine
import com.google.android.filament.IndexBuffer
import com.google.android.filament.VertexBuffer
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

internal data class Mesh3D(
    val vb: VertexBuffer,
    val ib: IndexBuffer,
    val indexCount: Int,
    val bounds: Box
) {
    fun destroy(engine: Engine) {
        engine.destroyVertexBuffer(vb)
        engine.destroyIndexBuffer(ib)
    }
}

/** Builds clean, smooth-normal, UV-mapped 3D Filament meshes with exact quaternion TBN frames. */
internal object MeshFactory3D {
    private class Builder {
        val pos = ArrayList<Float>()
        val nrm = ArrayList<Float>()
        val uv = ArrayList<Float>()
        val idx = ArrayList<Int>()
        var minX = Float.POSITIVE_INFINITY; var minY = Float.POSITIVE_INFINITY; var minZ = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY; var maxY = Float.NEGATIVE_INFINITY; var maxZ = Float.NEGATIVE_INFINITY

        fun addVertex(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, u: Float, v: Float): Int {
            val id = pos.size / 3
            pos.add(x); pos.add(y); pos.add(z)
            nrm.add(nx); nrm.add(ny); nrm.add(nz)
            uv.add(u); uv.add(v)
            if (x < minX) minX = x; if (y < minY) minY = y; if (z < minZ) minZ = z
            if (x > maxX) maxX = x; if (y > maxY) maxY = y; if (z > maxZ) maxZ = z
            return id
        }

        fun tri(a: Int, b: Int, c: Int) {
            idx.add(a); idx.add(b); idx.add(c)
        }

        fun quad(a: Int, b: Int, c: Int, d: Int) {
            tri(a, b, c); tri(a, c, d)
        }

        fun build(engine: Engine): Mesh3D {
            val vCount = pos.size / 3
            val iCount = idx.size
            val posBuf = ByteBuffer.allocateDirect(vCount * 12).order(ByteOrder.nativeOrder())
            val tanBuf = ByteBuffer.allocateDirect(vCount * 16).order(ByteOrder.nativeOrder())
            val uvBuf = ByteBuffer.allocateDirect(vCount * 8).order(ByteOrder.nativeOrder())

            val q = FloatArray(4)
            for (i in 0 until vCount) {
                posBuf.putFloat(pos[i * 3]); posBuf.putFloat(pos[i * 3 + 1]); posBuf.putFloat(pos[i * 3 + 2])
                normalToQuat(nrm[i * 3], nrm[i * 3 + 1], nrm[i * 3 + 2], q)
                tanBuf.putFloat(q[0]); tanBuf.putFloat(q[1]); tanBuf.putFloat(q[2]); tanBuf.putFloat(q[3])
                uvBuf.putFloat(uv[i * 2]); uvBuf.putFloat(uv[i * 2 + 1])
            }
            posBuf.flip(); tanBuf.flip(); uvBuf.flip()

            val vb = VertexBuffer.Builder()
                .vertexCount(vCount)
                .bufferCount(3)
                .attribute(VertexBuffer.VertexAttribute.POSITION, 0, VertexBuffer.AttributeType.FLOAT3, 0, 12)
                .attribute(VertexBuffer.VertexAttribute.TANGENTS, 1, VertexBuffer.AttributeType.FLOAT4, 0, 16)
                .attribute(VertexBuffer.VertexAttribute.UV0, 2, VertexBuffer.AttributeType.FLOAT2, 0, 8)
                .build(engine)
            vb.setBufferAt(engine, 0, posBuf)
            vb.setBufferAt(engine, 1, tanBuf)
            vb.setBufferAt(engine, 2, uvBuf)

            val idxBuf = ByteBuffer.allocateDirect(iCount * 4).order(ByteOrder.nativeOrder())
            for (i in 0 until iCount) idxBuf.putInt(idx[i])
            idxBuf.flip()

            val ib = IndexBuffer.Builder()
                .indexCount(iCount)
                .bufferType(IndexBuffer.Builder.IndexType.UINT)
                .build(engine)
            ib.setBuffer(engine, idxBuf)

            val cx = (minX + maxX) * 0.5f; val cy = (minY + maxY) * 0.5f; val cz = (minZ + maxZ) * 0.5f
            val hx = ((maxX - minX) * 0.5f).coerceAtLeast(0.05f)
            val hy = ((maxY - minY) * 0.5f).coerceAtLeast(0.05f)
            val hz = ((maxZ - minZ) * 0.5f).coerceAtLeast(0.05f)
            return Mesh3D(vb, ib, iCount, Box(cx, cy, cz, hx, hy, hz))
        }
    }

    private fun normalToQuat(inx: Float, iny: Float, inz: Float, out: FloatArray) {
        val len = sqrt(inx * inx + iny * iny + inz * inz)
        if (len < 1e-6f) { out[0] = 0f; out[1] = 0f; out[2] = 0f; out[3] = 1f; return }
        val nx = inx / len; val ny = iny / len; val nz = inz / len
        val ux: Float; val uy: Float; val uz: Float
        if (abs(nz) < 0.99f) { ux = 0f; uy = 0f; uz = 1f } else { ux = 1f; uy = 0f; uz = 0f }
        var tx = uy * nz - uz * ny; var ty = uz * nx - ux * nz; var tz = ux * ny - uy * nx
        val tl = sqrt(tx * tx + ty * ty + tz * tz).coerceAtLeast(1e-6f)
        tx /= tl; ty /= tl; tz /= tl
        val bx = ny * tz - nz * ty; val by = nz * tx - nx * tz; val bz = nx * ty - ny * tx
        val trace = tx + by + nz
        val qx: Float; val qy: Float; val qz: Float; val qw: Float
        when {
            trace > 0f -> {
                val s = sqrt(trace + 1f) * 2f
                qw = 0.25f * s; qx = (bz - ny) / s; qy = (nx - tz) / s; qz = (ty - bx) / s
            }
            tx > by && tx > nz -> {
                val s = sqrt(1f + tx - by - nz) * 2f
                qw = (bz - ny) / s; qx = 0.25f * s; qy = (bx + ty) / s; qz = (nx + tz) / s
            }
            by > nz -> {
                val s = sqrt(1f + by - tx - nz) * 2f
                qw = (nx - tz) / s; qx = (bx + ty) / s; qy = 0.25f * s; qz = (ny + bz) / s
            }
            else -> {
                val s = sqrt(1f + nz - tx - by) * 2f
                qw = (ty - bx) / s; qx = (nx + tz) / s; qy = (ny + bz) / s; qz = 0.25f * s
            }
        }
        val ql = sqrt(qx * qx + qy * qy + qz * qz + qw * qw).coerceAtLeast(1e-6f)
        out[0] = qx / ql; out[1] = qy / ql; out[2] = qz / ql; out[3] = qw / ql
    }

    /** Large architectural wall/floor plane in XY at Z=0 facing +Z. */
    fun createWallPlane(engine: Engine, halfSize: Float = 36f): Mesh3D {
        val b = Builder()
        val a = b.addVertex(-halfSize, -halfSize, 0f, 0f, 0f, 1f, 0f, 0f)
        val c = b.addVertex(halfSize, -halfSize, 0f, 0f, 0f, 1f, 1f, 0f)
        val d = b.addVertex(halfSize, halfSize, 0f, 0f, 0f, 1f, 1f, 1f)
        val e = b.addVertex(-halfSize, halfSize, 0f, 0f, 0f, 1f, 0f, 1f)
        b.quad(a, c, d, e)
        return b.build(engine)
    }

    /** High-resolution smooth UV sphere (radius = 1.0). */
    fun createSphere(engine: Engine, stacks: Int = 24, slices: Int = 32): Mesh3D {
        val b = Builder()
        for (i in 0..stacks) {
            val v = i.toFloat() / stacks
            val phi = v * PI
            val sinP = sin(phi).toFloat()
            val cosP = cos(phi).toFloat()
            for (j in 0..slices) {
                val u = j.toFloat() / slices
                val theta = u * 2.0 * PI
                val nx = (cos(theta) * sinP).toFloat()
                val ny = -cosP
                val nz = (sin(theta) * sinP).toFloat()
                b.addVertex(nx, ny, nz, nx, ny, nz, u, v)
            }
        }
        val stride = slices + 1
        for (i in 0 until stacks) {
            for (j in 0 until slices) {
                val r1 = i * stride + j
                val r2 = (i + 1) * stride + j
                b.tri(r1, r2, r1 + 1)
                b.tri(r1 + 1, r2, r2 + 1)
            }
        }
        return b.build(engine)
    }

    /** Faceted 3D crystal gem (flat per-face normals so every facet sparkles like Ruby Crystal in Video 2). */
    fun createCrystalGem(engine: Engine): Mesh3D {
        val b = Builder()
        val t = ((1.0 + sqrt(5.0)) / 2.0).toFloat()
        val raw = arrayOf(
            floatArrayOf(-1f, t, 0f), floatArrayOf(1f, t, 0f), floatArrayOf(-1f, -t, 0f), floatArrayOf(1f, -t, 0f),
            floatArrayOf(0f, -1f, t), floatArrayOf(0f, 1f, t), floatArrayOf(0f, -1f, -t), floatArrayOf(0f, 1f, -t),
            floatArrayOf(t, 0f, -1f), floatArrayOf(t, 0f, 1f), floatArrayOf(-t, 0f, -1f), floatArrayOf(-t, 0f, 1f)
        ).map { v ->
            val l = sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2])
            floatArrayOf(v[0] / l, v[1] / l, v[2] / l)
        }
        val faces = arrayOf(
            intArrayOf(0, 11, 5), intArrayOf(0, 5, 1), intArrayOf(0, 1, 7), intArrayOf(0, 7, 10), intArrayOf(0, 10, 11),
            intArrayOf(1, 5, 9), intArrayOf(5, 11, 4), intArrayOf(11, 10, 2), intArrayOf(10, 7, 6), intArrayOf(7, 1, 8),
            intArrayOf(3, 9, 4), intArrayOf(3, 4, 2), intArrayOf(3, 2, 6), intArrayOf(3, 6, 8), intArrayOf(3, 8, 9),
            intArrayOf(4, 9, 5), intArrayOf(2, 4, 11), intArrayOf(6, 2, 10), intArrayOf(8, 6, 7), intArrayOf(9, 8, 1)
        )
        for (f in faces) {
            val v0 = raw[f[0]]; val v1 = raw[f[1]]; val v2 = raw[f[2]]
            val e1x = v1[0] - v0[0]; val e1y = v1[1] - v0[1]; val e1z = v1[2] - v0[2]
            val e2x = v2[0] - v0[0]; val e2y = v2[1] - v0[1]; val e2z = v2[2] - v0[2]
            val nx = e1y * e2z - e1z * e2y; val ny = e1z * e2x - e1x * e2z; val nz = e1x * e2y - e1y * e2x
            val a = b.addVertex(v0[0], v0[1], v0[2], nx, ny, nz, 0f, 0f)
            val c = b.addVertex(v1[0], v1[1], v1[2], nx, ny, nz, 1f, 0f)
            val d = b.addVertex(v2[0], v2[1], v2[2], nx, ny, nz, 0.5f, 1f)
            b.tri(a, c, d)
        }
        return b.build(engine)
    }

    /** Crisp 3D box centered at origin with unit dimensions (-0.5..+0.5), ideal for scaling into bars, shelves & speaker cabinets. */
    fun createUnitBox(engine: Engine): Mesh3D {
        val b = Builder()
        val h = 0.5f
        fun face(nx: Float, ny: Float, nz: Float, pts: Array<FloatArray>) {
            val a = b.addVertex(pts[0][0], pts[0][1], pts[0][2], nx, ny, nz, 0f, 0f)
            val c = b.addVertex(pts[1][0], pts[1][1], pts[1][2], nx, ny, nz, 1f, 0f)
            val d = b.addVertex(pts[2][0], pts[2][1], pts[2][2], nx, ny, nz, 1f, 1f)
            val e = b.addVertex(pts[3][0], pts[3][1], pts[3][2], nx, ny, nz, 0f, 1f)
            b.quad(a, c, d, e)
        }
        face(0f, 0f, 1f, arrayOf(floatArrayOf(-h, -h, h), floatArrayOf(h, -h, h), floatArrayOf(h, h, h), floatArrayOf(-h, h, h)))
        face(0f, 0f, -1f, arrayOf(floatArrayOf(h, -h, -h), floatArrayOf(-h, -h, -h), floatArrayOf(-h, h, -h), floatArrayOf(h, h, -h)))
        face(0f, 1f, 0f, arrayOf(floatArrayOf(-h, h, h), floatArrayOf(h, h, h), floatArrayOf(h, h, -h), floatArrayOf(-h, h, -h)))
        face(0f, -1f, 0f, arrayOf(floatArrayOf(-h, -h, -h), floatArrayOf(h, -h, -h), floatArrayOf(h, -h, h), floatArrayOf(-h, -h, h)))
        face(1f, 0f, 0f, arrayOf(floatArrayOf(h, -h, h), floatArrayOf(h, -h, -h), floatArrayOf(h, h, -h), floatArrayOf(h, h, h)))
        face(-1f, 0f, 0f, arrayOf(floatArrayOf(-h, -h, -h), floatArrayOf(-h, -h, h), floatArrayOf(-h, h, h), floatArrayOf(-h, h, -h)))
        return b.build(engine)
    }

    /** Beveled 3D gold/piano bar slab with strict CCW outward winding (clean edges, zero artifacts). */
    fun createBeveledBar(engine: Engine, halfW: Float = 0.58f, halfH: Float = 0.11f, halfD: Float = 0.38f, bev: Float = 0.025f): Mesh3D {
        val b = Builder()
        val iw = halfW - bev; val ih = halfH - bev
        // Strict CCW ring in XY so every side normal & cap faces outward
        val ring = arrayOf(
            floatArrayOf(-iw, -halfH), floatArrayOf(iw, -halfH),
            floatArrayOf(halfW, -ih), floatArrayOf(halfW, ih),
            floatArrayOf(iw, halfH), floatArrayOf(-iw, halfH),
            floatArrayOf(-halfW, ih), floatArrayOf(-halfW, -ih)
        )
        val n = ring.size
        for (i in 0 until n) {
            val p0 = ring[i]; val p1 = ring[(i + 1) % n]
            val dx = p1[0] - p0[0]; val dy = p1[1] - p0[1]
            val l = sqrt(dx * dx + dy * dy).coerceAtLeast(1e-5f)
            val nx = dy / l; val ny = -dx / l
            val a = b.addVertex(p0[0], p0[1], halfD, nx, ny, 0f, i.toFloat() / n, 1f)
            val c = b.addVertex(p0[0], p0[1], -halfD, nx, ny, 0f, i.toFloat() / n, 0f)
            val d = b.addVertex(p1[0], p1[1], -halfD, nx, ny, 0f, (i + 1f) / n, 0f)
            val e = b.addVertex(p1[0], p1[1], halfD, nx, ny, 0f, (i + 1f) / n, 1f)
            b.quad(a, c, d, e)
        }
        val cf = b.addVertex(0f, 0f, halfD, 0f, 0f, 1f, 0.5f, 0.5f)
        val cb = b.addVertex(0f, 0f, -halfD, 0f, 0f, -1f, 0.5f, 0.5f)
        for (i in 0 until n) {
            val p0 = ring[i]; val p1 = ring[(i + 1) % n]
            val f0 = b.addVertex(p0[0], p0[1], halfD, 0f, 0f, 1f, 0.5f + p0[0], 0.5f + p0[1])
            val f1 = b.addVertex(p1[0], p1[1], halfD, 0f, 0f, 1f, 0.5f + p1[0], 0.5f + p1[1])
            b.tri(cf, f0, f1)
            val b0 = b.addVertex(p0[0], p0[1], -halfD, 0f, 0f, -1f, 0.5f + p0[0], 0.5f + p0[1])
            val b1 = b.addVertex(p1[0], p1[1], -halfD, 0f, 0f, -1f, 0.5f + p1[0], 0.5f + p1[1])
            b.tri(cb, b1, b0)
        }
        return b.build(engine)
    }

    /** Curved ceramic mechanical keycap (Videos 7, 8, 9) arched smoothly across X/Y. */
    fun createCurvedKey(engine: Engine): Mesh3D {
        val b = Builder()
        val cols = 10; val rows = 6
        val hw = 0.46f; val hh = 0.34f; val thick = 0.14f
        fun zTop(u: Float, v: Float): Float {
            val x = (u - 0.5f) * 2f
            val y = (v - 0.5f) * 2f
            return thick * 0.5f + 0.06f * (1f - x * x * 0.65f) - 0.04f * y * y
        }
        // Top arched face
        val topIdx = IntArray((rows + 1) * (cols + 1))
        for (r in 0..rows) for (c in 0..cols) {
            val u = c.toFloat() / cols; val v = r.toFloat() / rows
            val x = (u - 0.5f) * 2f * hw; val y = (v - 0.5f) * 2f * hh
            val z = zTop(u, v)
            val nx = (u - 0.5f) * 0.35f; val ny = (v - 0.5f) * 0.25f; val nz = 1f
            topIdx[r * (cols + 1) + c] = b.addVertex(x, y, z, nx, ny, nz, u, v)
        }
        for (r in 0 until rows) for (c in 0 until cols) {
            val a = topIdx[r * (cols + 1) + c]; val c1 = a + 1
            val d = topIdx[(r + 1) * (cols + 1) + c]; val e = d + 1
            b.quad(a, c1, e, d)
        }
        // Extruded perimeter skirt down to -thick * 0.5f
        val zBot = -thick * 0.5f
        fun wallStrip(u0: Float, v0: Float, u1: Float, v1: Float, nx: Float, ny: Float) {
            val x0 = (u0 - 0.5f) * 2f * hw; val y0 = (v0 - 0.5f) * 2f * hh
            val x1 = (u1 - 0.5f) * 2f * hw; val y1 = (v1 - 0.5f) * 2f * hh
            val a = b.addVertex(x0, y0, zTop(u0, v0), nx, ny, 0f, u0, 1f)
            val c = b.addVertex(x0, y0, zBot, nx, ny, 0f, u0, 0f)
            val d = b.addVertex(x1, y1, zBot, nx, ny, 0f, u1, 0f)
            val e = b.addVertex(x1, y1, zTop(u1, v1), nx, ny, 0f, u1, 1f)
            b.quad(a, c, d, e)
        }
        for (c in 0 until cols) {
            val u0 = c.toFloat() / cols; val u1 = (c + 1f) / cols
            wallStrip(u0, 0f, u1, 0f, 0f, -1f)
            wallStrip(u1, 1f, u0, 1f, 0f, 1f)
        }
        for (r in 0 until rows) {
            val v0 = r.toFloat() / rows; val v1 = (r + 1f) / rows
            wallStrip(1f, v0, 1f, v1, 1f, 0f)
            wallStrip(0f, v1, 0f, v0, -1f, 0f)
        }
        return b.build(engine)
    }

    /** Solid 3D cylinder along Z from -0.5 to +0.5 with radius = 1.0 (for mounting rods, sockets, neon cylinders & drum discs). */
    fun createCylinderZ(engine: Engine, segments: Int = 24): Mesh3D {
        val b = Builder()
        val hz = 0.5f
        for (i in 0 until segments) {
            val a0 = (2.0 * PI * i / segments)
            val a1 = (2.0 * PI * (i + 1) / segments)
            val c0 = cos(a0).toFloat(); val s0 = sin(a0).toFloat()
            val c1 = cos(a1).toFloat(); val s1 = sin(a1).toFloat()
            val v0 = b.addVertex(c0, s0, hz, c0, s0, 0f, i.toFloat() / segments, 1f)
            val v1 = b.addVertex(c0, s0, -hz, c0, s0, 0f, i.toFloat() / segments, 0f)
            val v2 = b.addVertex(c1, s1, -hz, c1, s1, 0f, (i + 1f) / segments, 0f)
            val v3 = b.addVertex(c1, s1, hz, c1, s1, 0f, (i + 1f) / segments, 1f)
            b.quad(v0, v1, v2, v3)
        }
        val cf = b.addVertex(0f, 0f, hz, 0f, 0f, 1f, 0.5f, 0.5f)
        val cb = b.addVertex(0f, 0f, -hz, 0f, 0f, -1f, 0.5f, 0.5f)
        for (i in 0 until segments) {
            val a0 = (2.0 * PI * i / segments)
            val a1 = (2.0 * PI * (i + 1) / segments)
            val c0 = cos(a0).toFloat(); val s0 = sin(a0).toFloat()
            val c1 = cos(a1).toFloat(); val s1 = sin(a1).toFloat()
            val f0 = b.addVertex(c0, s0, hz, 0f, 0f, 1f, 0.5f + c0 * 0.5f, 0.5f + s0 * 0.5f)
            val f1 = b.addVertex(c1, s1, hz, 0f, 0f, 1f, 0.5f + c1 * 0.5f, 0.5f + s1 * 0.5f)
            b.tri(cf, f0, f1)
            val b0 = b.addVertex(c0, s0, -hz, 0f, 0f, -1f, 0.5f + c0 * 0.5f, 0.5f + s0 * 0.5f)
            val b1 = b.addVertex(c1, s1, -hz, 0f, 0f, -1f, 0.5f + c1 * 0.5f, 0.5f + s1 * 0.5f)
            b.tri(cb, b1, b0)
        }
        return b.build(engine)
    }

    /** True hollow open-ended 3D Boomwhacker pipe along X (-0.5..+0.5) with outer + inner barrel and annular rims! */
    fun createHollowTubeX(engine: Engine, outerR: Float = 0.22f, innerR: Float = 0.165f, halfLen: Float = 0.58f, segments: Int = 26): Mesh3D {
        val b = Builder()
        for (i in 0 until segments) {
            val a0 = 2.0 * PI * i / segments
            val a1 = 2.0 * PI * (i + 1) / segments
            val c0 = cos(a0).toFloat(); val s0 = sin(a0).toFloat()
            val c1 = cos(a1).toFloat(); val s1 = sin(a1).toFloat()
            // Outer wall
            val o0 = b.addVertex(-halfLen, c0 * outerR, s0 * outerR, 0f, c0, s0, 0f, i.toFloat() / segments)
            val o1 = b.addVertex(halfLen, c0 * outerR, s0 * outerR, 0f, c0, s0, 1f, i.toFloat() / segments)
            val o2 = b.addVertex(halfLen, c1 * outerR, s1 * outerR, 0f, c1, s1, 1f, (i + 1f) / segments)
            val o3 = b.addVertex(-halfLen, c1 * outerR, s1 * outerR, 0f, c1, s1, 0f, (i + 1f) / segments)
            b.quad(o0, o3, o2, o1)
            // Inner wall (inward normals!)
            val i0 = b.addVertex(-halfLen, c0 * innerR, s0 * innerR, 0f, -c0, -s0, 0f, i.toFloat() / segments)
            val i1 = b.addVertex(halfLen, c0 * innerR, s0 * innerR, 0f, -c0, -s0, 1f, i.toFloat() / segments)
            val i2 = b.addVertex(halfLen, c1 * innerR, s1 * innerR, 0f, -c1, -s1, 1f, (i + 1f) / segments)
            val i3 = b.addVertex(-halfLen, c1 * innerR, s1 * innerR, 0f, -c1, -s1, 0f, (i + 1f) / segments)
            b.quad(i0, i1, i2, i3)
            // Right (+X) annular rim
            val r0 = b.addVertex(halfLen, c0 * outerR, s0 * outerR, 1f, 0f, 0f, 1f, 0f)
            val r1 = b.addVertex(halfLen, c0 * innerR, s0 * innerR, 1f, 0f, 0f, 0f, 0f)
            val r2 = b.addVertex(halfLen, c1 * innerR, s1 * innerR, 1f, 0f, 0f, 0f, 1f)
            val r3 = b.addVertex(halfLen, c1 * outerR, s1 * outerR, 1f, 0f, 0f, 1f, 1f)
            b.quad(r0, r3, r2, r1)
            // Left (-X) annular rim
            val l0 = b.addVertex(-halfLen, c0 * outerR, s0 * outerR, -1f, 0f, 0f, 1f, 0f)
            val l1 = b.addVertex(-halfLen, c0 * innerR, s0 * innerR, -1f, 0f, 0f, 0f, 0f)
            val l2 = b.addVertex(-halfLen, c1 * innerR, s1 * innerR, -1f, 0f, 0f, 0f, 1f)
            val l3 = b.addVertex(-halfLen, c1 * outerR, s1 * outerR, -1f, 0f, 0f, 1f, 1f)
            b.quad(l0, l1, l2, l3)
        }
        return b.build(engine)
    }

    /** True open-ended hollow glass pipe along Z (-0.5..+0.5) with outer + inner barrel and annular rims (zero end-caps!). */
    fun createHollowPipeZ(engine: Engine, outerR: Float = 1.0f, innerR: Float = 0.78f, segments: Int = 24): Mesh3D {
        val b = Builder()
        val hz = 0.5f
        for (i in 0 until segments) {
            val a0 = 2.0 * PI * i / segments
            val a1 = 2.0 * PI * (i + 1) / segments
            val c0 = cos(a0).toFloat(); val s0 = sin(a0).toFloat()
            val c1 = cos(a1).toFloat(); val s1 = sin(a1).toFloat()
            // Outer wall (outward normals)
            val o0 = b.addVertex(c0 * outerR, s0 * outerR, hz, c0, s0, 0f, i.toFloat() / segments, 1f)
            val o1 = b.addVertex(c0 * outerR, s0 * outerR, -hz, c0, s0, 0f, i.toFloat() / segments, 0f)
            val o2 = b.addVertex(c1 * outerR, s1 * outerR, -hz, c1, s1, 0f, (i + 1f) / segments, 0f)
            val o3 = b.addVertex(c1 * outerR, s1 * outerR, hz, c1, s1, 0f, (i + 1f) / segments, 1f)
            b.quad(o0, o1, o2, o3)
            // Inner wall (inward normals so marble is visible inside!)
            val i0 = b.addVertex(c0 * innerR, s0 * innerR, hz, -c0, -s0, 0f, i.toFloat() / segments, 1f)
            val i1 = b.addVertex(c0 * innerR, s0 * innerR, -hz, -c0, -s0, 0f, i.toFloat() / segments, 0f)
            val i2 = b.addVertex(c1 * innerR, s1 * innerR, -hz, -c1, -s1, 0f, (i + 1f) / segments, 0f)
            val i3 = b.addVertex(c1 * innerR, s1 * innerR, hz, -c1, -s1, 0f, (i + 1f) / segments, 1f)
            b.quad(i0, i3, i2, i1)
            // +Z open mouth annular rim
            val f0 = b.addVertex(c0 * innerR, s0 * innerR, hz, 0f, 0f, 1f, 0f, 0f)
            val f1 = b.addVertex(c0 * outerR, s0 * outerR, hz, 0f, 0f, 1f, 1f, 0f)
            val f2 = b.addVertex(c1 * outerR, s1 * outerR, hz, 0f, 0f, 1f, 1f, 1f)
            val f3 = b.addVertex(c1 * innerR, s1 * innerR, hz, 0f, 0f, 1f, 0f, 1f)
            b.quad(f0, f1, f2, f3)
            // -Z open mouth annular rim
            val b0 = b.addVertex(c0 * innerR, s0 * innerR, -hz, 0f, 0f, -1f, 0f, 0f)
            val b1 = b.addVertex(c0 * outerR, s0 * outerR, -hz, 0f, 0f, -1f, 1f, 0f)
            val b2 = b.addVertex(c1 * outerR, s1 * outerR, -hz, 0f, 0f, -1f, 1f, 1f)
            val b3 = b.addVertex(c1 * innerR, s1 * innerR, -hz, 0f, 0f, -1f, 0f, 1f)
            b.quad(b0, b3, b2, b1)
        }
        return b.build(engine)
    }

    /** 6-sided extruded hexagonal prism along Z (Action / FireLava / Orbit pads). */
    fun createHexPrismZ(engine: Engine): Mesh3D = createCylinderZ(engine, segments = 6)

    /** Smooth sculpted 3D minimalist studio figurine torso/head lathe (Video 1 Pop Toy Studio — real 3D, not 2D clip-art!). */
    fun createSculptedFigurine(engine: Engine, slices: Int = 22): Mesh3D {
        val b = Builder()
        // Profile (height y from 0..1.45, radius r)
        val profile = arrayOf(
            floatArrayOf(0.00f, 0.00f),
            floatArrayOf(0.02f, 0.24f),
            floatArrayOf(0.18f, 0.28f),
            floatArrayOf(0.48f, 0.25f),
            floatArrayOf(0.72f, 0.16f), // neck
            floatArrayOf(0.84f, 0.30f),
            floatArrayOf(1.06f, 0.36f), // head equator
            floatArrayOf(1.28f, 0.30f),
            floatArrayOf(1.40f, 0.16f),
            floatArrayOf(1.45f, 0.00f)
        )
        val rings = profile.size
        for (i in 0 until rings) {
            val py = profile[i][0]; val pr = profile[i][1]
            val dy = profile[(i + 1).coerceAtMost(rings - 1)][0] - profile[(i - 1).coerceAtLeast(0)][0]
            val dr = profile[(i + 1).coerceAtMost(rings - 1)][1] - profile[(i - 1).coerceAtLeast(0)][1]
            val nl = sqrt(dy * dy + dr * dr).coerceAtLeast(1e-5f)
            val nr = dy / nl; val ny = -dr / nl
            for (j in 0..slices) {
                val u = j.toFloat() / slices
                val ang = u * 2.0 * PI
                val ca = cos(ang).toFloat(); val sa = sin(ang).toFloat()
                b.addVertex(ca * pr, py, sa * pr, ca * nr, ny, sa * nr, u, i.toFloat() / (rings - 1))
            }
        }
        val stride = slices + 1
        for (i in 0 until rings - 1) for (j in 0 until slices) {
            val r1 = i * stride + j
            val r2 = (i + 1) * stride + j
            b.quad(r1, r1 + 1, r2 + 1, r2)
        }
        return b.build(engine)
    }
}
