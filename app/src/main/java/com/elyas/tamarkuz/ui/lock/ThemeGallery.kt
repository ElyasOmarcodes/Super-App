package com.elyas.tamarkuz.ui.lock

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Small live pictures of every lock design, three to a row. */
@Composable
fun ThemeGallery(
    selected: LockTheme,
    photoVersion: Long,
    textColor: Color,
    onPick: (LockTheme) -> Unit,
    onPhoto: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Ten moving backdrops at once would only heat the phone.
    CompositionLocalProvider(LocalBackdropMotion provides false) {
        Column(modifier.widthIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            LockTheme.entries.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { theme ->
                        Tile(theme, theme == selected, photoVersion, textColor, Modifier.weight(1f)) {
                            if (theme == LockTheme.PHOTO) onPhoto() else onPick(theme)
                        }
                    }
                    repeat(3 - row.size) { Box(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun Tile(theme: LockTheme, selected: Boolean, photoVersion: Long, textColor: Color, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(modifier.clip(shape).clickable(onClick = onClick), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(0.58f).clip(shape)
                .border(if (selected) 3.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else textColor.copy(alpha = 0.18f), shape)
        ) {
            LockBackdrop(theme, photoVersion, Modifier.fillMaxSize()) {
                if (theme == LockTheme.ONEUI) MiniWindow()
                else Column(Modifier.fillMaxSize().padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.SpaceEvenly) {
                    when {
                        theme == LockTheme.PHOTO && photoVersion == 0L ->
                            Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, tint = Color.White, modifier = Modifier.size(34.dp))
                        theme.header == HeaderStyle.ICON ->
                            Icon(Icons.Rounded.SelfImprovement, contentDescription = null, tint = theme.accent, modifier = Modifier.size(26.dp))
                        theme.header == HeaderStyle.STACKED_CLOCK -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("10", color = theme.accent, fontSize = 20.sp, lineHeight = 20.sp, fontWeight = FontWeight.ExtraBold)
                            Text("09", color = theme.ink, fontSize = 20.sp, lineHeight = 20.sp, fontWeight = FontWeight.ExtraBold)
                        }
                        else -> Text("10:09", color = theme.ink, fontSize = 20.sp, fontWeight = if (theme.header == HeaderStyle.THIN_CLOCK) FontWeight.Normal else FontWeight.Bold)
                    }
                    MiniKeys(theme)
                }
            }
            if (selected) {
                Icon(
                    Icons.Rounded.CheckCircle, contentDescription = "ټاکل شوی", tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.align(Alignment.TopStart).padding(7.dp).size(22.dp).clip(CircleShape).background(Color.White),
                )
            }
        }
        Text(theme.title, style = MaterialTheme.typography.labelLarge, color = textColor, modifier = Modifier.padding(top = 5.dp), maxLines = 1)
    }
}

/** The One UI window, small. */
@Composable
private fun MiniWindow() {
    Column(Modifier.fillMaxSize().padding(horizontal = 5.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.weight(0.62f))
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xF5EDE4E4)).padding(vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(Modifier.size(11.dp).clip(RoundedCornerShape(3.dp)).background(Color(0xFF7F52FF)))
            Box(Modifier.size(46.dp, 4.dp).clip(CircleShape).background(Color(0xFF26262B)))
            Box(Modifier.size(34.dp, 3.dp).clip(CircleShape).background(Color(0x8826262B)))
        }
        Box(Modifier.padding(top = 9.dp).size(24.dp).clip(CircleShape).background(Color(0xF2E4E2E6)), contentAlignment = Alignment.Center) {
            RidgeIcon(14.dp, Color.Black)
        }
        Box(Modifier.weight(0.38f))
    }
}

@Composable
private fun MiniKeys(theme: LockTheme) {
    val shape = if (theme.keys == KeyStyle.TILE) CutCornerShape(29) else CircleShape
    val fill = when (theme.keys) {
        KeyStyle.PLAIN -> theme.ink.copy(alpha = 0.10f)
        KeyStyle.TONAL -> theme.accent.copy(alpha = 0.22f)
        KeyStyle.OUTLINE, KeyStyle.INK -> Color.Transparent
        KeyStyle.TILE -> Color(0xFF0B5259)
        else -> theme.ink.copy(alpha = 0.24f)
    }
    val rim = when (theme.keys) {
        KeyStyle.OUTLINE, KeyStyle.TILE -> theme.accent.copy(alpha = 0.7f)
        KeyStyle.INK -> theme.ink.copy(alpha = 0.5f)
        else -> Color.Transparent
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(3) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(3) { Box(Modifier.size(15.dp).clip(shape).background(fill).border(0.8.dp, rim, shape)) }
            }
        }
    }
}
