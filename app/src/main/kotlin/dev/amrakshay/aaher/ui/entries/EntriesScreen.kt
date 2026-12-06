package dev.amrakshay.aaher.ui.entries

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.amrakshay.aaher.data.EntryEntity
import dev.amrakshay.aaher.data.EntryKind
import dev.amrakshay.aaher.data.PhotoStore
import dev.amrakshay.aaher.domain.EntryFilter
import dev.amrakshay.aaher.domain.EntryFilters
import dev.amrakshay.aaher.domain.Money
import dev.amrakshay.aaher.domain.displayNumber

/**
 * The calm screen: the list of what was collected, and where amounts are typed.
 *
 * Used after the function, not during it — nothing here is on the capture
 * loop's critical path, so it can afford thumbnails and a scrolling list.
 */
@Composable
fun EntriesScreen(
    viewModel: EntriesViewModel,
    photos: PhotoStore,
    onOpenEntry: (Long) -> Unit,
    onCapture: () -> Unit,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val prefix = state.function?.prefix ?: ""

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onCapture,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ) { Text("⬤  Capture", fontWeight = FontWeight.SemiBold) }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {

            Row(
                Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onBack) { Text("←", fontSize = 20.sp) }
                Text(
                    state.function?.name ?: "",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }

            TotalBar(
                totalPaise = state.totalPaise,
                entryCount = state.counts.all,
                pendingCount = state.pendingCount,
            )

            Filters(
                state = state,
                onFilter = viewModel::onFilter,
            )

            if (state.visible.isEmpty()) {
                Box(
                    Modifier.fillMaxSize().padding(32.dp),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Text(
                        emptyMessage(state.filter, state.counts.all),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 96.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(state.visible, key = { it.id }) { entry ->
                        EntryRow(entry, prefix, photos) { onOpenEntry(entry.id) }
                    }
                }
            }
        }
    }
}

private fun emptyMessage(filter: EntryFilter, total: Int): String = when {
    total == 0 -> "Nothing captured yet.\n\nTap Capture and photograph the first envelope."
    filter == EntryFilter.PENDING -> "Every amount is filled in."
    filter == EntryFilter.CASH -> "No loose cash in this function."
    filter == EntryFilter.CHECK_PHOTOS -> "No photos need a second look."
    else -> "Nothing here."
}

@Composable
private fun TotalBar(totalPaise: Long, entryCount: Int, pendingCount: Int) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "TOTAL SO FAR",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                )
                Text(
                    Money.format(totalPaise),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
                if (pendingCount > 0) {
                    // Said out loud, because a total that looks complete and is
                    // not is the one number here that can mislead.
                    Text(
                        "$pendingCount not opened yet, not counted above",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    entryCount.toString(),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    "entries",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                )
            }
        }
    }
}

@Composable
private fun Filters(state: EntriesUiState, onFilter: (EntryFilter) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Chip("All ${state.counts.all}", state.filter == EntryFilter.ALL) {
            onFilter(EntryFilter.ALL)
        }
        if (state.counts.pending > 0) {
            Chip("Pending ${state.counts.pending}", state.filter == EntryFilter.PENDING) {
                onFilter(EntryFilter.PENDING)
            }
        }
        if (state.counts.cash > 0) {
            Chip("Cash ${state.counts.cash}", state.filter == EntryFilter.CASH) {
                onFilter(EntryFilter.CASH)
            }
        }
        if (state.counts.checkPhotos > 0) {
            Chip(
                "Check photos ${state.counts.checkPhotos}",
                state.filter == EntryFilter.CHECK_PHOTOS,
                warn = true,
            ) { onFilter(EntryFilter.CHECK_PHOTOS) }
        }
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, warn: Boolean = false, onClick: () -> Unit) {
    val accent = if (warn) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
    Text(
        label,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        color = if (selected) MaterialTheme.colorScheme.onPrimary else accent,
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(if (selected) accent else Color.Transparent)
            .border(1.dp, accent, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .defaultMinSize(minHeight = 48.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    )
}

@Composable
private fun EntryRow(
    entry: EntryEntity,
    prefix: String,
    photos: PhotoStore,
    onClick: () -> Unit,
) {
    val needsCheck = EntryFilters.needsCheck(entry)
    val file = entry.photoPath?.let { photos.resolve(it) }
    val bitmap by rememberPhoto(file, targetPx = 120)

    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = if (needsCheck) {
            androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
        } else {
            null
        },
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(10.dp).fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
                contentAlignment = Alignment.Center,
            ) {
                val image = bitmap
                when {
                    image != null -> Image(
                        bitmap = image,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    entry.kind == EntryKind.CASH -> Text(
                        "₹",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    else -> Text(
                        "—",
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                    )
                }
            }

            Column(Modifier.weight(1f)) {
                Text(
                    displayNumber(prefix, entry.serial),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    subtitle(entry, needsCheck),
                    fontSize = 13.sp,
                    color = if (needsCheck) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    },
                )
            }

            if (entry.amountPaise != null) {
                Text(
                    Money.format(entry.amountPaise),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            } else {
                Text(
                    "Add amount",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

/**
 * The flag is a prefix, not a replacement: a row that says only "check this
 * photo" has thrown away the name, which is the thing you were scanning the
 * list for. The warning marks the row; it does not take it over.
 */
private fun subtitle(entry: EntryEntity, needsCheck: Boolean): String {
    val body = when {
        !entry.giverName.isNullOrBlank() -> entry.giverName
        entry.kind == EntryKind.CASH -> "cash — no envelope"
        else -> "name not added"
    }
    return if (needsCheck) "⚠  $body" else body
}
