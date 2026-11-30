package com.pharmjeed.ilmminalkitab.nav

import android.app.Activity
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.view.WindowCompat
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.pharmjeed.ilmminalkitab.Settings
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.pharmjeed.ilmminalkitab.account.Account
import com.pharmjeed.ilmminalkitab.account.HiddenSection
import com.pharmjeed.ilmminalkitab.account.HiddenStore
import com.pharmjeed.ilmminalkitab.account.SavedStore
import com.pharmjeed.ilmminalkitab.features.more.AdminHiddenScreen
import com.pharmjeed.ilmminalkitab.features.more.AdminRoute
import com.pharmjeed.ilmminalkitab.features.more.HiddenListRoute
import com.pharmjeed.ilmminalkitab.features.saved.CollectionRoute
import com.pharmjeed.ilmminalkitab.features.saved.CollectionScreen
import com.pharmjeed.ilmminalkitab.packs.PackSync
import kotlinx.coroutines.delay
import com.pharmjeed.ilmminalkitab.features.home.HomeScreen
import com.pharmjeed.ilmminalkitab.features.more.MoreScreen
import com.pharmjeed.ilmminalkitab.features.names.namesGraph
import com.pharmjeed.ilmminalkitab.features.qawl.qawlGraph
import com.pharmjeed.ilmminalkitab.features.listen.listenGraph
import com.pharmjeed.ilmminalkitab.features.listen.ListenMiniBar
import com.pharmjeed.ilmminalkitab.features.saved.SavedScreen
import com.pharmjeed.ilmminalkitab.features.sunan.sunanGraph
import com.pharmjeed.ilmminalkitab.ui.AppFont
import com.pharmjeed.ilmminalkitab.ui.IlmTheme
import com.pharmjeed.ilmminalkitab.ui.ilm

object Routes {
    const val Home = "home"
    const val Saved = "saved"
    const val More = "more"
    const val Names = "names"
    const val Sunan = "sunan"
    const val Qawl = "qawl"
}

/** Local handle on the one NavController (pages call `LocalNav.current.navigate(...)`). */
val LocalNav = androidx.compose.runtime.staticCompositionLocalOf<NavController> { error("no NavController") }

/** `ilm://name/<id>` (morning reminder / widget), `ilm://sunnah/<state>/<fp>`, or `ilm://<page route>` (CI and links). */
fun linkToRoutes(uri: Uri): List<String> {
    val host = uri.host ?: return emptyList()
    val seg = uri.pathSegments
    return when (host) {
        "name" -> seg.firstOrNull()?.toIntOrNull()?.let { listOf(Routes.Names, "names/name/$it") } ?: listOf(Routes.Names)
        "situation" -> seg.firstOrNull()?.toIntOrNull()?.let { listOf(Routes.Names, "names/situation/$it") } ?: listOf(Routes.Names)
        "state" -> seg.firstOrNull()?.toIntOrNull()?.let { listOf(Routes.Sunan, "sunan/state/$it") } ?: listOf(Routes.Sunan)
        "sunnah" -> if (seg.size >= 2) listOf(Routes.Sunan, "sunan/item/${seg[1]}/${seg[0]}") else listOf(Routes.Sunan)
        else -> {
            val full = (listOf(host) + seg).joinToString("/")
            val top = host
            if (top in setOf(Routes.Names, Routes.Sunan, Routes.Qawl) && seg.isNotEmpty()) listOf(top, full) else listOf(full)
        }
    }
}

