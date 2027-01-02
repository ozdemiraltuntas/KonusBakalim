package com.ozdemir.konusbakalim.avatar

import ai.guiji.duix.sdk.client.render.DUIXRenderer
import ai.guiji.duix.sdk.client.render.DUIXTextureView
import android.opengl.GLSurfaceView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.viewinterop.AndroidView

/** Arkadaşın canlı görüntüsü. Paket yoksa ya da açılırken fotoğrafı görünür. */
@Composable
fun AvatarView(teacher: Teacher, engine: AvatarEngine, modifier: Modifier = Modifier) {
    val installed = remember(teacher, engine.version) { engine.isInstalled(teacher) }
    Box(modifier) {
        Image(
            painterResource(teacher.photo),
            contentDescription = teacher.name,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        if (installed) {
            val alpha by animateFloatAsState(if (engine.ready) 1f else 0f, tween(400), label = "goruntu")
            key(teacher.id) {
                AndroidView(
                    factory = { ctx ->
                        DUIXTextureView(ctx).apply {
                            val renderer = DUIXRenderer(ctx, this)
                            setEGLContextClientVersion(2)
                            setEGLConfigChooser(8, 8, 8, 8, 16, 0)
                            isOpaque = false
                            setRenderer(renderer)
                            renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY
                            engine.open(teacher, renderer)
                        }
                    },
                    onRelease = { engine.close() },
                    modifier = Modifier.fillMaxSize().alpha(alpha)
                )
            }
        }
    }
}
