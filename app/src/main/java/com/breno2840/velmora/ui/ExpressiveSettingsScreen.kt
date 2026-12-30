package com.breno2840.velmora.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ExpressiveSettingsScreen(
    dynamicColors: Boolean,
    bookAnimation: Boolean,
    fontSize: Int,
    pageAnimation: Boolean,
    keepScreenOn: Boolean,
    onDynamicColors: (Boolean) -> Unit,
    onBookAnimation: (Boolean) -> Unit,
    onFontSize: (Int) -> Unit,
    onPageAnimation: (Boolean) -> Unit,
    onKeepScreenOn: (Boolean) -> Unit,
    onStatistics: () -> Unit,
    onAbout: () -> Unit,
    onBack: () -> Unit
) {
    Scaffold(topBar = {
        TopAppBar(
            title = { Text("Configurações", fontWeight = FontWeight.SemiBold) },
            navigationIcon = { TextButton(onClick = onBack) { Text("‹", style = MaterialTheme.typography.headlineMedium) } }
        )
    }) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("Seu espaço de leitura", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                Text("Ajuste o Velmora ao seu ritmo.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            SettingsSection("APARÊNCIA") {
                SettingsSwitchRow(
                    "Cores dinâmicas",
                    "Usar a paleta do papel de parede do dispositivo.",
                    dynamicColors,
                    onDynamicColors
                )
            }
            SettingsSection("MOVIMENTO") {
                SettingsSwitchRow(
                    "Abertura dos livros",
                    "Animação suave ao abrir uma publicação.",
                    bookAnimation,
                    onBookAnimation
                )
            }
            SettingsSection("LEITURA PADRÃO") {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Tamanho da fonte EPUB", style = MaterialTheme.typography.titleMedium)
                    Text("$fontSize sp", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                    Slider(
                        value = fontSize.toFloat(),
                        onValueChange = { onFontSize(it.toInt().coerceIn(12, 32)) },
                        valueRange = 12f..32f,
                        steps = 19
                    )
                    HorizontalDivider()
                    SettingsSwitchRow("Animação de virar página", "Transição entre páginas de EPUB.", pageAnimation, onPageAnimation)
                    HorizontalDivider()
                    SettingsSwitchRow("Manter tela ligada", "Evitar que a tela apague durante a leitura.", keepScreenOn, onKeepScreenOn)
                }
            }
            SettingsSection("SUA JORNADA") {
                SettingsLinkRow("Estatísticas e conquistas", "Acompanhe seu tempo e progresso.", onStatistics)
            }
            SettingsSection("SOBRE") {
                SettingsLinkRow("Sobre o Velmora", "Créditos, bibliotecas e licenças.", onAbout)
            }
            Spacer(Modifier.height(12.dp))
            Text("VELMORA", modifier = Modifier.align(Alignment.CenterHorizontally), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
        ) { content() }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    detail: String,
    checked: Boolean,
    onChecked: (Boolean) -> Unit
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onChecked)
    }
}

@Composable
private fun SettingsLinkRow(title: String, detail: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp)) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
