package app.ringfile

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Paper = Color(0xFFF5F1E6)
val Ink = Color(0xFF33352B)
val Soft = Color(0xFF5F5E50)
val Hair = Color(0xFFCBC4AD)
val Rust = Color(0xFF8A4C38)
val Green = Color(0xFF456256)
val Olive = Color(0xFF6D5C23)
val Clay = Color(0xFFA5624A)
val Violet = Color(0xFF745F87)
val Ochre = Color(0xFF94813D)

val Serif = FontFamily(
    Font(R.font.cormorant_medium, FontWeight.Normal),
    Font(R.font.cormorant_bold, FontWeight.Bold),
    Font(R.font.cormorant_italic, FontWeight.Normal, FontStyle.Italic),
)
val Typewriter = FontFamily(Font(R.font.special_elite))

@Composable
fun Label(
    text: String,
    size: Int,
    color: Color = Ink,
    modifier: Modifier = Modifier,
    bold: Boolean = false,
    italic: Boolean = false,
) = Text(
    text, modifier, color = color, fontSize = size.sp, fontFamily = Serif,
    fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
    fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
)

@Composable
fun Stamp(text: String, color: Color, modifier: Modifier = Modifier) =
    Text(text, modifier, color = color, fontSize = 16.sp, fontFamily = Typewriter, letterSpacing = 3.sp)
