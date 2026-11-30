package com.pharmjeed.ilmminalkitab.features.names

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavController
import androidx.navigation.compose.composable
import androidx.compose.runtime.Composable
import com.pharmjeed.ilmminalkitab.nav.Routes
import com.pharmjeed.ilmminalkitab.ui.CenteredMessage
import com.pharmjeed.ilmminalkitab.ui.IlmPage

/** «كنز الأسماء الحسنى» — filled in phase 3. */
fun NavGraphBuilder.namesGraph(nav: NavController) {
    composable(Routes.Names) { NamesPlaceholder { nav.popBackStack() } }
}

@Composable
private fun NamesPlaceholder(onBack: () -> Unit) {
    IlmPage(title = "كنز الأسماء الحسنى", onBack = onBack, scroll = false) { CenteredMessage("قريبًا") }
}
