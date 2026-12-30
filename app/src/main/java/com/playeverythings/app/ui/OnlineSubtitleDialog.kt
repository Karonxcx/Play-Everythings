package com.playeverythings.app.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.playeverythings.app.data.SubtitleRepository
import com.playeverythings.app.data.SubtitleResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnlineSubtitleDialog(
    title: String,
    videoUri: Uri,
    onDismiss: () -> Unit,
    onLoaded: (File) -> Boolean
) {
    val context = LocalContext.current
    val repository = remember { SubtitleRepository(context.applicationContext) }
    val scope = rememberCoroutineScope()

    var query by remember(title) {
        mutableStateOf(
            title.substringBeforeLast('.')
                .replace('.', ' ')
                .replace('_', ' ')
        )
    }
    var language by remember { mutableStateOf("fr") }
    var apiKey by remember { mutableStateOf(repository.getApiKey()) }
    var showApiKey by remember { mutableStateOf(apiKey.isBlank()) }
    var results by remember { mutableStateOf<List<SubtitleResult>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val languages = remember {
        listOf(
            "fr" to "Français",
            "en" to "Anglais",
            "es" to "Espagnol",
            "ar" to "Arabe",
            "de" to "Allemand",
            "it" to "Italien"
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Fermer")
            }
        },
        title = { Text("Sous-titres en ligne") },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 430.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Column {
                        TextButton(onClick = { showApiKey = !showApiKey }) {
                            Text(
                                if (showApiKey) {
                                    "Masquer la clé API"
                                } else {
                                    "Configurer OpenSubtitles"
                                }
                            )
                        }
                        if (showApiKey) {
                            OutlinedTextField(
                                value = apiKey,
                                onValueChange = { apiKey = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Clé API OpenSubtitles") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true
                            )
                            TextButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(
                                                Intent.ACTION_VIEW,
                                                Uri.parse("https://www.opensubtitles.com/en/consumers")
                                            )
                                        )
                                    }
                                }
                            ) {
                                Text("Obtenir une clé API")
                            }
                            TextButton(
                                onClick = {
                                    repository.saveApiKey(apiKey)
                                    showApiKey = false
                                    errorMessage = null
                                },
                                enabled = apiKey.isNotBlank()
                            ) {
                                Text("Enregistrer la clé")
                            }
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Titre du film ou de la série") },
                        singleLine = true
                    )
                }

                item {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        languages.forEach { (code, label) ->
                            FilterChip(
                                selected = language == code,
                                onClick = { language = code },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                item {
                    Button(
                        onClick = {
                            repository.saveApiKey(apiKey)
                            loading = true
                            errorMessage = null
                            results = emptyList()
                            scope.launch {
                                try {
                                    val found = repository.searchOnline(
                                        query = query,
                                        language = language,
                                        apiKey = apiKey.trim(),
                                        videoUri = videoUri
                                    )
                                    results = found
                                    if (found.isEmpty()) {
                                        errorMessage = "Aucun résultat. Essayez un autre titre."
                                    }
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (e: Exception) {
                                    errorMessage = e.message ?: "Recherche impossible."
                                } finally {
                                    loading = false
                                }
                            }
                        },
                        enabled = !loading && query.isNotBlank() && apiKey.isNotBlank()
                    ) {
                        Text("Rechercher")
                    }
                }

                if (loading) {
                    item {
                        CircularProgressIndicator(modifier = Modifier.size(28.dp))
                    }
                }

                errorMessage?.let { err ->
                    item {
                        Text(
                            text = err,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                items(results, key = { it.fileId }) { result ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !loading) {
                                loading = true
                                errorMessage = null
                                scope.launch {
                                    try {
                                        val file = repository.downloadOnline(result, apiKey.trim())
                                        if (onLoaded(file)) {
                                            onDismiss()
                                        } else {
                                            errorMessage = "Le lecteur n’a pas pu charger ce fichier."
                                        }
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        errorMessage = e.message ?: "Téléchargement impossible."
                                    } finally {
                                        loading = false
                                    }
                                }
                            },
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = result.release.ifBlank { "Sous-titres" },
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = "${if (result.exactMatch) "Fichier correspondant · " else ""}${result.language} · ${result.downloads} téléchargements",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    )
}
