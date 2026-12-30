package com.breno2840.velmora.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

@Composable
fun ExpressiveSplashScreen() {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(80)
        visible = true
    }
    val scale by animateFloatAsState(if (visible) 1f else 0.82f, animationSpec = tween(650), label = "logoScale")
    val alpha by animateFloatAsState(if (visible) 1f else 0f, animationSpec = tween(650), label = "logoAlpha")
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Surface(
                modifier = Modifier.size(112.dp).graphicsLayer { scaleX = scale; scaleY = scale; this.alpha = alpha },
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = MaterialTheme.shapes.extraLarge,
                shadowElevation = 3.dp
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("V", style = MaterialTheme.typography.displayLarge, color = MaterialTheme.colorScheme.onPrimaryContainer, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.height(24.dp))
            Text("V E L M O R A", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, letterSpacing = MaterialTheme.typography.headlineSmall.letterSpacing, modifier = Modifier.graphicsLayer { this.alpha = alpha })
            Spacer(Modifier.height(8.dp))
            Text("Suas histórias, no seu ritmo.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.graphicsLayer { this.alpha = alpha })
            Spacer(Modifier.height(34.dp))
            CircularProgressIndicator(modifier = Modifier.size(25.dp), strokeWidth = 2.dp)
        }
    }
}
