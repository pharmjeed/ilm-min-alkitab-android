package com.pharmjeed.ilmminalkitab.features.names

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.pharmjeed.ilmminalkitab.nav.Routes
import com.pharmjeed.ilmminalkitab.packs.Content
import com.pharmjeed.ilmminalkitab.packs.NameCard
import com.pharmjeed.ilmminalkitab.ui.AppFont
import com.pharmjeed.ilmminalkitab.ui.gridColumns
import com.pharmjeed.ilmminalkitab.ui.ilm
import com.pharmjeed.ilmminalkitab.util.Arabic

private enum class NameFilter(val label: String) { All("الكل"), Single("مفرد"), Compound("مركّب") }
private enum class NameSort(val label: String) { Order("الترتيب المعتمد"), Positions("الأكثر مواضع") }

/** Replaces the current page by [route] (the «previous / next» links of a category page). */
private fun replaceWith(nav: NavController, route: String) {
    nav.popBackStack()
    nav.navigate(route)
}

/**
 * /names — the list with filters, sort and a search inside it. With «الفئة» in the pack the page shows the main
 * categories; typing a search (or choosing «مفرد» / «مركّب») shows the matching names as one list.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AllNamesScreen(nav: NavController, initialQuery: String) {
    val repo = Content.namesRepo
    var q by remember(initialQuery) { mutableStateOf(initialQuery) }
    var filter by remember { mutableStateOf(NameFilter.All) }
    var sort by remember { mutableStateOf(NameSort.Order) }
    var sortOpen by remember { mutableStateOf(false) }
    val cols = gridColumns(380)

    val qn = Arabic.normalize(q)
    var list = repo.names
    when (filter) {
        NameFilter.Single -> list = list.filter { !it.compound }
        NameFilter.Compound -> list = list.filter { it.compound }
        NameFilter.All -> {}
    }
    if (qn.isNotEmpty()) {
        list = list.filter { Arabic.normalize(it.name).contains(qn) || Arabic.normalize(it.excerpt).contains(qn) || it.id.toString() == qn }
    }
    if (sort == NameSort.Positions) list = list.sortedWith(compareByDescending<NameCard> { it.positions }.thenBy { it.id })
    val shown = list
    val byCategory = NameCategories.available(repo.names) && qn.isEmpty() && filter == NameFilter.All && sort == NameSort.Order
    val groups = if (byCategory) remember { NameCategories.groups(repo.names) } else emptyList()

    NamesPage("كل الأسماء", { nav.popBackStack() }) {
        item(key = "head") {
            Column(Modifier.fillMaxWidth().padding(horizontal = PagePad)) {
                Serif("كل الأسماء", 30)

                FlowRow(
                    Modifier.padding(top = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    NameFilter.entries.forEach { f ->
                        val on = filter == f
                        Box(
                            Modifier
                                .clip(CircleShape)
                                .background(if (on) ilm.gold else androidx.compose.ui.graphics.Color.Transparent)
                                .border(1.dp, if (on) ilm.gold else ilm.line, CircleShape)
                                .clickable { filter = f }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        ) { Sans(f.label, 14, color = if (on) ilm.bg else ilm.muted, lh = 1.4f) }
                    }
                    // SAVE_HOOK: the saved names list (مفضلتي) — opens the saved tab
                    Box(
                        Modifier
                            .clip(CircleShape)
                            .border(1.dp, ilm.gold.copy(alpha = 0.5f), CircleShape)
                            .clickable { nav.navigate(Routes.Saved) }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) { Sans("♡ مفضلتي", 14, color = ilm.gold, lh = 1.4f) }
                }

                Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Sans("الفرز:", 14, color = ilm.muted)
                    Box {
                        Row(
                            Modifier
                                .clip(CircleShape)
                                .background(ilm.surface)
                                .border(1.dp, ilm.line, CircleShape)
                                .clickable { sortOpen = true }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Sans(sort.label, 14, lh = 1.4f)
                            Icon(Icons.Filled.KeyboardArrowDown, null, tint = ilm.muted, modifier = Modifier.size(16.dp))
                        }
                        DropdownMenu(expanded = sortOpen, onDismissRequest = { sortOpen = false }) {
                            NameSort.entries.forEach { s ->
                                DropdownMenuItem(
                                    text = { Text(s.label, style = AppFont.sans(15, color = ilm.cream)) },
                                    onClick = { sort = s; sortOpen = false },
                                )
                            }
                        }
                    }
                }

                SearchField(q, { q = it }, "بحث داخل القائمة (اسم أو معنى أو رقم)…", modifier = Modifier.padding(top = 12.dp))

                if (groups.isEmpty()) {
                    SansA(
                        marked("${shown.size}" to ilm.gold, " من ${repo.names.size} صيغة" to null),
                        14, color = ilm.muted, modifier = Modifier.padding(top = 12.dp),
                    )
                }
            }
        }

        if (groups.isNotEmpty()) {
            cardGrid(groups.withIndex().toList(), cols, top = 16.dp) { (i, g), m ->
                NameCategoryCard(g, i + 1, m) { nav.navigate(NR.category(g.title)) }
            }
        } else if (shown.isEmpty()) {
            padded(top = 24.dp) {
                SiteCard(radius = 12.dp, padding = 24.dp) {
                    Sans("لا نتائج مطابقة.", 16, color = ilm.muted, align = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
            }
        } else {
            cardGrid(shown, cols, top = 16.dp) { n, m -> NameCardView(n, m) { nav.navigate(NR.name(n.id)) } }
        }
    }
}

/** components/names/NameCard.tsx — number in a gold circle, name, first lines, badges. */
@Composable
internal fun NameCardView(card: NameCard, modifier: Modifier = Modifier, onClick: () -> Unit) {
    SiteCard(modifier, radius = 12.dp, onClick = onClick) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            NumberCircle("${card.id}")
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Serif(card.name, 21)
                if (card.excerpt.isNotEmpty()) Sans(card.excerpt, 14, color = ilm.muted, lh = 1.7f, maxLines = 2)
            }
        }
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CountBadge(Arabic.positionsBadge(card.positions))
            CountBadge(Arabic.surahsBadge(card.surahs))
            if (card.compound) CountBadge("مركّب", emerald = true)
        }
    }
}

