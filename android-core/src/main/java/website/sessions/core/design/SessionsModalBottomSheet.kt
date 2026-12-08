package website.sessions.core.design

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetDefaults
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape

/**
 * Material's [ModalBottomSheet], kept below the status bar. The sheet draws
 * edge to edge, so one that stands full height (a seat map, the sign-in
 * sheet) ran its drag handle up under the clock; every Sessions sheet goes
 * through here so none does. Same parameters as Material's, for the ones the
 * apps set.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionsModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(),
    shape: Shape = BottomSheetDefaults.ExpandedShape,
    containerColor: Color = BottomSheetDefaults.ContainerColor,
    properties: ModalBottomSheetProperties = ModalBottomSheetDefaults.properties,
    /**
     * False keeps the drag handle's room but hides it: a sheet with another stacked over it peeks
     * out above that one, and two handles read as two things to drag.
     */
    showsDragHandle: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier.statusBarsPadding(),
        sheetState = sheetState,
        shape = shape,
        containerColor = containerColor,
        properties = properties,
        dragHandle = { Box(Modifier.alpha(if (showsDragHandle) 1f else 0f)) { BottomSheetDefaults.DragHandle() } },
        content = content,
    )
}
