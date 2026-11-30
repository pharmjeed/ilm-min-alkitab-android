package com.pharmjeed.ilmminalkitab.features.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pharmjeed.ilmminalkitab.nav.LocalNav
import com.pharmjeed.ilmminalkitab.nav.Routes
import com.pharmjeed.ilmminalkitab.ui.AppFont
import com.pharmjeed.ilmminalkitab.ui.BrandMark
import com.pharmjeed.ilmminalkitab.ui.IlmCard
import com.pharmjeed.ilmminalkitab.ui.IlmColors
import com.pharmjeed.ilmminalkitab.ui.IlmPage
import com.pharmjeed.ilmminalkitab.ui.gridColumns
import com.pharmjeed.ilmminalkitab.ui.ilm

object QawlText {
    const val title = "ماذا أقول؟"
    const val lead = "الأقوال التي أرشدنا الله ورسوله ﷺ إلى قولها، مرتّبة من شعورك وحالك إلى ما تقول."
}

/** «الرئيسية»: the three treasures (one column on a phone, several on a wide screen). */
@Composable
fun HomeScreen() {
    val c = ilm
    val nav = LocalNav.current
    IlmPage(scroll = true) {
        Row(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            BrandMark(c.gold, Modifier.size(30.dp))
            Spacer(Modifier.width(10.dp))
            Text("علم من الكتاب", style = AppFont.serif(20, color = c.cream))
        }
        val cards: List<Triple<String, String, Pair<ImageVector?, String>>> = listOf(
            Triple("كنز الأسماء الحسنى", "اعرف أسماء الله، وافهمها، واعرف متى تدعوه بها.", null to Routes.Names),
            Triple("سر علم السنن والأسباب", "لكل حاجةٍ سببٌ من الكتاب والسنة: افعل كذا، يكن لك كذا.", Icons.Outlined.MenuBook to Routes.Sunan),
            Triple(QawlText.title, QawlText.lead, Icons.Outlined.ChatBubbleOutline to Routes.Qawl),
        )
        val cols = gridColumns(320)
        cards.chunked(cols).forEach { rowCards ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                rowCards.forEach { (title, line, target) ->
                    TreasureCard(title, line, target.first, Modifier.weight(1f).fillMaxHeight()) { nav.navigate(target.second) }
                }
                repeat(cols - rowCards.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun TreasureCard(title: String, line: String, icon: ImageVector?, modifier: Modifier, onClick: () -> Unit) {
    val c = ilm
    IlmCard(modifier, accent = c.gold, onClick = onClick, contentPadding = 22.dp) {
        Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(c.gold.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
            if (icon != null) Icon(icon, null, tint = c.gold, modifier = Modifier.size(24.dp))
            else BrandMark(c.gold, Modifier.size(28.dp))
        }
        Text(title, style = AppFont.serif(28, color = c.gold))
        Text(line, style = AppFont.sans(16, color = c.cream.copy(alpha = 0.85f), lineHeight = 1.6f))
        Spacer(Modifier.weight(1f, fill = false).heightIn(min = 8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Box(Modifier.height(40.dp).clip(CircleShape).background(c.gold).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                Text("ادخل ←", style = AppFont.sans(15, FontWeight.Bold, color = IlmColors.Night))
            }
        }
    }
}
