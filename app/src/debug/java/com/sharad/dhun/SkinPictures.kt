package com.sharad.dhun

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Shows skins standing still, for judging them and for making the pictures in Settings. Only in the debug build.
 *   adb shell am start -n com.sharad.dhun/.SkinPictures --es skins Metal,HiFi --es back light --es title "A long one"
 * With "--ez tile true" it shows one picture for Settings, 320 by 180 dp, 64 dp from the top. ci/pictures.py turns those into res/drawable-nodpi/skin_*.webp.
 */
class SkinPictures : ComponentActivity() {
    private var ask by mutableStateOf<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ask = intent
        setContent { DhunTheme(true) { ask?.let { Page(it) } } }
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); ask = intent }

    @Composable
    private fun Page(i: Intent) {
        val beat = remember { Beat().also { it.pose() } }
        val song = Song("", i.getStringExtra("title") ?: "Song title", i.getStringExtra("artist") ?: "Artist", "")
        val playing = i.getBooleanExtra("playing", true)
        val still = i.getBooleanExtra("still", true)
        val facts = Facts("44.1", 320, 75, true, i.getBooleanExtra("hires", false), "MP3")
        val skins = (i.getStringExtra("skins") ?: "Metal").split(',').map { FloatShape.valueOf(it) }
        @Composable fun show(k: FloatShape) = SkinBody(k, Skin(song, playing, i.getFloatExtra("at", 0.4f), 96_000, 240_000, beat, facts, Modifier, false, {}, {}, {}, {}, {}, still = still))
        if (i.getBooleanExtra("tile", false)) Box(Modifier.padding(top = 64.dp).size(320.dp, 180.dp).clipToBounds().background(wall()), contentAlignment = Alignment.Center) { Box(Modifier.shrink(290.dp, 156.dp, 1.2f)) { show(skins[0]) } }
        else {
            val back = when (i.getStringExtra("back")) { "light" -> Modifier.background(Color.White); "dark" -> Modifier.background(Color(0xFF08090C)); else -> Modifier.background(wall()) }
            FlowRow(Modifier.fillMaxSize().then(back).systemBarsPadding().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) { skins.forEach { show(it) } }
        }
    }

    private fun wall() = Brush.linearGradient(listOf(Color(0xFF27496D), Color(0xFF6E6A9E), Color(0xFFC98A94)), Offset.Zero, Offset.Infinite)
}
