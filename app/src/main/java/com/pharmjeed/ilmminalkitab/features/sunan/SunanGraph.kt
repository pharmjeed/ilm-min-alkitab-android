package com.pharmjeed.ilmminalkitab.features.sunan

import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument

private fun NavBackStackEntry.int(name: String): Int = arguments?.getInt(name) ?: 0
private fun NavBackStackEntry.str(name: String): String = arguments?.getString(name).orEmpty()

private val intArg = { n: String -> navArgument(n) { type = NavType.IntType } }
private val strArg = { n: String -> navArgument(n) { type = NavType.StringType } }

/** «سر علم السنن والأسباب» — every route starts with `sunan` (the section home is `sunan`). */
@Suppress("UNUSED_PARAMETER")
fun NavGraphBuilder.sunanGraph(nav: NavController) {
    composable(SunanRoutes.Home) { SunanHomeScreen() }
    composable(SunanRoutes.All) { SunanAllScreen() }
    composable(SunanRoutes.Ask) { SunanAskScreen() }
    composable(SunanRoutes.Search) { SunanSearchScreen() }
    composable(SunanRoutes.DomainP, listOf(intArg("id"))) { SunanDomainScreen(it.int("id")) }
    composable(SunanRoutes.NeedP, listOf(intArg("id"))) { SunanNeedScreen(it.int("id")) }
    composable(SunanRoutes.StateP, listOf(intArg("id"))) { SunanStateScreen(it.int("id")) }
    composable(SunanRoutes.ItemP, listOf(strArg("fp"), intArg("stateId"))) { SunanItemScreen(it.str("fp"), it.int("stateId")) }
    composable(SunanRoutes.Macro) { SunanMacroScreen() }
    composable(SunanRoutes.MacroDomainP, listOf(intArg("group"))) { SunanMacroDomainScreen(it.int("group")) }
    composable(SunanRoutes.Pairs) { SunanPairsScreen() }
    composable(SunanRoutes.Method) { SunanMethodScreen() }
    composable(SunanRoutes.Day) { SunanDayScreen() }
    composable(SunanRoutes.DayPeriodP, listOf(intArg("id"))) { SunanDayPeriodScreen(it.int("id")) }
    composable(SunanRoutes.DayTimeP, listOf(intArg("id"))) { SunanDayTimeScreen(it.int("id")) }
    composable(SunanRoutes.Deeds) { SunanDeedsScreen() }
    composable(SunanRoutes.DeedKindP, listOf(strArg("kind"))) { SunanDeedKindScreen(it.str("kind")) }
    composable(SunanRoutes.DeedCategoryP, listOf(strArg("kind"), intArg("idx"))) { SunanDeedCategoryScreen(it.str("kind"), it.int("idx")) }
    composable(SunanRoutes.DeedP, listOf(intArg("id"))) { SunanDeedScreen(it.int("id")) }
}
