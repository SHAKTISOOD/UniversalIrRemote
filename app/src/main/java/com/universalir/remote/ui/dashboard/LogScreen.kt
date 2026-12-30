package com.universalir.remote.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.universalir.remote.ir.IrLogEntry
import com.universalir.remote.ui.AppViewModelFactory
import com.universalir.remote.ui.components.BackTopBar

/** The last signals sent, or in Demo Mode, the ones that would have been. */
@Composable
fun LogScreen(onBack: () -> Unit, viewModel: DashboardViewModel = viewModel(factory = AppViewModelFactory)) {
    val log by viewModel.log.collectAsStateWithLifecycle()
    Scaffold(
        topBar = {
            BackTopBar("Signal log", onBack) {
                TextButton(onClick = viewModel::clearLog, enabled = log.isNotEmpty()) { Text("Clear") }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (log.isEmpty()) item {
                Text("Press any remote button to see its signal here.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(log, key = { it.id }) { LogCard(it) }
        }
    }
}

@Composable
private fun LogCard(entry: IrLogEntry) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(entry.label, style = MaterialTheme.typography.titleSmall)
        Text(
            "${entry.signal.frequency} Hz, ${entry.signal.pattern.size} timings, " +
                "${entry.signal.durationMicros / 1000} ms",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        entry.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        SelectionContainer {
            Text(
                entry.signal.pattern.joinToString(" "),
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                maxLines = 4
            )
        }
    }
}
