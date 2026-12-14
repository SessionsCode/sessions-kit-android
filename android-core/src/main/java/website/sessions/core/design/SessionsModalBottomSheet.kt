package website.sessions.core.design

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetDefaults
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.clearAndSetSemantics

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
    /**
     * False gives the drag handle's strip back to the content, so a sheet that leads with
     * full-bleed art (a product's hero) runs it to the sheet's top edge and draws its own handle
     * over it ([SheetDragHandle]). Dragging the sheet down still works from anywhere at its top.
     */
    reservesDragHandle: Boolean = true,
    /**
     * Draws the drag handle over the content's top instead of in a band of its own above it, in
     * this colour: a sheet that opens on a photo runs it to the sheet's top edge, under the handle,
     * as iPhone's sheets do. Null keeps Material's band.
     */
    dragHandleOverContent: Color? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (dragHandleOverContent != null) {
        ModalBottomSheet(
            onDismissRequest = onDismissRequest,
            modifier = modifier.statusBarsPadding(),
            sheetState = sheetState,
            shape = shape,
            containerColor = containerColor,
            properties = properties,
            dragHandle = null,
        ) {
            Box(Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth(), content = content)
                if (showsDragHandle) {
                    BottomSheetDefaults.DragHandle(
                        modifier = Modifier.align(Alignment.TopCenter).clearAndSetSemantics {},
                        color = dragHandleOverContent,
                    )
                }
            }
        }
        return
    }
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        modifier = modifier.statusBarsPadding(),
        sheetState = sheetState,
        shape = shape,
        containerColor = containerColor,
        properties = properties,
        dragHandle = if (reservesDragHandle) {
            { Box(Modifier.alpha(if (showsDragHandle) 1f else 0f)) { BottomSheetDefaults.DragHandle() } }
        } else {
            null
        },
        content = content,
    )
}

/**
 * The sheet's drag handle drawn over its content, for a sheet that gives the handle's strip to
 * full-bleed art ([SessionsModalBottomSheet]'s `reservesDragHandle = false`). Decorative: the
 * sheet's own X and swipe are the ways out.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SheetDragHandle(modifier: Modifier = Modifier) {
    Box(modifier.clearAndSetSemantics {}) { BottomSheetDefaults.DragHandle() }
}
