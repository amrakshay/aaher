package dev.amrakshay.aaher.ui.entries

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.amrakshay.aaher.data.EntryKind
import dev.amrakshay.aaher.data.PhotoStore
import dev.amrakshay.aaher.domain.AmountEntry
import dev.amrakshay.aaher.domain.displayNumber

/**
 * One envelope: its photo, its amount, optionally the giver's name.
 *
 * The amount gets the app's own keypad rather than the system keyboard — the
 * keys are large, always in the same place, and nothing but digits can reach a
 * money field. The name uses the ordinary keyboard, because it is text and it is
 * optional.
 */
@Composable
fun EntryDetailScreen(
    viewModel: EntryDetailViewModel,
    photos: PhotoStore,
    onRetake: (Long) -> Unit,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val entry = state.entry
    val prefix = state.function?.prefix ?: ""
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(state.deleted, state.saved) {
        if (state.deleted || state.saved) onBack()
    }

    Column(Modifier.fillMaxSize()) {

        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onBack) { Text("←", fontSize = 20.sp) }
            Text(
                if (entry != null) displayNumber(prefix, entry.serial) else "",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Box(Modifier.weight(1f))
            TextButton(onClick = { confirmDelete = true }) {
                Text("Delete", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
            }
        }

        Column(
            Modifier.weight(1f).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (entry != null) {
                Photo(
                    file = entry.photoPath?.let { photos.resolve(it) },
                    isCash = entry.kind == EntryKind.CASH,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { onRetake(entry.id) }) {
                        Text("⟳  Retake photo — keeps ${displayNumber(prefix, entry.serial)}")
                    }
                    if (state.needsCheck) {
                        TextButton(onClick = viewModel::onPhotoIsFine) {
                            Text("Photo is fine", color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                }

                AmountDisplay(digits = state.digits)

                OutlinedTextField(
                    value = state.name,
                    onValueChange = viewModel::onName,
                    label = { Text("Name (optional)") },
                    placeholder = { Text("Read it off the photo") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        Keypad(
            onDigit = viewModel::onDigit,
            onBackspace = viewModel::onBackspace,
            onClear = viewModel::onClear,
            onSave = viewModel::onSave,
        )
    }

    if (confirmDelete && entry != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete ${displayNumber(prefix, entry.serial)}?") },
            text = {
                Text(
                    "The row and its photo go for good, and the number is not given back " +
                        "or reused — there will simply be a gap in the series. If the " +
                        "envelope still exists with this number written on it, keep the " +
                        "entry instead.",
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; viewModel.onDelete() }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Keep it") }
            },
        )
    }
}

@Composable
private fun Photo(file: java.io.File?, isCash: Boolean, modifier: Modifier = Modifier) {
    val bitmap by rememberPhoto(file, targetPx = 1200)
    Box(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.07f)),
        contentAlignment = Alignment.Center,
    ) {
        val image = bitmap
        when {
            image != null -> Image(
                bitmap = image,
                contentDescription = "The envelope photo",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
            isCash -> Text(
                "₹  cash — no envelope",
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
            )
            else -> Text(
                "No photo for this entry.",
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
            )
        }
    }
}

@Composable
private fun AmountDisplay(digits: String) {
    Column {
        Text(
            "AMOUNT",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
        )
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                "₹ ",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f),
            )
            Text(
                AmountEntry.display(digits),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = if (digits.isEmpty()) {
                    MaterialTheme.colorScheme.onBackground.copy(alpha = 0.3f)
                } else {
                    MaterialTheme.colorScheme.onBackground
                },
            )
        }
    }
}

@Composable
private fun Keypad(
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onSave: () -> Unit,
) {
    val rows = listOf("123", "456", "789")
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.05f))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { ch -> Key(ch.toString(), Modifier.weight(1f)) { onDigit(ch) } }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Key("⌫", Modifier.weight(1f), onLongClick = onClear) { onBackspace() }
            Key("0", Modifier.weight(1f)) { onDigit('0') }
            Key(
                "Save",
                Modifier.weight(1f),
                container = MaterialTheme.colorScheme.primary,
                content = MaterialTheme.colorScheme.onPrimary,
                onClick = onSave,
            )
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun Key(
    label: String,
    modifier: Modifier = Modifier,
    container: Color = MaterialTheme.colorScheme.surface,
    content: Color = MaterialTheme.colorScheme.onSurface,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    Box(
        modifier
            .height(54.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(container)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = content,
        )
    }
}
