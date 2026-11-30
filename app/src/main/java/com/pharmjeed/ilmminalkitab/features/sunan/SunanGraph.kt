package com.pharmjeed.ilmminalkitab.features.sunan

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavController
import androidx.navigation.compose.composable
import androidx.compose.runtime.Composable
import com.pharmjeed.ilmminalkitab.nav.Routes
import com.pharmjeed.ilmminalkitab.ui.CenteredMessage
import com.pharmjeed.ilmminalkitab.ui.IlmPage

/** «سر علم السنن والأسباب» — filled in phase 3. */
fun NavGraphBuilder.sunanGraph(nav: NavController) {
    composable(Routes.Sunan) { SunanPlaceholder { nav.popBackStack() } }
}

@Composable
private fun SunanPlaceholder(onBack: () -> Unit) {
    IlmPage(title = "سر علم السنن والأسباب", onBack = onBack, scroll = false) { CenteredMessage("قريبًا") }
}
