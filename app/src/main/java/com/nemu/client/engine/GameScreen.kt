package com.nemu.client.engine

import android.opengl.GLSurfaceView
import android.view.MotionEvent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

private val HudPanel = Color(0xDD101B2A)
private val HudAccent = Color(0xFF59D8FF)

@Composable
fun GameScreen(modifier: Modifier = Modifier) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val renderer = remember { VoxelRenderer(VoxelWorld(context.applicationContext)) }
    val glView = remember {
        GLSurfaceView(context).apply {
            setEGLContextClientVersion(2)
            preserveEGLContextOnPause = true
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
            var lastX = 0f
            var lastY = 0f
            setOnTouchListener { _, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> { lastX = event.x; lastY = event.y; true }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = event.x - lastX
                        val dy = event.y - lastY
                        lastX = event.x; lastY = event.y
                        queueEvent { renderer.look(dx, dy) }
                        true
                    }
                    else -> true
                }
            }
        }
    }

    DisposableEffect(lifecycleOwner, glView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glView.onResume()
                Lifecycle.Event.ON_PAUSE -> glView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            glView.onPause()
        }
    }

    Box(modifier) {
        AndroidView(factory = { glView }, modifier = Modifier.fillMaxSize())
        Text("+", color = Color.White.copy(alpha = 0.78f), fontSize = 23.sp, modifier = Modifier.align(Alignment.Center))
        Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Surface(color = HudPanel, shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.padding(horizontal = 13.dp, vertical = 9.dp)) {
                    Text("NEMU VOXEL WORLD", color = HudAccent, fontSize = 10.sp)
                    Text("Creative test world • 24 × 24", color = Color.White, fontSize = 12.sp)
                    Text("Drag to look around", color = Color(0xFFB5C5D8), fontSize = 10.sp)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    HudButton("▲") { glView.queueEvent { renderer.move(1f, 0f) } }
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        HudButton("◀") { glView.queueEvent { renderer.move(0f, -1f) } }
                        HudButton("▼") { glView.queueEvent { renderer.move(-1f, 0f) } }
                        HudButton("▶") { glView.queueEvent { renderer.move(0f, 1f) } }
                    }
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Button(
                        onClick = { glView.queueEvent { renderer.breakBlock() } },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB65A54)),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("BREAK", fontSize = 11.sp) }
                    Button(
                        onClick = { glView.queueEvent { renderer.placeBlock() } },
                        colors = ButtonDefaults.buttonColors(containerColor = HudAccent, contentColor = Color(0xFF06202A)),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("PLACE", fontSize = 11.sp) }
                    OutlinedButton(
                        onClick = { glView.queueEvent { renderer.resetWorld() } },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                        Text(" RESET", fontSize = 10.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun HudButton(label: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.size(48.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
        shape = RoundedCornerShape(13.dp),
        colors = ButtonDefaults.buttonColors(containerColor = HudPanel, contentColor = Color.White)
    ) { Text(label, fontSize = 17.sp) }
}
