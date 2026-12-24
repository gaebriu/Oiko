package com.gaebriu.oiko.ui.sheets

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.runtime.Composable
import com.gaebriu.oiko.ui.theme.LocalReduceMotion

/** Material's sheet, which shrinks under the back gesture. With the system's animations removed it only closes. */
@Composable
fun OikoSheet(onDismiss: () -> Unit, sheetState: SheetState, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        BackHandler(LocalReduceMotion.current, onDismiss)
        content()
    }
}
