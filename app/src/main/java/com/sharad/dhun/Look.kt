package com.sharad.dhun

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage

private val Ink = Color(0xFF1B2359)
private val Marigold = Color(0xFFF2A900)
private val Rani = Color(0xFFC9285F)

private val Light = lightColorScheme(
    primary = Color(0xFF2A3A94), onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDC8A), onPrimaryContainer = Ink,
    secondary = Color(0xFF55608F), onSecondary = Color.White,
    secondaryContainer = Color(0xFFD9E0F6), onSecondaryContainer = Ink,
    tertiary = Rani, onTertiary = Color.White,
    background = Color(0xFFF1F4FA), onBackground = Ink,
    surface = Color(0xFFF1F4FA), onSurface = Ink,
    surfaceVariant = Color(0xFFDFE5F2), onSurfaceVariant = Color(0xFF515A80),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFFAFBFE), surfaceContainer = Color(0xFFE6EBF6),
    surfaceContainerHigh = Color(0xFFDFE5F2), surfaceContainerHighest = Color(0xFFD5DCED),
    outline = Color(0xFF7A83A6), outlineVariant = Color(0xFFC6CEE2),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFFFC23D), onPrimary = Color(0xFF2B1D00),
    primaryContainer = Color(0xFF38449B), onPrimaryContainer = Color(0xFFF3F4FF),
    secondary = Color(0xFFB4BEE8), onSecondary = Color(0xFF1B2359),
    secondaryContainer = Color(0xFF2E3878), onSecondaryContainer = Color(0xFFE4E8FF),
    tertiary = Color(0xFFFF86AE), onTertiary = Color(0xFF4A0A22),
    background = Color(0xFF10143A), onBackground = Color(0xFFEDEFFC),
    surface = Color(0xFF10143A), onSurface = Color(0xFFEDEFFC),
    surfaceVariant = Color(0xFF282F66), onSurfaceVariant = Color(0xFFB3BADB),
    surfaceContainerLowest = Color(0xFF0B0E2C), surfaceContainerLow = Color(0xFF161B48), surfaceContainer = Color(0xFF1A2052),
    surfaceContainerHigh = Color(0xFF222961), surfaceContainerHighest = Color(0xFF2B3370),
    outline = Color(0xFF7F88B5), outlineVariant = Color(0xFF353D78),
)

private val Anek = FontFamily(Font(R.font.anek_400, FontWeight.Normal), Font(R.font.anek_600, FontWeight.SemiBold), Font(R.font.anek_800, FontWeight.ExtraBold))
private val Cyber = FontFamily(Font(R.font.chakra_400, FontWeight.Normal), Font(R.font.chakra_600, FontWeight.SemiBold), Font(R.font.chakra_800, FontWeight.ExtraBold))
private val RoundType = FontFamily(Font(R.font.fredoka_400, FontWeight.Normal), Font(R.font.fredoka_600, FontWeight.SemiBold), Font(R.font.fredoka_800, FontWeight.ExtraBold))
private val Slab = FontFamily(Font(R.font.zilla_400, FontWeight.Normal), Font(R.font.zilla_600, FontWeight.SemiBold), Font(R.font.zilla_800, FontWeight.ExtraBold))

private fun typeOf(font: LookFont, k: Float): Typography {
    val f = when (font) { LookFont.Anek -> Anek; LookFont.Cyber -> Cyber; LookFont.Round -> RoundType; LookFont.Slab -> Slab; LookFont.Phone -> FontFamily.Default }
    // These faces are drawn wider or narrower than Anek, so they are evened out.
    val z = k * when (font) { LookFont.Cyber, LookFont.Round -> 0.93f; LookFont.Phone -> 0.94f; else -> 1f }
    fun t(size: Int, line: Int, w: FontWeight = FontWeight.Normal) = TextStyle(fontFamily = f, fontSize = (size * z).sp, lineHeight = (line * z).sp, fontWeight = w)
    return Typography(
        displaySmall = t(38, 40, FontWeight.ExtraBold), headlineMedium = t(29, 33, FontWeight.ExtraBold), headlineSmall = t(24, 28, FontWeight.ExtraBold),
        titleLarge = t(21, 26, FontWeight.SemiBold), titleMedium = t(17, 22, FontWeight.SemiBold), titleSmall = t(15, 20, FontWeight.SemiBold),
        bodyLarge = t(17, 23), bodyMedium = t(15, 20), bodySmall = t(13, 18),
        labelLarge = t(15, 20, FontWeight.SemiBold), labelMedium = t(13, 17, FontWeight.SemiBold), labelSmall = t(12, 16),
    )
}

