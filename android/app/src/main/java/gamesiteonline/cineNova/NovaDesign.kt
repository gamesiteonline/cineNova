package gamesiteonline.cineNova

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*

val NovaTypography = Typography(
    displaySmall = TextStyle(fontSize = 40.sp, lineHeight = 44.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1.6).sp),
    headlineMedium = TextStyle(fontSize = 30.sp, lineHeight = 35.sp, fontWeight = FontWeight.Bold, letterSpacing = (-.9).sp),
    headlineSmall = TextStyle(fontSize = 26.sp, lineHeight = 31.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-.6).sp),
    titleLarge = TextStyle(fontSize = 21.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-.4).sp),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
)
val NovaShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp), small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp), large = RoundedCornerShape(27.dp),
    extraLarge = RoundedCornerShape(34.dp)
)

fun novaColors(mode: String?, light: Boolean): ColorScheme {
    if (light) return lightColorScheme(
        primary = Color(0xff5145b0), onPrimary = Color.White,
        background = Color(0xfff4f3f8), onBackground = Color(0xff191827),
        surface = Color(0xfffaf9fd), onSurface = Color(0xff191827),
        surfaceVariant = Color(0xffe9e7f0), onSurfaceVariant = Color(0xff656373),
        secondaryContainer = Color(0xffe5dfff), onSecondaryContainer = Color(0xff35287a),
        outline = Color(0xffbcb8cb), outlineVariant = Color(0xffdad7e4)
    )
    val (background, panel, accent) = when(mode) {
        "OLED" -> Triple(Color.Black, Color(0xff121214), Color(0xffb5a5ff))
        "Crimson" -> Triple(Color(0xff160d16), Color(0xff291a29), Color(0xffffa0b8))
        "Ocean" -> Triple(Color(0xff09131d), Color(0xff142638), Color(0xff8bcbff))
        else -> Triple(Color(0xff10111b), Color(0xff202232), Color(0xffb9a9ff))
    }
    return darkColorScheme(
        primary = accent, onPrimary = Color(0xff1b1534),
        background = background, onBackground = Color(0xfff5f4fb),
        surface = panel, onSurface = Color(0xfff5f4fb),
        surfaceVariant = panel, onSurfaceVariant = Color(0xffb7b9cb),
        secondaryContainer = accent.copy(alpha = .17f), onSecondaryContainer = accent,
        outline = Color(0xff62667a), outlineVariant = accent.copy(alpha = .19f),
        surfaceContainer = panel, surfaceContainerHigh = panel
    )
}

@Composable fun GlassPanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val c = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(26.dp)
    Column(modifier.clip(shape).background(Brush.linearGradient(listOf(c.surface, c.surfaceVariant.copy(alpha = .65f))))
        .border(1.dp, c.outlineVariant, shape).padding(18.dp), content = content)
}

@Composable fun GlassTabBar(names: List<String>, icons: List<ImageVector>, selected: Int, choose: (Int) -> Unit) {
    val c = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(32.dp)
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)) {
        Row(Modifier.fillMaxWidth().shadow(10.dp, shape).clip(shape)
            .background(Brush.verticalGradient(listOf(c.surface, c.surface.copy(alpha = .96f))))
            .border(1.dp, c.outlineVariant, shape).padding(horizontal = 5.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            names.forEachIndexed { i, name ->
                val active = i == selected
                Column(Modifier.weight(1f).heightIn(min = 56.dp).clip(RoundedCornerShape(24.dp))
                    .background(if(active) c.primary.copy(alpha=.16f) else Color.Transparent)
                    .selectable(selected = active, role = Role.Tab, onClick = { choose(i) })
                    .padding(vertical = 8.dp, horizontal = 3.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(icons[i], null, Modifier.size(23.dp), tint = if(active) c.primary else c.onSurfaceVariant)
                    Spacer(Modifier.height(4.dp))
                    Text(name, fontSize = 10.sp, fontWeight = if(active) FontWeight.Bold else FontWeight.Medium,
                        color = if(active) c.primary else c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable fun EmptyPanel(icon: ImageVector, title: String, description: String, action: String? = null, onAction: () -> Unit = {}) {
    val c = MaterialTheme.colorScheme
    GlassPanel(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp)) {
        Box(Modifier.align(Alignment.CenterHorizontally).size(72.dp).clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(c.primary.copy(alpha=.25f), c.primary.copy(alpha=.08f))))
            .border(1.dp, c.outlineVariant, RoundedCornerShape(24.dp)), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(31.dp), tint = c.primary)
        }
        Spacer(Modifier.height(16.dp))
        Text(title, Modifier.align(Alignment.CenterHorizontally), style = MaterialTheme.typography.titleLarge,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Text(description, Modifier.fillMaxWidth().padding(top=8.dp), color=c.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        if(action != null) Button(onAction, Modifier.align(Alignment.CenterHorizontally).padding(top=16.dp)) { Text(action) }
    }
}
