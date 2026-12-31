package com.example.game.engine

import android.opengl.GLES20
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import kotlin.math.sqrt

class MeshBuilder {
    val positions = ArrayList<Float>(1024)
    val normals = ArrayList<Float>(1024)
    val uvs = ArrayList<Float>(1024)
    val indices = ArrayList<Short>(1536)

    val vertexCount: Int get() = positions.size / 3

    fun addVertex(
        x: Float,
        y: Float,
        z: Float,
        nx: Float = 0f,
        ny: Float = 1f,
        nz: Float = 0f,
        u: Float = 0f,
        v: Float = 0f,
    ): Int {
        val idx = vertexCount
        positions.add(x); positions.add(y); positions.add(z)
        normals.add(nx); normals.add(ny); normals.add(nz)
        uvs.add(u); uvs.add(v)
        return idx
    }

    fun addTriangle(a: Int, b: Int, c: Int) {
        indices.add(a.toShort())
        indices.add(b.toShort())
        indices.add(c.toShort())
    }

    fun addQuad(a: Int, b: Int, c: Int, d: Int) {
        addTriangle(a, b, c)
        addTriangle(a, c, d)
    }

    fun recomputeSmoothNormals() {
        val nCount = normals.size
        for (i in 0 until nCount) normals[i] = 0f

        var t = 0
        while (t + 2 < indices.size) {
            val ia = (indices[t].toInt() and 0xFFFF) * 3
            val ib = (indices[t + 1].toInt() and 0xFFFF) * 3
            val ic = (indices[t + 2].toInt() and 0xFFFF) * 3

            val ax = positions[ia]; val ay = positions[ia + 1]; val az = positions[ia + 2]
            val bx = positions[ib]; val by = positions[ib + 1]; val bz = positions[ib + 2]
            val cx = positions[ic]; val cy = positions[ic + 1]; val cz = positions[ic + 2]

            val ux = bx - ax; val uy = by - ay; val uz = bz - az
            val vx = cx - ax; val vy = cy - ay; val vz = cz - az

            val nx = uy * vz - uz * vy
            val ny = uz * vx - ux * vz
            val nz = ux * vy - uy * vx

            normals[ia] += nx; normals[ia + 1] += ny; normals[ia + 2] += nz
            normals[ib] += nx; normals[ib + 1] += ny; normals[ib + 2] += nz
            normals[ic] += nx; normals[ic + 1] += ny; normals[ic + 2] += nz
            t += 3
        }

        var i = 0
        while (i < nCount) {
            val nx = normals[i]; val ny = normals[i + 1]; val nz = normals[i + 2]
            val len = sqrt(nx * nx + ny * ny + nz * nz)
            if (len > 1e-5f) {
                normals[i] = nx / len
                normals[i + 1] = ny / len
                normals[i + 2] = nz / len
            } else {
                normals[i] = 0f; normals[i + 1] = 1f; normals[i + 2] = 0f
            }
            i += 3
        }
    }

    fun build(): GlMesh {
        val posArr = positions.toFloatArray()
        val normArr = normals.toFloatArray()
        val uvArr = uvs.toFloatArray()
        val idxArr = indices.toShortArray()
        return GlMesh(posArr, normArr, uvArr, idxArr)
    }
}

class GlMesh(
    positions: FloatArray,
    normals: FloatArray,
    uvs: FloatArray,
    indices: ShortArray,
) {
    private val posBuffer: FloatBuffer = makeFloatBuffer(positions)
    private val normBuffer: FloatBuffer = makeFloatBuffer(normals)
    private val uvBuffer: FloatBuffer = makeFloatBuffer(uvs)
    private val indexBuffer: ShortBuffer = makeShortBuffer(indices)
    val indexCount: Int = indices.size

    fun draw(posAttr: Int, normAttr: Int, uvAttr: Int = -1) {
        if (posAttr >= 0) {
            posBuffer.position(0)
            GLES20.glEnableVertexAttribArray(posAttr)
            GLES20.glVertexAttribPointer(posAttr, 3, GLES20.GL_FLOAT, false, 0, posBuffer)
        }
        if (normAttr >= 0) {
            normBuffer.position(0)
            GLES20.glEnableVertexAttribArray(normAttr)
            GLES20.glVertexAttribPointer(normAttr, 3, GLES20.GL_FLOAT, false, 0, normBuffer)
        }
        if (uvAttr >= 0) {
            uvBuffer.position(0)
            GLES20.glEnableVertexAttribArray(uvAttr)
            GLES20.glVertexAttribPointer(uvAttr, 2, GLES20.GL_FLOAT, false, 0, uvBuffer)
        }
        indexBuffer.position(0)
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, indexCount, GLES20.GL_UNSIGNED_SHORT, indexBuffer)
    }

    companion object {
        private fun makeFloatBuffer(data: FloatArray): FloatBuffer =
            ByteBuffer.allocateDirect(data.size * 4)
                .order(ByteOrder.nativeOrder())
                .asFloatBuffer()
                .apply {
                    put(data)
                    position(0)
                }

        private fun makeShortBuffer(data: ShortArray): ShortBuffer =
            ByteBuffer.allocateDirect(data.size * 2)
                .order(ByteOrder.nativeOrder())
                .asShortBuffer()
                .apply {
                    put(data)
                    position(0)
                }
    }
}
