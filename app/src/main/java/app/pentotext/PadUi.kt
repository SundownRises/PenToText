package app.pentotext

import android.view.MotionEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import kotlin.math.hypot

val Excalifont = FontFamily(Font(R.font.excalifont))

private val ExcalidrawPurple = Color(0xFF6965DB)
private val Paper = Color(0xFFFFFDF7)

@Composable
fun OverlayRoot(s: PadService) {
    MaterialTheme(colorScheme = lightColorScheme(primary = ExcalidrawPurple)) {
        if (s.expanded) Panel(s) else Bubble(s)
    }
}

@Composable
private fun Bubble(s: PadService) {
    Box(
        Modifier
            .padding(6.dp)
            .size(56.dp)
            .shadow(6.dp, CircleShape)
            .background(ExcalidrawPurple, CircleShape)
            .dragsWindow(s, onTap = { s.expanded = true }),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(R.drawable.ic_pen), contentDescription = "Open writing pad", tint = Color.White)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Panel(s: PadService) {
    val hasText = !s.text.isEmpty
    Surface(
        modifier = Modifier.padding(8.dp),
        shape = RoundedCornerShape(16.dp),
        shadowElevation = 10.dp,
        color = Color(0xFFF7F7FA),
    ) {
        Column(Modifier.width(s.padWidthDp.dp).padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.weight(1f).height(40.dp).dragsWindow(s),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text("≡  Pen to Text  (drag here)", fontWeight = FontWeight.Medium, color = Color(0xFF444444))
                }
                TextButton(onClick = s::collapse) { Text("Minimise") }
            }

            Box(
                Modifier
                    .fillMaxWidth()
                    .height((s.bandCount * PadService.BAND_DP).dp)
                    .border(1.dp, Color(0xFFDDDDE5)),
            ) {
                AndroidView(
                    factory = { ctx -> InkSurfaceView(ctx, s.ink, s.bandPx).also { s.padView = it } },
                    onRelease = { if (s.padView === it) s.padView = null },
                    modifier = Modifier.fillMaxSize(),
                )
                if (s.strokeCount == 0) {
                    Text(
                        "Write with the pen, one line per ruled line. Fingers and palm are ignored.",
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp),
                        color = Color(0xFF9AA4B0),
                        fontSize = 13.sp,
                    )
                }
            }

            s.editing?.let { (line, index) ->
                s.text.lines.getOrNull(line)?.getOrNull(index)?.let { word -> EditWordCard(s, word) }
            }

            Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp, max = 200.dp)
                    .background(Paper, RoundedCornerShape(8.dp))
                    .border(1.dp, Color(0xFFDDDDE5), RoundedCornerShape(8.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
                when {
                    s.busy -> Text("Reading your handwriting…", color = Color.Gray)
                    !hasText -> Text("Tap Convert to see the text here. Then tap any word to fix it.", color = Color.Gray)
                    else -> PreviewText(s)
                }
            }

            if (hasText && s.strokeCount > s.convertedStrokeCount) {
                Text("You've written more since converting. Tap Convert again to include it.", fontSize = 13.sp, color = Color(0xFFB26A00))
            }
            s.status?.let { Text(it, fontSize = 13.sp, color = Color(0xFFB00020)) }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = s::clearAll) { Text("Clear") }
                Button(onClick = s::convert, enabled = !s.busy && s.strokeCount > 0) { Text("Convert") }
                Spacer(Modifier.weight(1f))
                Text("Keep line breaks", fontSize = 14.sp)
                Switch(checked = s.keepLineBreaks, onCheckedChange = s::updateKeepLineBreaks)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { s.copy(forExcalidraw = true) }, enabled = hasText && !s.busy) {
                    Text("Copy for Excalidraw")
                }
                OutlinedButton(onClick = { s.copy(forExcalidraw = false) }, enabled = hasText && !s.busy) {
                    Text("Copy text")
                }
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier.size(40.dp).resizesPanel(s),
                    contentAlignment = Alignment.BottomEnd,
                ) { Text("◢", color = Color(0xFF9AA4B0), fontSize = 22.sp) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PreviewText(s: PadService) {
    val style = TextStyle(fontFamily = Excalifont, fontSize = 24.sp, color = Color(0xFF1E1E1E))

    @Composable
    fun WordChip(line: Int, index: Int, word: Word) {
        val selected = s.editing == (line to index)
        Text(
            word.text,
            style = style,
            modifier = Modifier
                .background(if (selected) Color(0xFFE0DFFF) else Color.Transparent, RoundedCornerShape(4.dp))
                .clickable { s.startEdit(line, index) }
                .padding(horizontal = 3.dp, vertical = 1.dp),
        )
    }

    if (s.keepLineBreaks) {
        Column {
            s.text.lines.forEachIndexed { li, words ->
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    words.forEachIndexed { wi, w -> WordChip(li, wi, w) }
                }
            }
        }
    } else {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            s.text.lines.forEachIndexed { li, words -> words.forEachIndexed { wi, w -> WordChip(li, wi, w) } }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditWordCard(s: PadService, word: Word) {
    var value by remember(word) { mutableStateOf(word.text) }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(word) {
        // The window only becomes focusable once the layout update lands.
        delay(150)
        focus.requestFocus()
        keyboard?.show()
    }
    Surface(shape = RoundedCornerShape(10.dp), color = Color.White, shadowElevation = 2.dp) {
        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (word.alternatives.isNotEmpty()) {
                Text("Did you mean:", fontSize = 13.sp, color = Color.Gray)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    word.alternatives.forEach { alt ->
                        OutlinedButton(onClick = { s.applyEdit(alt) }) {
                            Text(alt, fontFamily = Excalifont, fontSize = 20.sp)
                        }
                    }
                }
            }
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                singleLine = true,
                textStyle = TextStyle(fontFamily = Excalifont, fontSize = 22.sp),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { s.applyEdit("") }) { Text("Delete word") }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = s::cancelEdit) { Text("Cancel") }
                Button(onClick = { s.applyEdit(value) }) { Text("OK") }
            }
        }
    }
}

/**
 * Drags the whole overlay window. Uses raw screen coordinates, because the window moves under the
 * finger and window-relative positions would jump.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun Modifier.dragsWindow(s: PadService, onTap: (() -> Unit)? = null): Modifier {
    val slop = LocalViewConfiguration.current.touchSlop
    val t = remember { TouchTrack() }
    return pointerInteropFilter { e ->
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> t.down(e.rawX, e.rawY)
            MotionEvent.ACTION_MOVE -> {
                if (!t.dragging && hypot(e.rawX - t.startX, e.rawY - t.startY) > slop) t.dragging = true
                if (t.dragging) s.moveBy(e.rawX - t.lastX, e.rawY - t.lastY)
                t.lastX = e.rawX
                t.lastY = e.rawY
            }
            MotionEvent.ACTION_UP -> if (t.dragging) s.savePosition() else onTap?.invoke()
        }
        true
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun Modifier.resizesPanel(s: PadService): Modifier {
    val t = remember { TouchTrack() }
    return pointerInteropFilter { e ->
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                t.down(e.rawX, e.rawY)
                s.beginResize()
            }
            MotionEvent.ACTION_MOVE -> s.resizeTo(e.rawX - t.startX, e.rawY - t.startY)
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> s.endResize()
        }
        true
    }
}

private class TouchTrack {
    var startX = 0f
    var startY = 0f
    var lastX = 0f
    var lastY = 0f
    var dragging = false

    fun down(x: Float, y: Float) {
        startX = x; startY = y; lastX = x; lastY = y; dragging = false
    }
}
