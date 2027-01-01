package app.ringfile

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** A scrolling page on paper, with a way back. */
@Composable
fun Page(title: String, back: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Paper).safeDrawingPadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 28.dp),
    ) {
        Stamp("‹ $back", Rust, Modifier.clickable(onClick = onBack).padding(vertical = 12.dp))
        Label(title, 44)
        content()
        Box(Modifier.height(32.dp))
    }
}

@Composable
fun Pill(text: String, color: Color, modifier: Modifier = Modifier.fillMaxWidth(), onClick: () -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    val press = remember { MutableInteractionSource() }
    val down by press.collectIsPressedAsState()
    val squeeze by animateFloatAsState(if (down) 0.96f else 1f, tween(120), label = "press")
    val fill by animateColorAsState(color, tween(220), label = "fill")
    Box(
        modifier.padding(vertical = 5.dp).graphicsLayer {
            scaleX = squeeze
            scaleY = squeeze
        }.height(56.dp).clip(shape).background(fill).clickable(press, LocalIndication.current, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Label(text, 22, Paper, bold = true) }
}

@Composable
fun TextLink(text: String, color: Color, onClick: () -> Unit) =
    Label(text, 19, color, Modifier.clickable(onClick = onClick).padding(vertical = 14.dp))

/** A small heading above a group. */
@Composable
fun Section(name: String) {
    Box(Modifier.height(24.dp))
    Stamp(name, Rust)
    HorizontalDivider(Modifier.padding(top = 6.dp, bottom = 4.dp), color = Hair)
}

/** A row that opens something. */
@Composable
fun Entry(name: String, about: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Label(name, 25, bold = true)
            if (about.isNotEmpty()) Label(about, 17, Soft)
        }
        Label("›", 28, Soft)
    }
    HorizontalDivider(color = Hair)
}

@Composable
fun Pair2(name: String, value: String, color: Color = Ink) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Label(name, 20, modifier = Modifier.weight(1f))
        Label(value, 20, color, bold = true)
    }
}

@Composable
fun Field(name: String, value: String, modifier: Modifier = Modifier.fillMaxWidth(), number: Boolean = false, lines: Int = 1, secret: Boolean = false, onChange: (String) -> Unit) {
    Column(modifier) {
        Label(name, 17, Soft)
        BasicTextField(
            value, onChange,
            Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 10.dp).border(1.dp, Hair).padding(12.dp)
                .semantics { contentDescription = name },
            textStyle = TextStyle(color = Ink, fontFamily = Serif, fontSize = 22.sp),
            singleLine = lines == 1,
            minLines = lines,
            visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = if (number) KeyboardOptions(keyboardType = KeyboardType.Decimal) else KeyboardOptions.Default,
        )
    }
}

private fun path(d: String): Path = PathParser().parsePathString(d).toPath()

private fun DrawScope.pose(p: Pose, line: Path, alpha: Float) {
    val stroke = Stroke(5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val ink = Ink.copy(alpha = alpha)
    drawPath(line, ink, style = stroke)
    drawCircle(ink, 13f, Offset(p.head.first, p.head.second), style = stroke)
    p.bag?.let { drawRoundRect(ink, Offset(it.first - 14f, it.second), Size(28f, 22f), CornerRadius(6f), style = stroke) }
}

/** A stick figure that fades between the start and the end of a move. */
@Composable
fun Figure(id: String, name: String) {
    val d = Figures[id] ?: return
    val a = remember(id) { path(d.a.path) }
    val b = remember(id) { d.b?.let { path(it.path) } }
    val props = remember(id) { if (d.props.isEmpty()) null else path(d.props) }
    val mix by rememberInfiniteTransition(label = "move").animateFloat(
        0f, 0f,
        infiniteRepeatable(keyframes {
            durationMillis = 5000
            0f at 1500
            1f at 2500
            1f at 4000
            0f at 5000
        }, RepeatMode.Restart),
        label = "mix",
    )
    Canvas(Modifier.fillMaxWidth().aspectRatio(334f / 184f).semantics { contentDescription = name }) {
        scale(size.width / 334f, pivot = Offset.Zero) {
            translate(top = -36f) {
                drawLine(Soft, Offset(30f, 214f), Offset(304f, 214f), 2f)
                if (props != null) drawPath(props, Soft, style = Stroke(3f))
                val end = d.b
                if (end == null || b == null) pose(d.a, a, 1f)
                else {
                    pose(end, b, 0.12f + 0.88f * mix)
                    pose(d.a, a, 1f - 0.88f * mix)
                }
            }
        }
    }
}
