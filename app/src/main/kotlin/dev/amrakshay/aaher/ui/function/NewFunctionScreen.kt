package dev.amrakshay.aaher.ui.function

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** The usual Maharashtrian wedding functions, with the letter that goes on the envelope. */
private val PRESETS = listOf(
    "Haldi" to "H",
    "Mehendi" to "M",
    "Engagement" to "E",
    "Wedding" to "W",
    "Reception" to "R",
)

private val LONG_DATE = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy")

@Composable
fun NewFunctionScreen(
    onCreate: (name: String, prefix: String, dateEpochDay: Long) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var prefix by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(LocalDate.now()) }

    val valid = name.isNotBlank() && dev.amrakshay.aaher.domain.isValidPrefix(prefix)

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text(
            "New function",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Label("FUNCTION")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PRESETS.forEach { (presetName, presetPrefix) ->
                    FilterChip(
                        selected = name == presetName,
                        onClick = { name = presetName; prefix = presetPrefix },
                        label = { Text(presetName) },
                    )
                }
            }
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Name") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Label("DATE")
            // A full date picker is more screen than this needs: a function is
            // created on or near its own day, so today and a day either side
            // covers nearly every case.
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(-1L, 0L, 1L).forEach { offset ->
                    val d = LocalDate.now().plusDays(offset)
                    FilterChip(
                        selected = date == d,
                        onClick = { date = d },
                        label = {
                            Text(
                                when (offset) {
                                    -1L -> "Yesterday"
                                    0L -> "Today"
                                    else -> "Tomorrow"
                                },
                            )
                        },
                    )
                }
            }
            Text(
                date.format(LONG_DATE),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Label("ENVELOPE PREFIX")
            OutlinedTextField(
                value = prefix,
                onValueChange = { if (it.length <= 2) prefix = it.uppercase() },
                label = { Text("1–2 letters or digits") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            // Spelled out rather than implied: this is what someone will be
            // writing on a few hundred envelopes, and getting it wrong is only
            // discoverable afterwards.
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
                ),
            ) {
                Text(
                    if (dev.amrakshay.aaher.domain.isValidPrefix(prefix)) {
                        "Envelopes will be numbered $prefix-1, $prefix-2, $prefix-3 …\n" +
                            "Write exactly what the screen shows on each envelope."
                    } else {
                        "Pick a prefix — one or two letters or digits. It goes on every " +
                            "envelope of this function."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(12.dp),
                )
            }
        }

        Button(
            onClick = { onCreate(name, prefix, date.toEpochDay()) },
            enabled = valid,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Start capturing  →", fontWeight = FontWeight.SemiBold) }
    }
}

@Composable
private fun Label(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
    )
}
