package com.autoshoplist.ui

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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.autoshoplist.R
import com.autoshoplist.data.Store

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(state: UiState, viewModel: MainViewModel, onBack: () -> Unit, onEnableNotifications: () -> Unit) {
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), contentDescription = "Back") }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Categories", style = MaterialTheme.typography.titleMedium)
            CategoryChoices(state.prefs) { c, choice -> viewModel.setCategoryChoice(c, choice) }
            HorizontalDivider()
            KeywordEditor(
                title = "Always show deals for…",
                hint = "e.g. pienas, kava",
                words = state.prefs.likeKeywords,
                onAdd = { viewModel.addKeyword(it, like = true) },
                onRemove = viewModel::removeKeyword,
            )
            KeywordEditor(
                title = "Never show deals for…",
                hint = "e.g. gėlės",
                words = state.prefs.hideKeywords,
                onAdd = { viewModel.addKeyword(it, like = false) },
                onRemove = viewModel::removeKeyword,
            )
            HorizontalDivider()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Notify me about new deals", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "IKI updates on Mondays, MAXIMA on Tuesdays. The app checks a few times a day.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = state.prefs.notificationsEnabled,
                    onCheckedChange = {
                        viewModel.setNotifications(it)
                        if (it) onEnableNotifications()
                    },
                )
            }
            HorizontalDivider()
            Text("What the app has learned", style = MaterialTheme.typography.titleSmall)
            val learned = state.prefs.learnedCategories.entries.sortedByDescending { it.value }
            Text(
                if (learned.isEmpty()) "Nothing yet. Use 👍 and 👎 on deals."
                else learned.joinToString("\n") { (c, v) -> "${c.emoji} ${c.label}: ${if (v > 0) "more" else "less"} (${"%+.1f".format(v)})" } +
                    "\n${state.prefs.learnedStems.size} words learned from your choices",
                style = MaterialTheme.typography.bodySmall,
            )
            OutlinedButton(onClick = { confirmReset = true }) { Text("Reset learning") }
            HorizontalDivider()
            Text("Data", style = MaterialTheme.typography.titleSmall)
            for (store in Store.entries) {
                val count = state.snapshot.deals.count { it.store == store }
                Text(
                    "${store.label}: $count deals, updated ${Format.updated(state.snapshot.updatedAt[store])}",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Text(
                "Deals are read from the public offer pages on iki.lt and maxima.lt. Everything you choose stays on this phone. " +
                    "AutoShopList is not affiliated with IKI or MAXIMA.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))
        }
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset learning?") },
            text = { Text("Forget what was learned from 👍 and 👎 and show hidden deals again. Your categories, keywords and My list stay.") },
            confirmButton = {
                TextButton(onClick = { confirmReset = false; viewModel.resetLearning() }) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } },
        )
    }
}
