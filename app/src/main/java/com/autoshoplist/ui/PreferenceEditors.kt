package com.autoshoplist.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.autoshoplist.R
import com.autoshoplist.data.Category
import com.autoshoplist.prefs.CategoryChoice
import com.autoshoplist.prefs.Preferences

private val choiceLabels = listOf(CategoryChoice.LIKE to "Like", CategoryChoice.NEUTRAL to "Maybe", CategoryChoice.HIDE to "Hide")

/** One row per category with Like / Maybe / Hide. */
@Composable
fun CategoryChoices(prefs: Preferences, onChoice: (Category, CategoryChoice) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (category in Category.entries) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    "${category.emoji}  ${category.label}",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                SingleChoiceSegmentedButtonRow(Modifier.width(222.dp)) {
                    choiceLabels.forEachIndexed { index, (choice, label) ->
                        SegmentedButton(
                            selected = prefs.choiceFor(category) == choice,
                            onClick = { onChoice(category, choice) },
                            shape = SegmentedButtonDefaults.itemShape(index, choiceLabels.size),
                            colors = when (choice) {
                                CategoryChoice.LIKE -> SegmentedButtonDefaults.colors(
                                    activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                CategoryChoice.HIDE -> SegmentedButtonDefaults.colors(
                                    activeContainerColor = MaterialTheme.colorScheme.errorContainer,
                                    activeContentColor = MaterialTheme.colorScheme.onErrorContainer,
                                )
                                CategoryChoice.NEUTRAL -> SegmentedButtonDefaults.colors()
                            },
                            icon = {},
                        ) { Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1) }
                    }
                }
            }
        }
    }
}

/** Free-text words: "always show" (likes) or "never show" (hides). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KeywordEditor(
    title: String,
    hint: String,
    words: List<String>,
    onAdd: (String) -> Unit,
    onRemove: (String) -> Unit,
) {
    var text by rememberSaveable { mutableStateOf("") }
    val submit = {
        text.split(',').map { it.trim() }.filter { it.isNotEmpty() }.forEach(onAdd)
        text = ""
    }
    Column {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text(hint) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            TextButton(onClick = submit, enabled = text.isNotBlank()) { Text("Add") }
        }
        if (words.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
                for (word in words) {
                    InputChip(
                        selected = false,
                        onClick = { onRemove(word) },
                        label = { Text(word) },
                        trailingIcon = { Icon(painterResource(R.drawable.ic_close), contentDescription = "Remove $word", modifier = Modifier.size(16.dp)) },
                    )
                }
            }
        }
    }
}
