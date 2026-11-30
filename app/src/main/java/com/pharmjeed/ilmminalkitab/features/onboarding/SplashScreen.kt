package com.pharmjeed.ilmminalkitab.features.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.gestures.detectTapGestures
import com.pharmjeed.ilmminalkitab.ui.AppFont
import com.pharmjeed.ilmminalkitab.ui.ilm
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The opening shot (iOS `SplashView`): the three squares of the brand mark draw themselves one after another, the centre
 * dot pops, then «علم من الكتاب» rises in. About two seconds; a tap skips it. Same geometry as the notifications page, so
 * on the first launch it ends exactly on that page. [hold]: a CI screenshot of the finished shot (never calls [onFinish]).
 */
@Composable
fun SplashScreen(hold: Boolean = false, onFinish: () -> Unit) {
    val c = ilm
    val p1 = remember { Animatable(0f) }
    val p2 = remember { Animatable(0f) }
    val p3 = remember { Animatable(0f) }
    val dot = remember { Animatable(0f) }
    val nameIn = remember { Animatable(0f) }
    var finished by remember { mutableStateOf(false) }
    fun finish() {
        if (finished || hold) return
        finished = true
        onFinish()
    }

    LaunchedEffect(Unit) {
        coroutineScope {
            launch { p1.animateTo(1f, tween(550, easing = FastOutSlowInEasing)) }
            launch { delay(350); p2.animateTo(1f, tween(550, easing = FastOutSlowInEasing)) }
            launch { delay(700); p3.animateTo(1f, tween(550, easing = FastOutSlowInEasing)) }
            launch { delay(1100); dot.animateTo(1f, tween(350)) }
            launch { delay(1250); nameIn.animateTo(1f, tween(600, easing = FastOutSlowInEasing)) }
        }
        delay(1050)
        finish()
    }

    Box(
        Modifier.fillMaxSize().background(c.bg).pointerInput(Unit) { detectTapGestures { finish() } },
    ) {
        Column(
            Modifier.align(Alignment.Center).offset(y = (-20).dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Canvas(Modifier.size(120.dp)) {
                val s = size.minDimension / 120f
                val w = 2.5f * s
                val center = Offset(size.width / 2, size.height / 2)
                square(104 * s, 0f, p1.value, c.gold, w, center)
                square(80 * s, 22.5f, p2.value, c.gold.copy(alpha = 0.85f), w, center)
                square(56 * s, 45f, p3.value, c.gold.copy(alpha = 0.7f), w, center)
                drawCircle(c.gold, radius = 4.5f * s * dot.value, center = center)
            }
            Text(
                "علم من الكتاب",
                style = AppFont.serif(46, color = c.cream),
                modifier = Modifier.graphicsLayer {
                    alpha = nameIn.value
                    translationY = (1f - nameIn.value) * 10.dp.toPx()
                },
            )
        }
    }
}

/** A square outline drawn from its top-left corner to [progress] of its perimeter, turned by [degrees] about [center]. */
private fun DrawScope.square(side: Float, degrees: Float, progress: Float, color: Color, width: Float, center: Offset) {
    if (progress <= 0f) return
    val half = side / 2
    val path = Path().apply {
        moveTo(center.x - half, center.y - half)
        lineTo(center.x + half, center.y - half)
        lineTo(center.x + half, center.y + half)
        lineTo(center.x - half, center.y + half)
        close()
    }
    val measure = PathMeasure()
    measure.setPath(path, false)
    val part = Path()
    measure.getSegment(0f, measure.length * progress.coerceIn(0f, 1f), part, true)
    rotate(degrees, pivot = center) {
        drawPath(part, color, style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
