package pl.streakker.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Background = Color(0xFF0B0B0D)
val Panel = Color(0xFF1A1A1D)
val Surface2 = Color(0xFF28282C)
val Line = Color(0xFF303033)
val Ink = Color(0xFFFAFAFB)
val Secondary = Color(0xFFADADB5)
val Quiet = Color(0xFF92929B)
val Ember = Color(0xFFFF823D)
val Alert = Color(0xFFFF7979)

/** Only for text inside controls with a fixed physical size. */
@Composable
fun fitLabel(preferred: TextUnit, limit: Dp): TextUnit = with(LocalDensity.current) {
    if (preferred.toDp() <= limit) preferred else limit.toSp()
}

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun jakarta(weight: FontWeight) = Font(
    R.font.plus_jakarta,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)
val Jakarta = FontFamily(
    jakarta(FontWeight.Normal), jakarta(FontWeight.Medium), jakarta(FontWeight.SemiBold),
    jakarta(FontWeight.Bold), jakarta(FontWeight.ExtraBold),
)

@Composable
fun StreakkerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Ember, onPrimary = Background, surface = Panel, background = Background,
            onBackground = Ink, onSurface = Ink, surfaceContainer = Panel,
            onSurfaceVariant = Secondary, outline = Quiet, error = Alert,
        ),
    ) {
        ProvideTextStyle(TextStyle(fontFamily = Jakarta, color = Ink, fontSize = 15.sp), content)
    }
}