private fun schemeOf(k: Look, dark: Boolean): ColorScheme {
    val base = if (dark) Dark else Light
    if (k.original) return base
    val t = tonesOf(k, dark)
    return base.copy(
        primary = Color(t.primary), onPrimary = Color(t.onPrimary), primaryContainer = Color(t.hero), onPrimaryContainer = Color(t.onHero),
        secondary = Color(t.secondary), onSecondary = Color(t.onSecondary), secondaryContainer = Color(t.quiet), onSecondaryContainer = Color(t.onQuiet),
        tertiary = Color(t.accent), onTertiary = Color(t.onAccent), background = Color(t.back), onBackground = Color(t.ink), surface = Color(t.back), onSurface = Color(t.ink),
        surfaceVariant = Color(t.high), onSurfaceVariant = Color(t.soft), surfaceTint = Color(t.primary),
        surfaceContainerLowest = Color(t.lowest), surfaceContainerLow = Color(t.low), surfaceContainer = Color(t.mid), surfaceContainerHigh = Color(t.high), surfaceContainerHighest = Color(t.highest),
        outline = Color(t.line), outlineVariant = Color(t.faint), inverseSurface = Color(t.ink), inverseOnSurface = Color(t.back), inversePrimary = Color(t.hero),
    )
}

/** Corners that follow the chosen look. */
fun soft(size: Dp): RoundedCornerShape = RoundedCornerShape(size * Shared.look.corner)

@Composable
fun DhunTheme(dark: Boolean, content: @Composable () -> Unit) {
    val k = Shared.look
    MaterialTheme(
        colorScheme = remember(k.original, k.main, k.accent, k.punch, k.black, dark) { schemeOf(k, dark) },
        typography = remember(k.font, k.size) { typeOf(k.font, k.size) },
        shapes = Shapes(extraSmall = soft(4.dp), small = soft(6.dp), medium = soft(10.dp), large = soft(16.dp), extraLarge = soft(24.dp)),
        content = content,
    )
}

/** Shape for a cover: 0 means it is part of a larger picture and stays square. */
private fun coverShape(corner: Dp): Shape = when {
    corner == 0.dp || Shared.look.cover == LookCover.Square -> RectangleShape
    Shared.look.cover == LookCover.Circle -> CircleShape
    else -> soft(corner)
}

// Sleeves for songs without a cover, in the flat colours of old cassette inlays.
private val sleeves = listOf(
    listOf(Color(0xFF2A3A94), Marigold, Color(0xFFF6F1E4)), listOf(Rani, Color(0xFFFFC9A8), Color(0xFF4A0E2B)),
    listOf(Color(0xFF0E7C7B), Color(0xFFF7D35B), Color(0xFF07403F)), listOf(Marigold, Rani, Color(0xFF6B1238)),
    listOf(Color(0xFF6A3FA0), Color(0xFF8FE0D0), Color(0xFF2B1650)), listOf(Color(0xFFDD5A2B), Color(0xFFFBE3B5), Color(0xFF5C1D0C)),
)

