package com.playeverythings.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.playeverythings.app.data.AppSettings
import com.playeverythings.app.data.OrientationMode
import com.playeverythings.app.data.PictureMode
import com.playeverythings.app.ui.theme.AccentPalette

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsSheet(
    settings: AppSettings,
    onUpdateSettings: (AppSettings) -> Unit,
    onClearResumeHistory: () -> Unit,
    onDismiss: () -> Unit
) {
    var cleared by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = "Options & Paramètres",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            item {
                SettingsSectionTitle("Apparence & Couleur")
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(AccentPalette.entries) { palette ->
                        val selected = palette == settings.palette
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable {
                                onUpdateSettings(settings.copy(palette = palette))
                            }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(palette.primary)
                                    .border(
                                        width = if (selected) 3.dp else 0.dp,
                                        color = if (selected) Color.White else Color.Transparent,
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = Color.Black
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = palette.label,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                SettingsSwitchRow(
                    title = "Afficher les dossiers par défaut",
                    subtitle = "Regrouper les vidéos et musiques par dossiers",
                    checked = settings.showFoldersFirst,
                    onCheckedChange = { onUpdateSettings(settings.copy(showFoldersFirst = it)) }
                )
            }

            item {
                SettingsSectionTitle("Orientation du lecteur vidéo")
                Text(
                    text = "Selon la vidéo adapte l’écran au format du fichier.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OrientationMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.defaultOrientation == mode,
                            onClick = { onUpdateSettings(settings.copy(defaultOrientation = mode)) },
                            label = { Text(mode.label) }
                        )
                    }
                }
            }

            item {
                SettingsSectionTitle("Format de l’image par défaut")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PictureMode.entries.forEach { mode ->
                        FilterChip(
                            selected = settings.defaultPictureMode == mode,
                            onClick = { onUpdateSettings(settings.copy(defaultPictureMode = mode)) },
                            label = { Text(mode.label) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                SettingsSectionTitle("Vitesse par défaut")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f, 3.0f).forEach { speed ->
                        FilterChip(
                            selected = settings.defaultPlaybackSpeed == speed,
                            onClick = { onUpdateSettings(settings.copy(defaultPlaybackSpeed = speed)) },
                            label = { Text("${speed}×") }
                        )
                    }
                }
            }

            item {
                SettingsSectionTitle("Décodeur & Streaming")
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = settings.defaultHardwareDecoder,
                        onClick = { onUpdateSettings(settings.copy(defaultHardwareDecoder = true)) },
                        label = { Text("Décodeur HW (Matériel)") }
                    )
                    FilterChip(
                        selected = !settings.defaultHardwareDecoder,
                        onClick = { onUpdateSettings(settings.copy(defaultHardwareDecoder = false)) },
                        label = { Text("Décodeur SW (Logiciel)") }
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Mémoire tampon Stream (Anti-coupure)",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        1000 to "Rapide (1s)",
                        1500 to "Normal (1.5s)",
                        3000 to "Élevé (3s)"
                    ).forEach { (ms, label) ->
                        FilterChip(
                            selected = settings.networkCachingMs == ms,
                            onClick = { onUpdateSettings(settings.copy(networkCachingMs = ms)) },
                            label = { Text(label) }
                        )
                    }
                }
            }

            item {
                SettingsSectionTitle("Lecture & Gestes tactiles")
                Spacer(modifier = Modifier.height(6.dp))
                SettingsSwitchRow(
                    title = "Reprendre la lecture",
                    subtitle = "Mémoriser la position de chaque vidéo",
                    checked = settings.resumePlayback,
                    onCheckedChange = { onUpdateSettings(settings.copy(resumePlayback = it)) }
                )
                SettingsSwitchRow(
                    title = "Lecture automatique suivante",
                    subtitle = "Enchaîner automatiquement les fichiers du dossier",
                    checked = settings.autoPlayNext,
                    onCheckedChange = { onUpdateSettings(settings.copy(autoPlayNext = it)) }
                )
                SettingsSwitchRow(
                    title = "Gestes glissement (Luminosité / Volume / Avance)",
                    subtitle = "Glisser verticalement ou horizontalement sur la vidéo",
                    checked = settings.gesturesEnabled,
                    onCheckedChange = { onUpdateSettings(settings.copy(gesturesEnabled = it)) }
                )
                SettingsSwitchRow(
                    title = "Double-tap pour avancer / reculer",
                    subtitle = "Appuyer deux fois à gauche ou à droite de l'écran",
                    checked = settings.doubleTapSeekEnabled,
                    onCheckedChange = { onUpdateSettings(settings.copy(doubleTapSeekEnabled = it)) }
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Durée du saut rapide",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5, 10, 15, 30).forEach { seconds ->
                        FilterChip(
                            selected = settings.seekStepSeconds == seconds,
                            onClick = { onUpdateSettings(settings.copy(seekStepSeconds = seconds)) },
                            label = { Text("${seconds}s") }
                        )
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = {
                        onClearResumeHistory()
                        cleared = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        if (cleared) {
                            "Positions de lecture effacées ✔"
                        } else {
                            "Réinitialiser les positions de reprise"
                        }
                    )
                }
                Spacer(modifier = Modifier.height(28.dp))
            }
        }
    }
}

@Composable
private fun SettingsSectionTitle(title: String) {
    Text(
        text = title,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
        style = MaterialTheme.typography.titleMedium
    )
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontWeight = FontWeight.Medium,
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = subtitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}
