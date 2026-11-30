package com.pharmjeed.ilmminalkitab.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.navigationBars

/** True on tablets, landscape phones and any width of 600dp or more (cards go multi-column, content fills the width). */
@Composable
fun isWide(): Boolean = LocalConfiguration.current.screenWidthDp >= 600

/** Number of columns for a card grid at the current width (≥ 320dp per column). */
@Composable
fun gridColumns(minCard: Int = 320): Int = (LocalConfiguration.current.screenWidthDp / minCard).coerceIn(1, 4)

/** The platform's mark «المربّعات المتدرّجة»: three squares turned 0°, 22.5° and 45° with a dot at the centre. */
@Composable
fun BrandMark(color: Color, modifier: Modifier = Modifier.size(30.dp), lineWidth: Float = 2.5f, showDot: Boolean = true) {
    Canvas(modifier) {
        val s = size.minDimension / 120f
        val w = maxOf(lineWidth * s, 1.2f)
        val c = Offset(size.width / 2, size.height / 2)
        fun square(side: Float, deg: Float, col: Color) {
            rotate(deg, pivot = c) {
                drawRect(
                    color = col,
                    topLeft = Offset(c.x - side / 2, c.y - side / 2),
                    size = Size(side, side),
                    style = Stroke(width = w),
                )
            }
        }
        square(104 * s, 0f, color)
        square(80 * s, 22.5f, color.copy(alpha = color.alpha * 0.85f))
        square(56 * s, 45f, color.copy(alpha = color.alpha * 0.7f))
        if (showDot) drawCircle(color, radius = 4.5f * s, center = c)
    }
}

/** A page with an optional back arrow + title, scrolling content filling the full width. */
@Composable
fun IlmPage(
    title: String? = null,
    onBack: (() -> Unit)? = null,
    padding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    scroll: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = ilm
    Column(
        Modifier
            .fillMaxSize()
            .background(c.bg)
            .windowInsetsPadding(WindowInsets.statusBars),
    ) {
        if (title != null || onBack != null) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (onBack != null) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع", tint = c.gold)
                    }
                } else {
                    Spacer(Modifier.width(12.dp))
                }
                if (title != null) {
                    Text(title, style = AppFont.serif(20, color = c.cream), modifier = Modifier.weight(1f), maxLines = 2)
                }
            }
        }
        val m = if (scroll) Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()) else Modifier.fillMaxWidth().weight(1f)
        Column(m.padding(padding), verticalArrangement = Arrangement.spacedBy(14.dp)) { content() }
    }
}

/** A card with the site's surface + gold hairline. */
@Composable
fun IlmCard(
    modifier: Modifier = Modifier,
    accent: Color = ilm.gold,
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = ilm
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier
            .clip(shape)
            .background(c.surface)
            .border(BorderStroke(1.dp, accent.copy(alpha = 0.35f)), shape)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

/** A gold pill button. */
@Composable
fun GoldButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .height(40.dp)
            .clip(CircleShape)
            .background(ilm.gold)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = AppFont.sans(15, FontWeight.Bold, color = IlmColors.Night))
    }
}

@Composable
fun Hairline(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(ilm.line))
}

@Composable
fun CenteredMessage(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(text, style = AppFont.sans(16, color = ilm.muted), textAlign = TextAlign.Center)
    }
}
