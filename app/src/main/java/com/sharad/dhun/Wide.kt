package com.sharad.dhun

import android.content.res.Configuration
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp

/* How Dhun fits different screens. Everything goes by the space there is, so split screen and desktop windows work too. */

/** A list that uses two or more columns when there is room, and one on a phone held upright. */
@Composable
fun Wide(padding: PaddingValues, content: LazyGridScope.() -> Unit) = LazyVerticalGrid(GridCells.Adaptive(390.dp), Modifier.fillMaxSize(), contentPadding = padding, content = content)

/** An item right across the list. */
fun LazyGridScope.full(content: @Composable () -> Unit) = item(span = { GridItemSpan(maxLineSpan) }) { content() }

/** True on a phone held sideways, where height is precious. */
@Composable
fun isShort(): Boolean = LocalConfiguration.current.let { it.screenHeightDp < 480 && it.orientation == Configuration.ORIENTATION_LANDSCAPE }