@Composable
fun Sleeve(seed: String, modifier: Modifier = Modifier) {
    val h = seed.hashCode() and 0x7fffffff
    val (base, a, b) = sleeves[h % sleeves.size]
    Canvas(modifier.background(base)) {
        val w = size.width
        clipRect {
            when ((h / 7) % 4) {
                0 -> { // rising sun
                    drawCircle(a, w * 0.42f, Offset(w / 2, w))
                    drawCircle(b, w * 0.24f, Offset(w / 2, w))
                }
                1 -> for (i in 0..3) drawRect(if (i % 2 == 0) a else b, Offset(0f, w * (0.34f + i * 0.13f)), Size(w, w * 0.075f))
                2 -> { // reels
                    drawRect(b, Offset(0f, w * 0.3f), Size(w, w * 0.4f))
                    for (x in listOf(0.29f, 0.71f)) { drawCircle(a, w * 0.14f, Offset(w * x, w / 2)); drawCircle(base, w * 0.055f, Offset(w * x, w / 2)) }
                }
                else -> {
                    drawCircle(a, w * 0.62f, Offset(w, 0f))
                    drawCircle(base, w * 0.44f, Offset(w, 0f))
                    drawCircle(b, w * 0.26f, Offset(w, 0f))
                }
            }
        }
    }
}

@Composable
fun Cover(song: Song?, modifier: Modifier = Modifier, corner: Dp = 6.dp) {
    Box(modifier.aspectRatio(1f).clip(coverShape(corner))) {
        Sleeve(song?.let { if (it.hasAlbum) it.album else it.title } ?: "dhun", Modifier.fillMaxSize())
        if (song != null) AsyncImage(song.art, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

@Composable
fun UrlCover(url: String, seed: String, modifier: Modifier = Modifier, corner: Dp = 6.dp) {
    Box(modifier.aspectRatio(1f).clip(coverShape(corner))) {
        Sleeve(seed, Modifier.fillMaxSize())
        if (url.isNotBlank()) AsyncImage(url, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}

/** Four covers together, or one if there are fewer than four different ones. */
@Composable
fun Collage(songs: List<Song>, modifier: Modifier = Modifier, corner: Dp = 8.dp) {
    val pick = songs.distinctBy { if (it.hasAlbum) it.album else it.path }.take(4)
    if (pick.size < 4) return Cover(songs.firstOrNull(), modifier, corner)
    Column(modifier.aspectRatio(1f).clip(coverShape(corner))) {
        for (r in 0..1) Row(Modifier.weight(1f)) { for (c in 0..1) Cover(pick[r * 2 + c], Modifier.weight(1f), 0.dp) }
    }
}

fun time(ms: Long): String {
    val s = ms.coerceAtLeast(0) / 1000
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}

fun span(minutes: Int): String = if (minutes < 60) "$minutes min" else "${minutes / 60} h ${minutes % 60} min"
fun count(n: Int, one: String, many: String = one + "s") = "$n ${if (n == 1) one else many}"

@Composable
fun IconBtn(icon: ImageVector, label: String, modifier: Modifier = Modifier, tint: Color = MaterialTheme.colorScheme.onSurface, enabled: Boolean = true, size: Dp = 24.dp, onClick: () -> Unit) {
    IconButton(onClick, modifier, enabled) { Icon(icon, label, Modifier.size(size), tint = if (enabled) tint else tint.copy(alpha = 0.35f)) }
}

@Composable
fun Heading(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 10.dp), style = MaterialTheme.typography.titleLarge)

@Composable
fun Empty(title: String, body: String, action: String? = null, onAction: () -> Unit = {}) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 56.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(6.dp))
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (action != null) { Spacer(Modifier.height(18.dp)); Button(onAction) { Text(action) } }
    }
}

@Composable
fun SongRow(
    song: Song,
    current: Boolean,
    modifier: Modifier = Modifier,
    selected: Boolean? = null,
    trailing: @Composable () -> Unit = {},
    note: String? = null,
    onLong: () -> Unit = {},
    onClick: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth()
            .background(if (selected == true) c.secondaryContainer else Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = onLong)
            .padding(start = 20.dp, end = 6.dp, top = 7.dp * Shared.look.space, bottom = 7.dp * Shared.look.space),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (selected != null) Icon(if (selected) Ic.Checked else Ic.Unchecked, if (selected) "Selected" else "Not selected", tint = if (selected) c.primary else c.outline)
        Cover(song, Modifier.size(50.dp * (0.6f + 0.4f * Shared.look.space)))
        Column(Modifier.weight(1f)) {
            Text(song.title, style = MaterialTheme.typography.titleMedium, color = if (current) c.tertiary else c.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(note ?: song.artist, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(time(song.durationMs), style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
        trailing()
    }
}
