package com.pharmjeed.ilmminalkitab.features.qawl

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.pharmjeed.ilmminalkitab.nav.Routes

/**
 * «ماذا أقول؟»: home → category → state → saying, plus the method page and the search.
 * Routes: qawl · qawl/cat/{id} · qawl/state/{id} · qawl/say/{stateId}/{fp} · qawl/method · qawl/search.
 */
fun NavGraphBuilder.qawlGraph(nav: NavController) {
    composable(Routes.Qawl) { QawlHomeScreen(nav) }
    composable(QawlCatRoute, arguments = listOf(navArgument("id") { type = NavType.IntType })) { e ->
        QawlCatScreen(nav, e.arguments?.getInt("id") ?: 0)
    }
    composable(QawlStateRoute, arguments = listOf(navArgument("id") { type = NavType.IntType })) { e ->
        QawlStateScreen(nav, e.arguments?.getInt("id") ?: 0)
    }
    composable(
        QawlSayRoute,
        arguments = listOf(
            navArgument("stateId") { type = NavType.IntType },
            navArgument("fp") { type = NavType.StringType },
        ),
    ) { e ->
        QawlSayingScreen(nav, e.arguments?.getInt("stateId") ?: 0, e.arguments?.getString("fp").orEmpty())
    }
    composable(QawlMethodRoute) { QawlMethodScreen(nav) }
    composable(QawlSearchRoute) { QawlSearchScreen(nav) }
}
