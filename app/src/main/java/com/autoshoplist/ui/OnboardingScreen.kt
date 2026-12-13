package com.autoshoplist.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun OnboardingScreen(state: UiState, viewModel: MainViewModel, onDone: () -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
        ) {
            Text("Welcome to AutoShopList", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(
                "Every week the app collects all IKI and MAXIMA deals and keeps only the ones that matter to you. " +
                    "Tell it what you like to get started. It keeps learning from your 👍 and 👎.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(20.dp))
            Text("What do you buy?", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            CategoryChoices(state.prefs) { c, choice -> viewModel.setCategoryChoice(c, choice) }
            Spacer(Modifier.height(20.dp))
            KeywordEditor(
                title = "Always show deals for…",
                hint = "e.g. pienas, kava, Nivea",
                words = state.prefs.likeKeywords,
                onAdd = { viewModel.addKeyword(it, like = true) },
                onRemove = viewModel::removeKeyword,
            )
            Spacer(Modifier.height(16.dp))
            KeywordEditor(
                title = "Never show deals for…",
                hint = "e.g. gėlės, alus",
                words = state.prefs.hideKeywords,
                onAdd = { viewModel.addKeyword(it, like = false) },
                onRemove = viewModel::removeKeyword,
            )
            Spacer(Modifier.height(24.dp))
            Button(onClick = onDone, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text("Show my deals")
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "You can change all of this later in Settings.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
