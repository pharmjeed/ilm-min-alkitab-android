package com.pharmjeed.ilmminalkitab.features.qawl

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavController
import androidx.navigation.compose.composable
import androidx.compose.runtime.Composable
import com.pharmjeed.ilmminalkitab.nav.Routes
import com.pharmjeed.ilmminalkitab.ui.CenteredMessage
import com.pharmjeed.ilmminalkitab.ui.IlmPage

/** «ماذا أقول؟» — filled in phase 3. */
fun NavGraphBuilder.qawlGraph(nav: NavController) {
    composable(Routes.Qawl) { QawlPlaceholder { nav.popBackStack() } }
}

@Composable
private fun QawlPlaceholder(onBack: () -> Unit) {
    IlmPage(title = "ماذا أقول؟", onBack = onBack, scroll = false) { CenteredMessage("قريبًا") }
}
