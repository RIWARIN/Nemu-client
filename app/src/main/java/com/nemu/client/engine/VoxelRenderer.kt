package com.nemu.client.engine

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import kotlin.math.cos
import kotlin.math.sin
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

class VoxelRenderer(private val world: VoxelWorld) : GLSurfaceView.Renderer {
    @Volatile private var yaw = 0f
    @Volatile private var pitch = -0.16f
    private var cameraX = VoxelWorld.WIDTH / 2f
    private var cameraZ = VoxelWorld.DEPTH - 3f
    private var cameraY = 7f
    private var program = 0
    private var vertexBuffer: FloatBuffer? = null
    private var vertexCount = 0
    private var meshDirty = true
    private val projection = FloatArray(16)
    private val view = FloatArray(16)
    private val viewProjection = FloatArray(16)
    private val model = FloatArray(16)
    private val mvp = FloatArray(16)
    private var positionHandle = 0
    private var colorHandle = 0
    private var matrixHandle = 0
    private var lastSurfaceWidth = 1
    private var lastSurfaceHeight = 1

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.035f, 0.055f, 0.085f, 1f)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
        program = createProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        positionHandle = GLES20.glGetAttribLocation(program, "aPosition")
        colorHandle = GLES20.glGetAttribLocation(program, "aColor")
        matrixHandle = GLES20.glGetUniformLocation(program, "uMvp")
        updateCameraHeight()
        meshDirty = true
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        lastSurfaceWidth = width.coerceAtLeast(1)
        lastSurfaceHeight = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, lastSurfaceWidth, lastSurfaceHeight)
        val ratio = lastSurfaceWidth.toFloat() / lastSurfaceHeight.toFloat()
        Matrix.perspectiveM(projection, 0, 68f, ratio, 0.1f, 90f)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        if (meshDirty || vertexBuffer == null) rebuildMesh()
        val dx = sin(yaw) * cos(pitch)
        val dy = sin(pitch)
        val dz = -cos(yaw) * cos(pitch)
        Matrix.setLookAtM(view, 0, cameraX, cameraY, cameraZ,
            cameraX + dx, cameraY + dy, cameraZ + dz, 0f, 1f, 0f)
        Matrix.multiplyMM(viewProjection, 0, projection, 0, view, 0)
        Matrix.setIdentityM(model, 0)
        Matrix.multiplyMM(mvp, 0, viewProjection, 0, model, 0)

        GLES20.glUseProgram(program)
        GLES20.glUniformMatrix4fv(matrixHandle, 1, false, mvp, 0)
        val buffer = vertexBuffer ?: return
        buffer.position(0)
        GLES20.glEnableVertexAttribArray(positionHandle)
        GLES20.glEnableVertexAttribArray(colorHandle)
        buffer.position(0)
        GLES20.glVertexAttribPointer(positionHandle, 3, GLES20.GL_FLOAT, false, STRIDE_BYTES, buffer)
        buffer.position(3)
        GLES20.glVertexAttribPointer(colorHandle, 3, GLES20.GL_FLOAT, false, STRIDE_BYTES, buffer)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
        GLES20.glDisableVertexAttribArray(positionHandle)
        GLES20.glDisableVertexAttribArray(colorHandle)
    }

    fun look(deltaX: Float, deltaY: Float) {
        yaw += deltaX * 0.006f
        pitch = (pitch - deltaY * 0.006f).coerceIn(-1.15f, 0.75f)
    }

    fun move(forward: Float, strafe: Float) {
        val speed = 0.48f
        val nextX = cameraX + (sin(yaw) * forward + cos(yaw) * strafe) * speed
        val nextZ = cameraZ + (-cos(yaw) * forward + sin(yaw) * strafe) * speed
        cameraX = nextX.coerceIn(1.2f, VoxelWorld.WIDTH - 1.2f)
        cameraZ = nextZ.coerceIn(1.2f, VoxelWorld.DEPTH - 1.2f)
        updateCameraHeight()
    }

    fun breakBlock() {
        val hit = traceBlock() ?: return
        world.set(hit.x, hit.y, hit.z, VoxelWorld.AIR)
        world.save()
        meshDirty = true
        updateCameraHeight()
    }

    fun placeBlock() {
        val hit = traceBlock() ?: return
        val target = hit.x + hit.nx
        val targetY = hit.y + hit.ny
        val targetZ = hit.z + hit.nz
        if (world.get(target, targetY, targetZ) == VoxelWorld.AIR &&
            targetY in 0 until VoxelWorld.HEIGHT && targetXSafe(target) && targetZ in 0 until VoxelWorld.DEPTH) {
            world.set(target, targetY, targetZ, VoxelWorld.GRASS)
            world.save()
            meshDirty = true
        }
    }

    fun resetWorld() {
        world.reset()
        cameraX = VoxelWorld.WIDTH / 2f
        cameraZ = VoxelWorld.DEPTH - 3f
        yaw = 0f
        pitch = -0.16f
        updateCameraHeight()
        meshDirty = true
    }

    private fun targetXSafe(x: Int) = x in 0 until VoxelWorld.WIDTH

    private data class Hit(val x: Int, val y: Int, val z: Int, val nx: Int, val ny: Int, val nz: Int)

    private fun traceBlock(): Hit? {
        val dx = sin(yaw) * cos(pitch)
        val dy = sin(pitch)
        val dz = -cos(yaw) * cos(pitch)
        var previousX = cameraX.toInt()
        var previousY = cameraY.toInt()
        var previousZ = cameraZ.toInt()
        var distance = 0.2f
        while (distance <= 6f) {
            val x = (cameraX + dx * distance).toInt()
            val y = (cameraY + dy * distance).toInt()
            val z = (cameraZ + dz * distance).toInt()
            if (x != previousX || y != previousY || z != previousZ) {
                if (world.get(x, y, z) != VoxelWorld.AIR) {
                    return Hit(x, y, z, previousX - x, previousY - y, previousZ - z)
                }
                previousX = x; previousY = y; previousZ = z
            }
            distance += 0.08f
        }
        return null
    }

    private fun updateCameraHeight() {
        val x = cameraX.toInt().coerceIn(0, VoxelWorld.WIDTH - 1)
        val z = cameraZ.toInt().coerceIn(0, VoxelWorld.DEPTH - 1)
        cameraY = (world.surfaceHeight(x, z) + 1.55f).coerceAtMost(VoxelWorld.HEIGHT - 0.5f)
    }

    private fun rebuildMesh() {
        val data = ArrayList<Float>(120_000)
        for (x in 0 until VoxelWorld.WIDTH) for (y in 0 until VoxelWorld.HEIGHT) for (z in 0 until VoxelWorld.DEPTH) {
            val block = world.get(x, y, z)
            if (block == VoxelWorld.AIR) continue
            val base = when (block) {
                VoxelWorld.GRASS -> floatArrayOf(0.30f, 0.70f, 0.32f)
                VoxelWorld.DIRT -> floatArrayOf(0.48f, 0.31f, 0.19f)
                VoxelWorld.STONE -> floatArrayOf(0.48f, 0.52f, 0.57f)
                VoxelWorld.WOOD -> floatArrayOf(0.48f, 0.29f, 0.13f)
                else -> floatArrayOf(0.8f, 0.8f, 0.8f)
            }
            if (world.get(x, y + 1, z) == VoxelWorld.AIR) addFace(data, x, y, z, 0, base, 1.0f)
            if (world.get(x, y - 1, z) == VoxelWorld.AIR) addFace(data, x, y, z, 1, base, 0.52f)
            if (world.get(x + 1, y, z) == VoxelWorld.AIR) addFace(data, x, y, z, 2, base, 0.78f)
            if (world.get(x - 1, y, z) == VoxelWorld.AIR) addFace(data, x, y, z, 3, base, 0.78f)
            if (world.get(x, y, z + 1) == VoxelWorld.AIR) addFace(data, x, y, z, 4, base, 0.65f)
            if (world.get(x, y, z - 1) == VoxelWorld.AIR) addFace(data, x, y, z, 5, base, 0.88f)
        }
        val floats = FloatArray(data.size)
        for (i in data.indices) floats[i] = data[i]
        vertexBuffer = ByteBuffer.allocateDirect(floats.size * 4).order(ByteOrder.nativeOrder())
            .asFloatBuffer().apply { put(floats); position(0) }
        vertexCount = floats.size / FLOATS_PER_VERTEX
        meshDirty = false
    }

    private fun addFace(out: MutableList<Float>, x: Int, y: Int, z: Int, face: Int, color: FloatArray, shade: Float) {
        val x0 = x.toFloat(); val y0 = y.toFloat(); val z0 = z.toFloat()
        val x1 = x0 + 1f; val y1 = y0 + 1f; val z1 = z0 + 1f
        val vertices = when (face) {
            0 -> arrayOf(floatArrayOf(x0,y1,z0), floatArrayOf(x0,y1,z1), floatArrayOf(x1,y1,z1), floatArrayOf(x1,y1,z0))
            1 -> arrayOf(floatArrayOf(x0,y0,z1), floatArrayOf(x0,y0,z0), floatArrayOf(x1,y0,z0), floatArrayOf(x1,y0,z1))
            2 -> arrayOf(floatArrayOf(x1,y0,z1), floatArrayOf(x1,y0,z0), floatArrayOf(x1,y1,z0), floatArrayOf(x1,y1,z1))
            3 -> arrayOf(floatArrayOf(x0,y0,z0), floatArrayOf(x0,y0,z1), floatArrayOf(x0,y1,z1), floatArrayOf(x0,y1,z0))
            4 -> arrayOf(floatArrayOf(x1,y0,z1), floatArrayOf(x0,y0,z1), floatArrayOf(x0,y1,z1), floatArrayOf(x1,y1,z1))
            else -> arrayOf(floatArrayOf(x0,y0,z0), floatArrayOf(x1,y0,z0), floatArrayOf(x1,y1,z0), floatArrayOf(x0,y1,z0))
        }
        val order = intArrayOf(0, 1, 2, 0, 2, 3)
        for (index in order) {
            val v = vertices[index]
            out.add(v[0]); out.add(v[1]); out.add(v[2])
            out.add(color[0] * shade); out.add(color[1] * shade); out.add(color[2] * shade)
        }
    }

    private fun createProgram(vertexSource: String, fragmentSource: String): Int {
        val vertex = compileShader(GLES20.GL_VERTEX_SHADER, vertexSource)
        val fragment = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSource)
        return GLES20.glCreateProgram().also { p ->
            GLES20.glAttachShader(p, vertex); GLES20.glAttachShader(p, fragment); GLES20.glLinkProgram(p)
            val status = IntArray(1); GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, status, 0)
            if (status[0] == 0) throw IllegalStateException("Voxel shader link failed: ${GLES20.glGetProgramInfoLog(p)}")
            GLES20.glDeleteShader(vertex); GLES20.glDeleteShader(fragment)
        }
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source); GLES20.glCompileShader(shader)
        val status = IntArray(1); GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) throw IllegalStateException("Voxel shader compile failed: ${GLES20.glGetShaderInfoLog(shader)}")
        return shader
    }

    companion object {
        private const val FLOATS_PER_VERTEX = 6
        private const val STRIDE_BYTES = FLOATS_PER_VERTEX * 4
        private const val VERTEX_SHADER = """
            uniform mat4 uMvp;
            attribute vec3 aPosition;
            attribute vec3 aColor;
            varying vec3 vColor;
            void main() { gl_Position = uMvp * vec4(aPosition, 1.0); vColor = aColor; }
        """
        private const val FRAGMENT_SHADER = """
            precision mediump float;
            varying vec3 vColor;
            void main() { gl_FragColor = vec4(vColor, 1.0); }
        """
    }
}
