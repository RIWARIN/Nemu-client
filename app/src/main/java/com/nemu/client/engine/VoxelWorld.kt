package com.nemu.client.engine

import android.content.Context
import org.json.JSONArray
import kotlin.math.abs
import kotlin.math.sin

/** A small, self-contained voxel world owned by Nemu (not a Minecraft world format). */
class VoxelWorld(context: Context) {
    companion object {
        const val WIDTH = 24
        const val HEIGHT = 12
        const val DEPTH = 24
        const val AIR = 0
        const val GRASS = 1
        const val DIRT = 2
        const val STONE = 3
        const val WOOD = 4
        private const val PREFS = "nemu_voxel_world"
        private const val WORLD_KEY = "world_v1"
    }

    private val preferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val blocks = IntArray(WIDTH * HEIGHT * DEPTH)

    init {
        if (!load()) generate()
    }

    private fun index(x: Int, y: Int, z: Int) = (y * DEPTH + z) * WIDTH + x

    fun get(x: Int, y: Int, z: Int): Int {
        if (x !in 0 until WIDTH || y !in 0 until HEIGHT || z !in 0 until DEPTH) return AIR
        return blocks[index(x, y, z)]
    }

    fun set(x: Int, y: Int, z: Int, block: Int): Boolean {
        if (x !in 0 until WIDTH || y !in 0 until HEIGHT || z !in 0 until DEPTH) return false
        if (block !in AIR..WOOD) return false
        blocks[index(x, y, z)] = block
        return true
    }

    fun surfaceHeight(x: Int, z: Int): Int {
        for (y in HEIGHT - 1 downTo 0) if (get(x, y, z) != AIR) return y + 1
        return 1
    }

    fun save() {
        val json = JSONArray()
        blocks.forEach { json.put(it) }
        preferences.edit().putString(WORLD_KEY, json.toString()).apply()
    }

    private fun load(): Boolean {
        return try {
            val raw = preferences.getString(WORLD_KEY, null) ?: return false
            val json = JSONArray(raw)
            if (json.length() != blocks.size) return false
            for (i in blocks.indices) blocks[i] = json.optInt(i, AIR).coerceIn(AIR, WOOD)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun reset() {
        generate()
        save()
    }

    private fun generate() {
        blocks.fill(AIR)
        for (x in 0 until WIDTH) {
            for (z in 0 until DEPTH) {
                val wave = sin(x * 0.42) * 0.8 + sin(z * 0.31) * 0.7 + sin((x + z) * 0.19) * 0.45
                val top = (2.5 + wave).toInt().coerceIn(1, 5)
                for (y in 0..top) {
                    val type = when {
                        y == top -> GRASS
                        y >= top - 2 -> DIRT
                        else -> STONE
                    }
                    blocks[index(x, y, z)] = type
                }
            }
        }
        // A few simple trees make the test world easier to read at a glance.
        listOf(5 to 6, 17 to 7, 12 to 17).forEach { (x, z) ->
            val base = surfaceHeight(x, z)
            for (y in base until (base + 3).coerceAtMost(HEIGHT)) set(x, y, z, WOOD)
        }
    }
}
