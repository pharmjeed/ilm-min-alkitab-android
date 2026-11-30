package com.pharmjeed.ilmminalkitab.features.saved

import androidx.compose.runtime.Composable
import com.pharmjeed.ilmminalkitab.ui.CenteredMessage
import com.pharmjeed.ilmminalkitab.ui.IlmPage

/** «محفوظاتي» — filled in phase 4 (saving needs the optional account). */
@Composable
fun SavedScreen() {
    IlmPage(title = "محفوظاتي", scroll = false) {
        CenteredMessage("سجّل الدخول لتحفظ ما يعجبك وتجده على أي جهاز.")
    }
}