/** One main category on «كل الأسماء»: its title, a glimpse of its first names, and the count. */
@Composable
private fun NameCategoryCard(group: NameCategories.Group, number: Int, modifier: Modifier, onClick: () -> Unit) {
    val all = group.allNames
    val first = all.take(4).joinToString(" · ") { it.name } + if (group.count > 4) " …" else ""
    val subForms = NameCategories.formParts(all).size
    SiteCard(modifier, radius = 16.dp, onClick = onClick) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            NumberCircle("$number", size = 36.dp)
            Serif(group.title, 22, modifier = Modifier.weight(1f))
        }
        Sans(first, 14, color = ilm.muted, lh = 1.7f, maxLines = 2, modifier = Modifier.padding(top = 10.dp))
        if (group.subs.size > 1) {
            Sans(
                group.subs.mapNotNull { it.title }.joinToString(" · "), 13, color = ilm.gold.copy(alpha = 0.85f), lh = 1.65f,
                modifier = Modifier.padding(top = 10.dp),
            )
        } else if (subForms > 1) {
            Sans("في ${Arabic.count(subForms, NameCategories.subs)} فرعية", 13, color = ilm.gold.copy(alpha = 0.85f), modifier = Modifier.padding(top = 10.dp))
        }
        Rule(Modifier.padding(top = 10.dp))
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.End) {
            Sans("افتح ←", 14, color = ilm.gold)
        }
    }
}

