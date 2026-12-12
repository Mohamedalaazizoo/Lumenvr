package com.lumen.vr

import android.opengl.GLES20.*
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import android.os.SystemClock
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Side-by-side stereo renderer for the home environment. */
class VrRenderer(private val head: HeadTracker, private val onFps: (Int) -> Unit) : GLSurfaceView.Renderer {
    private class Mesh(val mode: Int, data: List<Float>) {
        val count = data.size / 7
        val buffer: FloatBuffer = ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder())
            .asFloatBuffer().put(data.toFloatArray())
    }

    private val meshes = mutableListOf<Mesh>()
    private var program = 0
    private var width = 1
    private var height = 1
    private var frames = 0
    private var since = 0L
    private val view = FloatArray(16)
    private val projection = FloatArray(16)
    private val eye = FloatArray(16)
    private val eyeView = FloatArray(16)
    private val mvp = FloatArray(16)
    private val halfIpd = 0.032f

    private fun MutableList<Float>.v(x: Float, y: Float, z: Float, c: FloatArray) {
        add(x); add(y); add(z); c.forEach { add(it) }
    }
    private fun rgb(hex: Int, a: Float = 1f) = floatArrayOf(
        (hex shr 16 and 255) / 255f, (hex shr 8 and 255) / 255f, (hex and 255) / 255f, a)

    // Dusk sky: warm horizon fading into deep indigo.
    private fun sky(): Mesh {
        val d = mutableListOf<Float>()
        val heights = floatArrayOf(-90f, -8f, 2f, 14f, 38f, 90f)
        val colors = intArrayOf(0x0d0c18, 0x2a2140, 0xe79a72, 0x8a5d91, 0x2b2a63, 0x0b0d26)
        for (r in 0 until heights.size - 1) for (s in 0 until 48) {
            fun point(row: Int, seg: Int) {
                val lat = heights[row] * PI.toFloat() / 180f
                val lon = seg * 2f * PI.toFloat() / 48f
                d.v(40f * cos(lat) * sin(lon), 40f * sin(lat), -40f * cos(lat) * cos(lon), rgb(colors[row]))
            }
            point(r, s); point(r + 1, s); point(r + 1, s + 1)
            point(r, s); point(r + 1, s + 1); point(r, s + 1)
        }
        return Mesh(GL_TRIANGLES, d)
    }

    // Concentric floor rings give a stable horizon reference.
    private fun floor(): Mesh {
        val d = mutableListOf<Float>()
        val c = rgb(0xb8a6ff, 0.28f)
        for (ring in 1..8) for (s in 0 until 64) for (e in 0..1) {
            val a = (s + e) * 2f * PI.toFloat() / 64f
            d.v(ring * sin(a), -1.6f, ring * cos(a), c)
        }
        return Mesh(GL_LINES, d)
    }

    // A curved glass panel centred at the given heading, 2.4 m away.
    private fun panel(centre: Float, span: Float, low: Float, high: Float): List<Mesh> {
        val fill = mutableListOf<Float>()
        val rim = mutableListOf<Float>()
        val glass = rgb(0x1b1c3a, 0.72f)
        val edge = rgb(0xffc7a1, 0.9f)
        fun point(list: MutableList<Float>, i: Int, y: Float, c: FloatArray) {
            val a = (centre - span / 2 + span * i / 16) * PI.toFloat() / 180f
            list.v(2.4f * sin(a), y, -2.4f * cos(a), c)
        }
        for (i in 0 until 16) {
            point(fill, i, low, glass); point(fill, i + 1, low, glass); point(fill, i + 1, high, glass)
            point(fill, i, low, glass); point(fill, i + 1, high, glass); point(fill, i, high, glass)
            point(rim, i, high, edge); point(rim, i + 1, high, edge)
            point(rim, i, low, edge); point(rim, i + 1, low, edge)
        }
        for (i in intArrayOf(0, 16)) { point(rim, i, low, edge); point(rim, i, high, edge) }
        return listOf(Mesh(GL_TRIANGLES, fill), Mesh(GL_LINES, rim))
    }

    private fun shader(type: Int, source: String): Int {
        val id = glCreateShader(type)
        glShaderSource(id, source)
        glCompileShader(id)
        val ok = IntArray(1)
        glGetShaderiv(id, GL_COMPILE_STATUS, ok, 0)
        check(ok[0] != 0) { glGetShaderInfoLog(id) }
        return id
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        program = glCreateProgram()
        glAttachShader(program, shader(GL_VERTEX_SHADER,
            "uniform mat4 m; attribute vec3 p; attribute vec4 c; varying vec4 v; void main(){v=c; gl_Position=m*vec4(p,1.0);}"))
        glAttachShader(program, shader(GL_FRAGMENT_SHADER,
            "precision mediump float; varying vec4 v; void main(){gl_FragColor=v;}"))
        glLinkProgram(program)
        meshes.clear()
        meshes.add(sky())
        meshes.add(floor())
        meshes.addAll(panel(0f, 46f, -0.55f, 0.55f))
        meshes.addAll(panel(-43f, 28f, -0.4f, 0.4f))
        meshes.addAll(panel(43f, 28f, -0.4f, 0.4f))
        meshes.addAll(panel(0f, 26f, -0.85f, -0.68f))
        glEnable(GL_BLEND)
        glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA)
    }

    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
        width = w; height = h
        Matrix.perspectiveM(projection, 0, 90f, (w / 2f) / h, 0.1f, 100f)
    }

    override fun onDrawFrame(gl: GL10?) {
        head.view(view)
        glClear(GL_COLOR_BUFFER_BIT)
        glUseProgram(program)
        val p = glGetAttribLocation(program, "p")
        val c = glGetAttribLocation(program, "c")
        val m = glGetUniformLocation(program, "m")
        glEnableVertexAttribArray(p)
        glEnableVertexAttribArray(c)
        for (side in 0..1) {
            glViewport(side * width / 2, 0, width / 2, height)
            Matrix.setIdentityM(eye, 0)
            Matrix.translateM(eye, 0, if (side == 0) halfIpd else -halfIpd, 0f, 0f)
            Matrix.multiplyMM(eyeView, 0, eye, 0, view, 0)
            Matrix.multiplyMM(mvp, 0, projection, 0, eyeView, 0)
            glUniformMatrix4fv(m, 1, false, mvp, 0)
            for (mesh in meshes) {
                mesh.buffer.position(0)
                glVertexAttribPointer(p, 3, GL_FLOAT, false, 28, mesh.buffer)
                mesh.buffer.position(3)
                glVertexAttribPointer(c, 4, GL_FLOAT, false, 28, mesh.buffer)
                glDrawArrays(mesh.mode, 0, mesh.count)
            }
        }
        frames++
        val now = SystemClock.elapsedRealtime()
        if (now - since >= 1000) { onFps((frames * 1000 / (now - since)).toInt()); frames = 0; since = now }
    }
}
