package com.walkman.neo.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.walkman.neo.ui.components.CassetteGlyph
import com.walkman.neo.ui.components.HardwareButton
import com.walkman.neo.ui.components.LcdText
import com.walkman.neo.ui.theme.OffWhite
import com.walkman.neo.ui.theme.PitchBlack
import com.walkman.neo.ui.theme.Steel

@Composable
fun PermissionScreen(onGrant: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(PitchBlack).systemBarsPadding().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CassetteGlyph(Modifier.size(140.dp))
        Spacer(Modifier.height(24.dp))
        Text("WALKMAN NEO", style = MaterialTheme.typography.displaySmall, color = OffWhite)
        Spacer(Modifier.height(8.dp))
        LcdText("OFFLINE MP3 PLAYER", size = 12.sp)
        Spacer(Modifier.height(24.dp))
        Text(
            "Allow access to audio files so Walkman Neo can find the MP3s on this phone. Nothing leaves your device.",
            color = Steel, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(28.dp))
        HardwareButton(onClick = onGrant, modifier = Modifier.width(240.dp).height(56.dp), active = true) { tint ->
            Text("GRANT ACCESS", style = MaterialTheme.typography.labelLarge, color = tint)
        }
    }
}
