package com.breno2840.velmora.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.breno2840.velmora.data.Achievement
import com.breno2840.velmora.data.ReadingTracker

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpressiveStatsScreen(
    totalTime: String,
    publications: Int,
    sessions: Int,
    pages: Int,
    achievements: List<Achievement>,
    onBack: () -> Unit
) {
    val unlocked = achievements.count { it.unlocked }
    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Sua jornada", fontWeight = FontWeight.SemiBold) },
            navigationIcon = { TextButton(onClick = onBack) { Text("‹", style = MaterialTheme.typography.headlineMedium) } }
        )
    }) { insets ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(insets),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("TEMPO TOTAL DE LEITURA", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(totalTime, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text("Seu tempo acumulado dentro das histórias.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ExpressiveMetric("PUBLICAÇÕES", publications.toString(), Modifier.weight(1f))
                    ExpressiveMetric("SESSÕES", sessions.toString(), Modifier.weight(1f))
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ExpressiveMetric("PÁGINAS", pages.toString(), Modifier.weight(1f))
                    ExpressiveMetric("CONQUISTAS", "$unlocked/${achievements.size}", Modifier.weight(1f))
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Conquistas", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                    Text("Pequenos marcos da sua jornada.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LinearProgressIndicator(
                        progress = { if (achievements.isEmpty()) 0f else unlocked.toFloat() / achievements.size },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    )
                    Text("$unlocked de ${achievements.size} desbloqueadas", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                }
            }
            items(achievements, key = { it.id }) { achievement ->
                AchievementCard(achievement)
            }
            item {
                Text(
                    "O tempo é contabilizado enquanto uma publicação está aberta no leitor.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun ExpressiveMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
            Text(value, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun AchievementCard(achievement: Achievement) {
    val timeAchievement = achievement.id in setOf("first_minute", "reading_hour", "marathon")
    val current = if (timeAchievement) ReadingTracker.formatDuration(achievement.current) else achievement.current.toString()
    val target = if (timeAchievement) ReadingTracker.formatDuration(achievement.target) else achievement.target.toString()
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (achievement.unlocked) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(achievement.symbol, style = MaterialTheme.typography.headlineMedium, color = if (achievement.unlocked) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.height(1.dp))
            Column(Modifier.weight(1f).padding(start = 14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(achievement.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(achievement.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LinearProgressIndicator(
                    progress = { achievement.fraction },
                    modifier = Modifier.fillMaxWidth().padding(top = 5.dp)
                )
                Text(
                    "$current de $target · ${if (achievement.unlocked) "Desbloqueada" else "Em progresso"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}