@Composable
fun IlmRoot(link: Uri?, onLinkConsumed: () -> Unit) {
    IlmTheme(appearance = Settings.appearance, textScale = Settings.textScale.factor) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            val dark = ilm.dark
            val activity = LocalContext.current as? Activity
            SideEffect {
                activity?.window?.let { w ->
                    val ctl = WindowCompat.getInsetsController(w, w.decorView)
                    ctl.isAppearanceLightStatusBars = !dark
                    ctl.isAppearanceLightNavigationBars = !dark
                }
            }
            val nav = rememberNavController()
            SideEffect {
                PackSync.sectionOpen = { s ->
                    nav.currentBackStack.value.any { e -> e.destination.route?.let { it == s.raw || it.startsWith(s.raw + "/") } == true }
                }
                PackSync.leaveSection = { _ -> nav.popBackStack(Routes.Home, false) }
            }
            // content updates: after the first frame of a launch (never in CI screenshots, which pass ?ci=1)
            LaunchedEffect(Unit) {
                if (link?.getQueryParameter("ci") == null) {
                    delay(1500)
                    PackSync.autoCheck()
                }
            }
            // what the owner hid from everyone, the account's role and saved items
            LaunchedEffect(Unit) {
                if (link?.getQueryParameter("ci") == null) {
                    HiddenStore.refresh()
                    if (Account.isSignedIn) { SavedStore.reload(); HiddenStore.refreshRole() }
                }
            }
            CompositionLocalProvider(LocalNav provides nav) {
                LaunchedEffect(link) {
                    if (link != null && link.host == "auth-callback") {
                        Account.completeGoogle(link)
                        onLinkConsumed()
                    } else if (link != null) {
                        linkToRoutes(link).forEach { r ->
                            runCatching { nav.navigate(r) { launchSingleTop = true } }
                        }
                        onLinkConsumed()
                    }
                }
                Shell(nav)
            }
        }
    }
}

private data class Tab(val route: String, val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

@Composable
private fun Shell(nav: NavController) {
    val c = ilm
    val host = nav as androidx.navigation.NavHostController
    val tabs = listOf(
        Tab(Routes.Home, "الرئيسية", Icons.Filled.Home),
        Tab(Routes.Saved, "محفوظاتي", Icons.Filled.Bookmark),
        Tab(Routes.More, "المزيد", Icons.Filled.MoreHoriz),
    )
    val entry by host.currentBackStackEntryAsState()
    val current = entry?.destination?.route.orEmpty()
    // a downloaded version waits while its pages are open
    LaunchedEffect(current) { PackSync.activateWaiting() }
    val selected = when {
        current == Routes.Saved || current.startsWith("saved/") -> Routes.Saved
        current == Routes.More || current.startsWith("more/") || current.startsWith("hidden/") && false -> Routes.More
        else -> Routes.Home
    }
    Scaffold(
        containerColor = c.bg,
        bottomBar = {
            NavigationBar(containerColor = c.surface, contentColor = c.cream) {
                tabs.forEach { t ->
                    NavigationBarItem(
                        selected = selected == t.route,
                        onClick = {
                            host.navigate(t.route) {
                                popUpTo(host.graph.findStartDestination().id) { saveState = t.route != Routes.Home }
                                launchSingleTop = true
                                restoreState = t.route != Routes.Home
                            }
                        },
                        icon = { Icon(t.icon, contentDescription = null) },
                        label = { Text(t.label, style = AppFont.sans(12, color = if (selected == t.route) c.gold else c.muted)) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = c.gold,
                            unselectedIconColor = c.muted,
                            indicatorColor = c.gold.copy(alpha = 0.16f),
                        ),
                    )
                }
            }
        },
    ) { pad ->
        Box(Modifier.fillMaxSize().background(c.bg).padding(bottom = pad.calculateBottomPadding())) {
            NavHost(host, startDestination = Routes.Home) {
                composable(Routes.Home) { HomeScreen() }
                composable(Routes.Saved) { SavedScreen() }
                composable(Routes.More) { MoreScreen() }
                composable(CollectionRoute, listOf(navArgument("id") { type = NavType.StringType })) { e -> CollectionScreen(e.arguments?.getString("id").orEmpty()) }
                composable(AdminRoute) { AdminHiddenScreen(null) }
                composable(HiddenListRoute, listOf(navArgument("section") { type = NavType.StringType })) { e ->
                    AdminHiddenScreen(HiddenSection.from(e.arguments?.getString("section")))
                }
                namesGraph(host)
                sunanGraph(host)
                qawlGraph(host)
                listenGraph(host)
            }
            ListenMiniBar(Modifier.align(Alignment.BottomCenter))
        }
    }
}
