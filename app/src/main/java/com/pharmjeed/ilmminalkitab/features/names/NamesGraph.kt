package com.pharmjeed.ilmminalkitab.features.names

import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.pharmjeed.ilmminalkitab.nav.Routes

private fun NavBackStackEntry.int(key: String, default: Int = 0): Int = arguments?.getInt(key, default) ?: default
private fun NavBackStackEntry.str(key: String): String = arguments?.getString(key).orEmpty()

private fun intArg(name: String) = navArgument(name) { type = NavType.IntType }
private fun strArg(name: String) = navArgument(name) { type = NavType.StringType }

/** «كنز الأسماء الحسنى» — the names section: every screen of the website's names pages. */
fun NavGraphBuilder.namesGraph(nav: NavController) {
    composable(Routes.Names) { NamesHomeScreen(nav) }
    composable(NR.Feel) { FeelScreen(nav) }
    composable(NR.DoorPattern, arguments = listOf(intArg("id"))) { e -> DoorScreen(nav, e.int("id")) }
    composable(NR.SituationPattern, arguments = listOf(intArg("id"))) { e -> SituationScreen(nav, e.int("id")) }
    composable(NR.NameInSituationPattern, arguments = listOf(intArg("name"), intArg("situation"))) { e ->
        NameInSituationScreen(nav, e.int("name"), e.int("situation"))
    }
    composable(
        NR.NamePattern,
        arguments = listOf(
            intArg("id"),
            navArgument("tab") { type = NavType.StringType; nullable = true; defaultValue = null },
            navArgument("focus") { type = NavType.IntType; defaultValue = -1 },
        ),
    ) { e -> NamePageScreen(nav, e.int("id"), e.arguments?.getString("tab"), e.int("focus", -1)) }
    composable(NR.NameAtPattern, arguments = listOf(intArg("id"), strArg("tab"), intArg("focus"))) { e ->
        NamePageScreen(nav, e.int("id"), e.str("tab"), e.int("focus").let { if (it <= 0) -1 else it })
    }
    composable(NR.PositionPattern, arguments = listOf(intArg("name"), intArg("surah"), intArg("ayah"))) { e ->
        NamePositionScreen(nav, e.int("name"), e.int("surah"), e.int("ayah"))
    }
    composable(
        NR.AllNamesPattern,
        arguments = listOf(navArgument("q") { type = NavType.StringType; defaultValue = "" }),
    ) { e -> AllNamesScreen(nav, e.str("q")) }
    composable(NR.CategoryPattern, arguments = listOf(strArg("title"))) { e -> NameCategoryScreen(nav, e.str("title")) }
    composable(NR.GroupPattern, arguments = listOf(strArg("category"), strArg("group"))) { e ->
        NameGroupScreen(nav, e.str("category"), e.str("group"))
    }
    composable(NR.Anfus) { AnfusScreen(nav) }
    composable(NR.AnfusGroupPattern, arguments = listOf(strArg("slug"))) { e -> AnfusGroupScreen(nav, e.str("slug")) }
    composable(
        NR.AskPattern,
        arguments = listOf(navArgument("q") { type = NavType.StringType; defaultValue = "" }),
    ) { e -> AskScreen(nav, e.str("q")) }
}