/** One main category: its sub-groups, or — when it has none — its names in the classification's order. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NameCategoryScreen(nav: NavController, title: String) {
    val repo = Content.namesRepo
    val groups = remember { NameCategories.groups(repo.names) }
    val decoded = remember(title) { Uri.decode(title) }
    // a number (1-based) also opens the n-th category: handy for links and CI
    val k = groups.indexOfFirst { it.title == title || it.title == decoded }.takeIf { it >= 0 }
        ?: (title.toIntOrNull()?.minus(1)?.takeIf { it in groups.indices } ?: -1)
    val cols = gridColumns(380)
    NamesPage("كل الأسماء", { nav.popBackStack() }) {
        if (k >= 0) {
            val g = groups[k]
            val parts = NameCategories.parts(g)
            val prev = groups.getOrNull(k - 1)
            val next = groups.getOrNull(k + 1)
            padded { Crumbs(listOf("كل الأسماء" to { nav.navigate(NR.allNames()) }), g.title) }
            padded(top = 8.dp) {
                SiteCard(padding = 20.dp) {
                    Sans("كل الأسماء", 14, color = ilm.gold)
                    Serif(g.title, 30)
                    Sans(
                        Arabic.count(g.count, NameCategories.forms) + if (parts.size > 1) " في ${Arabic.count(parts.size, NameCategories.subs)}" else "",
                        16, color = ilm.muted, modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            if (parts.size > 1) {
                cardGrid(parts.withIndex().toList(), cols, top = 16.dp) { (i, p), m ->
                    NamePartCard(p, i + 1, m) { nav.navigate(NR.group(g.title, p.title)) }
                }
            } else {
                cardGrid(g.allNames, cols, top = 16.dp) { n, m -> NameCardView(n, m) { nav.navigate(NR.name(n.id)) } }
            }
            padded(top = 32.dp) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (prev != null) OutlineLink("→ ${prev.title}") { replaceWith(nav, NR.category(prev.title)) }
                    OutlineLink("كل الأسماء") { nav.navigate(NR.allNames()) }
                    if (next != null) OutlineLink("${next.title} ←") { replaceWith(nav, NR.category(next.title)) }
                }
            }
        }
    }
}

/** One sub-group on a category page: its title, a glimpse of its first names, its count. */
@Composable
private fun NamePartCard(part: NameCategories.Part, number: Int, modifier: Modifier, onClick: () -> Unit) {
    val first = part.names.take(3).joinToString(" · ") { it.name } + if (part.names.size > 3) " …" else ""
    SiteCard(modifier, radius = 14.dp, onClick = onClick) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            NumberCircle("$number", size = 32.dp, fontSize = 13)
            Serif(part.title, 20, modifier = Modifier.weight(1f))
        }
        Sans(first, 14, color = ilm.muted, lh = 1.7f, maxLines = 2, modifier = Modifier.padding(top = 8.dp))
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Sans(Arabic.count(part.names.size, NameCategories.forms), 13, color = ilm.muted, modifier = Modifier.weight(1f))
            Sans("افتح ←", 13, color = ilm.gold)
        }
    }
}

/**
 * One sub-group's names (a sub-category, or the names of one form); a long sub-category shows its names under
 * the headings of their forms.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NameGroupScreen(nav: NavController, category: String, group: String) {
    val repo = Content.namesRepo
    val all = remember { NameCategories.groups(repo.names) }
    val catDecoded = remember(category) { Uri.decode(category) }
    val groupDecoded = remember(group) { Uri.decode(group) }
    val g = all.firstOrNull { it.title == category || it.title == catDecoded }
        ?: category.toIntOrNull()?.let { all.getOrNull(it - 1) }
    val parts = if (g != null) NameCategories.parts(g) else emptyList()
    val k = parts.indexOfFirst { it.title == group || it.title == groupDecoded }.takeIf { it >= 0 }
        ?: (group.toIntOrNull()?.minus(1)?.takeIf { it in parts.indices } ?: -1)
    val cols = gridColumns(380)
    NamesPage("كل الأسماء", { nav.popBackStack() }) {
        if (g != null && k >= 0) {
            val p = parts[k]
            val inner = NameCategories.formParts(p.names)
            val sections = inner.ifEmpty { listOf(NameCategories.Part("", p.names)) }
            val prev = parts.getOrNull(k - 1)
            val next = parts.getOrNull(k + 1)
            padded {
                Crumbs(
                    listOf("كل الأسماء" to { nav.navigate(NR.allNames()) }, g.title to { nav.navigate(NR.category(g.title)) }),
                    p.title,
                )
            }
            padded(top = 8.dp) {
                SiteCard(padding = 20.dp) {
                    Sans(g.title, 14, color = ilm.gold)
                    Serif(p.title, 28)
                    Sans(
                        Arabic.count(p.names.size, NameCategories.forms) + if (inner.size > 1) " في ${Arabic.count(inner.size, NameCategories.subs)}" else "",
                        16, color = ilm.muted, modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            sections.forEach { s ->
                if (s.title.isNotEmpty()) {
                    padded(top = 28.dp) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Serif(s.title, 22, modifier = Modifier.weight(1f))
                            Sans(Arabic.count(s.names.size, NameCategories.forms), 13, color = ilm.gold)
                        }
                    }
                }
                cardGrid(s.names, cols, top = if (s.title.isEmpty()) 16.dp else 12.dp) { n, m ->
                    NameCardView(n, m) { nav.navigate(NR.name(n.id)) }
                }
            }
            padded(top = 32.dp) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (prev != null) OutlineLink("→ ${prev.title}") { replaceWith(nav, NR.group(g.title, prev.title)) }
                    OutlineLink(g.title) { nav.navigate(NR.category(g.title)) }
                    if (next != null) OutlineLink("${next.title} ←") { replaceWith(nav, NR.group(g.title, next.title)) }
                }
            }
        }
    }
}
