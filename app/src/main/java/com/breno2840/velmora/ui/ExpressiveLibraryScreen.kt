package com.breno2840.velmora.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.breno2840.velmora.data.MangaLibraryStore
import com.breno2840.velmora.epub.EpubPublication
import java.io.File
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.absoluteValue
import com.breno2840.velmora.data.MangaItem

private enum class LibraryFilter(val title: String) {
    ALL("Todos"), READING("Lendo"), QUEUE("A ler"), FINISHED("Lidos"), FAVORITES("Favoritos")
}

private enum class LibrarySort(val title: String) {
    RECENT("Recentes"), TITLE("Título A–Z"), PROGRESS("Progresso")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpressiveLibraryScreen(
    books: List<MangaItem>,
    scanning: Boolean,
    importMessage: String?,
    onOpen: (MangaItem) -> Unit,
    onImport: () -> Unit,
    onRefresh: () -> Unit,
    onCheckUpdates: () -> Unit,
    onFavorite: (MangaItem) -> Unit,
    onReadState: (MangaItem) -> Unit,
    onDelete: (MangaItem) -> Unit,
    onDetails: (MangaItem) -> Unit,
    onStatistics: () -> Unit,
    onSettings: () -> Unit
) {
    var filter by rememberSaveable { mutableStateOf(LibraryFilter.ALL.name) }
    var sort by rememberSaveable { mutableStateOf(LibrarySort.RECENT.name) }
    var query by rememberSaveable { mutableStateOf("") }
    var searchVisible by rememberSaveable { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    var selectedBook by remember { mutableStateOf<MangaItem?>(null) }
    var deleteBook by remember { mutableStateOf<MangaItem?>(null) }

    val selectedFilter = LibraryFilter.valueOf(filter)
    val selectedSort = LibrarySort.valueOf(sort)
    val visibleBooks = books.asSequence()
        .filter { query.isBlank() || it.title.contains(query, ignoreCase = true) }
        .filter {
            when (selectedFilter) {
                LibraryFilter.ALL -> true
                LibraryFilter.READING -> it.hasProgress && !it.read
                LibraryFilter.QUEUE -> !it.hasProgress && !it.read
                LibraryFilter.FINISHED -> it.read
                LibraryFilter.FAVORITES -> it.favorite
            }
        }
        .let { sequence ->
            when (selectedSort) {
                LibrarySort.RECENT -> sequence.toList()
                LibrarySort.TITLE -> sequence.sortedBy { it.title.lowercase() }.toList()
                LibrarySort.PROGRESS -> sequence.sortedByDescending { progress(it) }.toList()
            }
        }

    Scaffold(
        contentWindowInsets = WindowInsets.navigationBars,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "VELMORA",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Serif,
                            letterSpacing = androidx.compose.ui.unit.TextUnit.Unspecified
                        )
                        Text(
                            "Sua biblioteca de histórias",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    FilledTonalIconButton(onClick = { searchVisible = !searchVisible }) {
                        Text(if (searchVisible) "×" else "⌕", style = MaterialTheme.typography.titleLarge)
                    }
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Text("⋮", style = MaterialTheme.typography.titleLarge)
                        }
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            DropdownMenuItem(text = { Text("Importar arquivo") }, onClick = {
                                menuExpanded = false; onImport()
                            })
                            DropdownMenuItem(text = { Text("Atualizar biblioteca") }, onClick = {
                                menuExpanded = false; onRefresh()
                            })
                            DropdownMenuItem(text = { Text("Verificar atualizações") }, onClick = {
                                menuExpanded = false; onCheckUpdates()
                            })
                            DropdownMenuItem(text = { Text("Ordenar: ${selectedSort.title}") }, onClick = {
                                menuExpanded = false
                                sort = when (selectedSort) {
                                    LibrarySort.RECENT -> LibrarySort.TITLE.name
                                    LibrarySort.TITLE -> LibrarySort.PROGRESS.name
                                    LibrarySort.PROGRESS -> LibrarySort.RECENT.name
                                }
                            })
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = true,
                    onClick = {},
                    icon = { Icon(painter = painterResource(com.breno2840.velmora.R.drawable.ic_nav_library), contentDescription = null) },
                    label = { Text("Biblioteca") }
                )
                NavigationBarItem(
                    selected = false,
                    onClick = onStatistics,
                    icon = { Icon(painter = painterResource(com.breno2840.velmora.R.drawable.ic_nav_statistics), contentDescription = null) },
                    label = { Text("Estatísticas") }
                )
                NavigationBarItem(
                    selected = false,
                    onClick = onSettings,
                    icon = { Icon(painter = painterResource(com.breno2840.velmora.R.drawable.ic_nav_settings), contentDescription = null) },
                    label = { Text("Ajustes") }
                )
            }
        }
    ) { insets ->
        Column(
            Modifier.fillMaxSize().padding(insets)
        ) {
            AnimatedVisibility(searchVisible) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp),
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    placeholder = { Text("Buscar por título") },
                    trailingIcon = {
                        IconButton(onClick = { query = ""; searchVisible = false }) { Text("×") }
                    }
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LibraryFilter.values().forEach { value ->
                    FilterChip(
                        selected = selectedFilter == value,
                        onClick = { filter = value.name },
                        label = { Text(value.title) }
                    )
                }
            }
            AnimatedVisibility(scanning || importMessage != null) {
                Surface(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (scanning) androidx.compose.material3.CircularProgressIndicator(
                            modifier = Modifier.size(18.dp), strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(importMessage ?: "Procurando publicações no dispositivo…", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            if (visibleBooks.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(32.dp),
                            modifier = Modifier.size(92.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("▤", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                            }
                        }
                        Spacer(Modifier.height(22.dp))
                        Text(
                            if (query.isNotBlank()) "Nada encontrado" else "Sua estante está esperando",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            if (query.isNotBlank()) "Tente outro título ou filtro." else "Suas publicações compatíveis aparecem aqui automaticamente.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(18.dp))
                        TextButton(onClick = onRefresh) { Text("Atualizar biblioteca") }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 100.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(visibleBooks, key = { it.id }) { book ->
                        ElevatedCard(
                            onClick = { onOpen(book) },
                            modifier = Modifier.fillMaxWidth().animateContentSize(),
                            colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BookPlaceholder(book)
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Text(book.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        if (book.contentType == "epub") "EPUB · Livro" else "Quadrinhos · CBR/CBZ",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (book.read) {
                                        Text("Concluído", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.tertiary)
                                    } else if (book.hasProgress) {
                                        LinearProgressIndicator(
                                            progress = { progress(book) / 100f },
                                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(8.dp))
                                        )
                                        Text(
                                            "${progress(book)}% · ${if (book.contentType == "epub") "Capítulo" else "Página"} ${book.lastPage + 1}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        Text("Ainda não iniciado", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Box {
                                    IconButton(onClick = { selectedBook = book }) {
                                        Text("⋮", style = MaterialTheme.typography.titleLarge)
                                    }
                                    DropdownMenu(expanded = selectedBook?.id == book.id, onDismissRequest = { selectedBook = null }) {
                                        DropdownMenuItem(text = { Text(if (book.favorite) "Remover favorito" else "Adicionar favorito") }, onClick = {
                                            selectedBook = null; onFavorite(book)
                                        })
                                        DropdownMenuItem(text = { Text(if (book.read) "Marcar como não lido" else "Marcar como lido") }, onClick = {
                                            selectedBook = null; onReadState(book)
                                        })
                                        DropdownMenuItem(text = { Text("Detalhes do arquivo") }, onClick = {
                                            selectedBook = null; onDetails(book)
                                        })
                                        DropdownMenuItem(text = { Text("Remover da biblioteca") }, onClick = {
                                            selectedBook = null; deleteBook = book
                                        })
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    deleteBook?.let { book ->
        AlertDialog(
            onDismissRequest = { deleteBook = null },
            title = { Text("Remover da biblioteca?") },
            text = { Text("Deseja remover \"${book.title}\" do Velmora?") },
            confirmButton = {
                TextButton(onClick = { deleteBook = null; onDelete(book) }) { Text("Remover") }
            },
            dismissButton = {
                TextButton(onClick = { deleteBook = null }) { Text("Cancelar") }
            }
        )
    }
}

@Composable
private fun BookPlaceholder(book: MangaItem) {
    val context = LocalContext.current
    val bitmap by produceState<Bitmap?>(initialValue = null, key1 = book.id) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                if (book.contentType == "epub") {
                    val publication = EpubPublication.open(File(book.contentPath))
                    val cover = publication.coverFile ?: return@runCatching null
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(cover.absolutePath, bounds)
                    var sample = 1
                    while (bounds.outWidth / sample > 420 || bounds.outHeight / sample > 620) sample *= 2
                    BitmapFactory.decodeFile(cover.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
                } else {
                    MangaLibraryStore.loadPageBitmap(context, book, 0, 360)
                }
            }.getOrNull()
        }
    }
    val tones = listOf(
        MaterialTheme.colorScheme.primaryContainer,
        MaterialTheme.colorScheme.secondaryContainer,
        MaterialTheme.colorScheme.tertiaryContainer
    )
    val tone = tones[book.id.hashCode().absoluteValue % tones.size]
    Surface(
        modifier = Modifier.size(width = 66.dp, height = 96.dp),
        color = tone,
        shape = RoundedCornerShape(topStart = 8.dp, topEnd = 16.dp, bottomEnd = 8.dp, bottomStart = 8.dp)
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap!!.asImageBitmap(),
                contentDescription = "Capa de ${book.title}",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Box(Modifier.padding(7.dp), contentAlignment = Alignment.Center) {
                Text(
                    book.title.take(30),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun progress(book: MangaItem): Int {
    if (book.read) return 100
    if (!book.hasProgress) return 0
    if (book.contentType == "epub" && book.progression != null) {
        return (book.progression * 100.0).toInt().coerceIn(0, 100)
    }
    val total = if (book.contentCount > 0) book.contentCount else book.pageFiles.size
    if (total <= 0) return 0
    return (((book.lastPage + 1) * 100f) / total).toInt().coerceIn(0, 100)
}
