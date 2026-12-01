package com.sourabh.jarvistube.ui.visual

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sourabh.jarvistube.data.VisualMode

/** In You: Visual Study mode (only Visual Study and You in the bar) and the Visual Study lock. */
@Composable
fun VisualStudyCard() {
    var askLock by remember { mutableStateOf(false) }
    Card(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Lightbulb, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Visual Study mode", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        if (VisualMode.on) "On: only Visual Study and You are in the bar"
                        else "Hide every tab except Visual Study, to learn without distractions",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = VisualMode.on, onCheckedChange = { VisualMode.switch(it) }, enabled = !VisualMode.locked)
            }
            Spacer(Modifier.size(8.dp))
            // The tab itself: hidden from the bar unless you want it there.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.width(38.dp))
                Column(Modifier.weight(1f)) {
                    Text("Show Visual Study tab", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "In the bottom bar all the time (Visual Study mode always shows it)",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = VisualMode.tabShown, onCheckedChange = { VisualMode.showTab(it) })
            }
            Spacer(Modifier.size(12.dp))
            FilledTonalButton(onClick = { askLock = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Lock, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Lock Visual Study for a while")
            }
        }
    }
    if (askLock) LockDialog(onDismiss = { askLock = false })
}

@Composable
private fun LockDialog(onDismiss: () -> Unit) {
    // Total minutes: 1 minute up to 24 hours.
    var total by remember { mutableIntStateOf(30) }
    var sure by remember { mutableStateOf(false) }
    val max = VisualMode.MAX_HOURS * 60
    val until = remember(total) {
        java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT)
            .format(java.util.Date(com.sourabh.jarvistube.data.TrustedClock.now() + total * 60_000L))
    }
    val label = durationLabel(total)
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Lock, null) },
        title = { Text(if (sure) "Lock for $label?" else "Lock Visual Study") },
        text = {
            Column {
                if (!sure) {
                    Text("Only the Visual Study tab will open. Every other tab, You included, stays hidden until the time is up.")
                    Spacer(Modifier.size(12.dp))
                    // Quick choices.
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        listOf(15, 30, 60, 120).forEach { m ->
                            androidx.compose.material3.FilterChip(
                                selected = total == m, onClick = { total = m },
                                label = { Text(if (m < 60) "${m}m" else "${m / 60}h", maxLines = 1) }
                            )
                        }
                    }
                    Spacer(Modifier.size(8.dp))
                    // Hours and minutes, each with − and +.
                    Stepper("Hours", total / 60,
                        onMinus = { total = (total - 60).coerceAtLeast(1) },
                        onPlus = { total = (total + 60).coerceAtMost(max) },
                        minusOn = total > 60, plusOn = total + 60 <= max)
                    Stepper("Minutes", total % 60,
                        // 1-minute steps below 10 minutes, then 5.
                        onMinus = { total = (total - (if (total % 60 <= 10) 1 else 5)).coerceAtLeast(1) },
                        onPlus = { total = (total + (if (total % 60 < 10) 1 else 5)).coerceAtMost(max) },
                        minusOn = total > 1, plusOn = total < max)
                    Text(
                        "$label · until about $until", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                } else {
                    Text("You can't stop it or open any other tab until about $until. Restarting the phone or changing its clock won't end it early.")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (!sure) sure = true else { VisualMode.lockMinutes(total); onDismiss() }
            }) { Text(if (sure) "Lock now" else "Next") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

private fun durationLabel(min: Int): String = when {
    min < 60 -> "$min min"
    min % 60 == 0 -> "${min / 60} h"
    else -> "${min / 60} h ${min % 60} min"
}

@Composable
private fun Stepper(name: String, value: Int, onMinus: () -> Unit, onPlus: () -> Unit, minusOn: Boolean, plusOn: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        IconButton(onClick = onMinus, enabled = minusOn) { Text("−", style = MaterialTheme.typography.headlineSmall) }
        Text(
            "$value", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.width(48.dp)
        )
        IconButton(onClick = onPlus, enabled = plusOn) { Text("+", style = MaterialTheme.typography.headlineSmall) }
    }
}