enum class Glyph(val data: String = "") {
    Home("M3 10.1 Q3 9 4.1 8.1 L10.2 3.2 Q12 1.8 13.8 3.2 L19.9 8.1 Q21 9 21 10.1 V18.6 Q21 21 18.6 21 H5.4 Q3 21 3 18.6 Z"),
    List("M2.5 5.7 L4 7.2 L6.8 4 M10.5 5.8 H21 M2.5 12 L4 13.5 L6.8 10.3 M10.5 12.1 H21 M2.5 18.3 L4 19.8 L6.8 16.6 M10.5 18.4 H21"),
    Gear("M9.3 3.8 Q9.5 2 11 2 H13 Q14.5 2 14.7 3.8 L15 4.9 L17.1 6.1 L18.4 5.8 Q19.8 5.3 20.5 6.6 L21.5 8.5 Q22.1 9.6 20.9 10.7 L20 11.4 V13 L21 13.9 Q22.1 14.9 21.3 16.2 L20.3 17.9 Q19.5 19.2 18.1 18.7 L16.9 18.3 L15 19.4 L14.7 20.6 Q14.4 22 13 22 H11 Q9.6 22 9.3 20.6 L9 19.4 L7.1 18.3 L5.9 18.7 Q4.5 19.2 3.7 17.9 L2.7 16.2 Q1.9 14.9 3 13.9 L4 13 V11.4 L3.1 10.7 Q1.9 9.6 2.5 8.5 L3.5 6.6 Q4.2 5.3 5.6 5.8 L6.9 6.1 L9 4.9 Z"),
    Calendar("M7 2 V6 M17 2 V6 M3 9 H21 M8 13 H8.3 M12 13 H12.3 M16 13 H16.3 M8 16.8 H8.3 M12 16.8 H12.3"),
    Trophy("M6 3.2 H18 V8.6 C18 12.5 15.6 15.4 12 15.4 C8.4 15.4 6 12.5 6 8.6 Z M6 5.4 H2.5 V7.1 Q2.5 12 7.2 12.6 M18 5.4 H21.5 V7.1 Q21.5 12 16.8 12.6 M12 15.4 V20.5 M7.6 20.8 H16.4"),
    Crown("M2 6.5 L7.8 11.5 L12 3.5 L16.2 11.5 L22 6.5 L19.7 16.8 H4.3 Z M5.4 20.5 H18.6"),
    Lock("M7 10 V7 A5 5 0 0 1 17 7 V10 M6.5 10 H17.5 Q20 10 20 12.5 V18.5 Q20 21 17.5 21 H6.5 Q4 21 4 18.5 V12.5 Q4 10 6.5 10 Z M12 14 V17"),
    Check("M4.6 12.5 L9.5 17.2 L19.7 6.9"),
    Globe("M21.5 12 A9.5 9.5 0 1 1 2.5 12 A9.5 9.5 0 1 1 21.5 12 Z M2.5 12 H21.5 M12 2.5 C6.7 7 6.7 17 12 21.5 C17.3 17 17.3 7 12 2.5 Z"),
    Down("M6 9 L12 15 L18 9"),
    Right("M9 5 L16 12 L9 19"),
    Left("M15 5 L8 12 L15 19"),
    Arrow("M12 20 V4 M4.5 11.5 L12 4 L19.5 11.5"),
    Account("M3 21 V19 C3 12 21 12 21 19 V21 M16.3 7 A4.3 4.3 0 1 1 7.7 7 A4.3 4.3 0 1 1 16.3 7 Z"),
    Email("M5 4 H19 Q22 4 22 7 V17 Q22 20 19 20 H5 Q2 20 2 17 V7 Q2 4 5 4 M3 6 L10.4 12 Q12 13.2 13.6 12 L21 6"),
    Close("M6 6 L18 18 M6 18 L18 6"),
    More,
    Widget("M3 5 Q3 3 5 3 H9 V9 H3 Z M15 3 H19 Q21 3 21 5 V9 H15 Z M3 15 H9 V21 H5 Q3 21 3 19 Z M18 14 V22 M14 18 H22"),
    Plus("M5 12 H19 M12 5 V19"),
    Edit("M4 15.3 L15.6 3.7 Q17.2 2 18.9 3.7 L20.3 5.1 Q22 6.8 20.3 8.5 L8.8 20 L3 21 Z M14 5.5 L18.6 10"),
    Bin("M3.3 6 H20.7 M9 6 V4 Q9 2.5 10.5 2.5 H13.5 Q15 2.5 15 4 V6 M5.4 6 L6.2 19 Q6.4 21.5 8.8 21.5 H15.2 Q17.6 21.5 17.8 19 L18.6 6 M10 10 V17 M14 10 V17"),
    Haptic("M3.3 6 Q.1 12 3.3 18 M20.7 6 Q23.9 12 20.7 18 M11 17 H13"),
    Motion("M2 12 H5 L8.5 4 L13 20 L16.5 9 L18 12 H22"),
    Bell("M5 10 A7 7 0 0 1 19 10 C19 14.5 21 15 21 16.8 Q21 18 19.5 18 H4.5 Q3 18 3 16.8 C3 15 5 14.5 5 10 Z M10 20.6 Q12 23 14 20.6 M12 2 V3"),
    Updates("M20.7 9 A9 9 0 0 0 5.2 6.1 L3.2 8.5 M3.2 3.2 V8.5 H8.5 M3.3 15 A9 9 0 0 0 18.8 17.9 L20.8 15.5 M20.8 20.8 V15.5 H15.5"),
    Shield("M12 2.3 Q16.2 4.7 20 5.4 V11 C20 16.1 16.6 19.5 12 21.7 C7.4 19.5 4 16.1 4 11 V5.4 Q7.8 4.7 12 2.3 Z M8.7 11.6 L11 13.9 L15.6 9.3"),
    Moon("M20.9 14.7 A9.1 9.1 0 0 1 9.3 3.1 A9.2 9.2 0 1 0 20.9 14.7 Z M17.3 3.5 V8.3 M14.9 5.9 H19.7"),
    Bolt("M13.5 2 L4 13 H11 L10.4 22 L20 10.8 H13 Z"),
    Clock("M21.5 12 A9.5 9.5 0 1 1 2.5 12 A9.5 9.5 0 1 1 21.5 12 Z M12 6.5 V12 L16 14.5"),
    Keyboard("M4 5 H20 Q22 5 22 7 V17 Q22 19 20 19 H4 Q2 19 2 17 V7 Q2 5 4 5 Z M6 9 h.1 M10 9 h.1 M14 9 h.1 M18 9 h.1 M6 12 h.1 M10 12 h.1 M14 12 h.1 M18 12 h.1 M8 15.3 H16"),
    Wave("M3 10 V14 M7.5 6 V18 M12 2.5 V21.5 M16.5 7 V17 M21 10 V14"),
    Fire("M12 2 C13 8 4 9 4 15 A8 8 0 0 0 20 15 Q20 10 16 7 Q17 11 14 12 Q16 6 12 2 Z M9 21 Q8 17 12 14 Q12 16 14 17 Q16 19 15 21"),
    Finger("M3 11 C3 5.6 7 2 12 2 C17 2 21 6 21 11 M6.4 19 C7.7 16.6 7.4 13.9 7.4 11.5 C7.4 5.3 16.5 5.2 16.5 11.5 Q16.5 17.2 19 18.8 M3.1 15 Q3.8 12.2 3 11 M11.9 11 Q12.5 18.4 10.2 21.7 M14.5 20.3 L15.3 21.5 M20.8 14.2 L21.3 15.6"),
    Play("M7 4.8 Q7 3.4 8.5 4.2 L19.5 11.1 Q20.9 12 19.5 12.9 L8.5 19.8 Q7 20.6 7 19.2 Z"),
    ;
    val vector: Path by lazy { PathParser().parsePathString(data).toPath() }
}

