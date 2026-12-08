package website.sessions.buyer.ui.checkout

import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Box
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedVisibility
import android.graphics.Bitmap
import android.graphics.Paint
import android.util.Base64
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import website.sessions.buyer.R
import website.sessions.core.design.LocalBrandTheme
import website.sessions.core.design.SessionsType
import website.sessions.core.design.Spacing
import java.io.ByteArrayOutputStream

/**
 * A drawing pad under its label that reports the signature as the
 * `data:image/png;base64,…` the web's `SignaturePad` submits after every
 * stroke, and null once cleared. TalkBack hears the label, "signed" or "not
 * signed", and "required" on the pad; Clear sits inset in its top corner, shown
 * once there is something to clear.
 */
@Composable
fun SignaturePad(
    label: String,
    required: String?,
    clearLabel: String,
    onChange: (dataUrl: String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val brand = LocalBrandTheme.current
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var padSize by remember { mutableStateOf(IntSize.Zero) }
    val shape = RoundedCornerShape(brand.radii.md)
    val signed = stringResource(R.string.purchase_block_signature_signed)
    val empty = stringResource(R.string.purchase_block_signature_empty)
    val state = listOfNotNull(if (strokes.isEmpty()) empty else signed, required).joinToString(", ")

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(
            if (required != null) "$label *" else label,
            style = SessionsType.rowSubtitle,
            color = brand.surfacePrimaryTextSubdued,
            // The pad announces the label itself.
            modifier = Modifier.clearAndSetSemantics {},
        )
        Box(Modifier.fillMaxWidth()) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(160.dp)
                .clip(shape)
                .background(brand.surfaceSecondaryBackground)
                // The subdued text colour, not the hairline border token: the
                // pad's edge has to reach 3:1 against the sheet to be found.
                .border(BorderStroke(1.dp, brand.surfacePrimaryTextSubdued), shape)
                .semantics {
                    contentDescription = label
                    stateDescription = state
                }
                .onSizeChanged { padSize = it }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { strokes.add(listOf(it)) },
                        onDrag = { change, _ ->
                            change.consume()
                            if (strokes.isNotEmpty()) strokes[strokes.lastIndex] = strokes.last() + change.position
                        },
                        onDragEnd = { onChange(signatureDataUrl(strokes, padSize)) },
                    )
                },
        ) {
            strokes.forEach { stroke ->
                val path = Path()
                stroke.firstOrNull()?.let { path.moveTo(it.x, it.y) }
                stroke.drop(1).forEach { path.lineTo(it.x, it.y) }
                drawPath(path, brand.surfacePrimaryText, style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
        // Clear sits inset in the pad's top corner and fades in once there's
        // something to clear — the web's SignaturePad, and iOS.
        androidx.compose.animation.AnimatedVisibility(
            visible = strokes.isNotEmpty(),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
        ) {
            TextButton(
                onClick = {
                    strokes.clear()
                    onChange(null)
                },
                colors = ButtonDefaults.textButtonColors(
                    containerColor = brand.surfacePrimaryBackground.copy(alpha = 0.85f),
                    contentColor = brand.accent,
                ),
                shape = brand.radii.buttonShape,
            ) { Text(clearLabel) }
        }
        }
    }
}

/** Renders the strokes black-on-white to the `data:image/png;base64,…` the web submits. */
internal fun signatureDataUrl(strokes: List<List<Offset>>, size: IntSize): String? {
    if (strokes.isEmpty() || size.width == 0 || size.height == 0) return null
    val bitmap = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bitmap)
    canvas.drawColor(android.graphics.Color.WHITE)
    val paint = Paint().apply {
        color = android.graphics.Color.BLACK
        style = Paint.Style.STROKE
        strokeWidth = 5f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        isAntiAlias = true
    }
    strokes.forEach { stroke ->
        val path = android.graphics.Path()
        stroke.firstOrNull()?.let { path.moveTo(it.x, it.y) }
        stroke.drop(1).forEach { path.lineTo(it.x, it.y) }
        canvas.drawPath(path, paint)
    }
    val bytes = ByteArrayOutputStream().use {
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        it.toByteArray()
    }
    return "data:image/png;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
}