@Composable
fun IconArt(
    glyph: Glyph,
    color: Color,
    modifier: Modifier,
    filled: Boolean = false,
) {
    Canvas(modifier) {
        scale(size.minDimension / 24f, pivot = Offset.Zero) {
            val stroke = Stroke(
                width = when (glyph) {
                    Glyph.Check -> 2.7f
                    Glyph.Finger -> 1.65f
                    else -> 1.95f
                }, cap = StrokeCap.Round, join = StrokeJoin.Round,
            )
            if (glyph != Glyph.More) {
                if (filled) drawPath(glyph.vector, color)
                else drawPath(glyph.vector, color, style = stroke)
            }
            when (glyph) {
                Glyph.Gear -> drawCircle(color, 3.45f, Offset(12f,12f), style = stroke)
                Glyph.Home -> drawRoundRect(if (filled) Color(0xFF202021) else color,
                    Offset(9f, 12.5f), Size(6f, 6f), CornerRadius(1.7f))
                Glyph.Calendar -> drawRoundRect(color, Offset(3f,4f), Size(18f,17f), CornerRadius(4f), style = stroke)
                Glyph.Haptic -> drawRoundRect(color, Offset(6.5f,3f), Size(11f,18f), CornerRadius(2.5f), style = stroke)
                Glyph.More -> for (x in 6..18 step 6) drawCircle(color, 1.6f, Offset(x.toFloat(),12f))
                else -> Unit
            }
        }
    }
}

@Composable
internal fun RoundButton(
    glyph: Glyph, label: String, onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Ink, background: Color = Panel, enabled: Boolean = true,
    cue: Cue? = when (glyph) {
        Glyph.Calendar, Glyph.Plus, Glyph.More -> Cue.Open
        Glyph.Close -> Cue.Close
        Glyph.Left, Glyph.Right -> Cue.Detent
        else -> Cue.Select
    },
) {
    Box(
        modifier.size(48.dp).touchClick(cue = cue, enabled = enabled, light = background == Ink,
            depth = 1.15f, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(42.dp).background(background, CircleShape), contentAlignment = Alignment.Center) {
            if (glyph == Glyph.Crown) Medal(Milestone.Crown, enabled, Modifier.size(30.dp))
            else IconArt(glyph, if (enabled) color else color.copy(alpha = .27f), Modifier.size(22.dp))
        }
    }
}
