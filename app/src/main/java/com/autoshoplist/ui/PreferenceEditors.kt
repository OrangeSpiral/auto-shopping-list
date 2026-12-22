package com.autoshoplist.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autoshoplist.R
import com.autoshoplist.data.Category
import com.autoshoplist.prefs.CategoryChoice
import com.autoshoplist.prefs.Preferences
import com.autoshoplist.ui.theme.BlueDark
import com.autoshoplist.ui.theme.BlueLight
import com.autoshoplist.ui.theme.Ink
import com.autoshoplist.ui.theme.Muted
import com.autoshoplist.ui.theme.QuietButton
import com.autoshoplist.ui.theme.Raspberry

/** One tile per category with Patinka / Galbūt / Slėpti. */
@Composable
fun CategoryChoices(prefs: Preferences, onChoice: (Category, CategoryChoice) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (category in Category.entries) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(BlueLight)
                    .padding(start = 8.dp, end = 8.dp, top = 10.dp, bottom = 8.dp),
            ) {
                Row(Modifier.padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(category.emoji, fontSize = 20.sp)
                    Spacer(Modifier.width(10.dp))
                    Text(category.label, color = BlueDark, fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.Bold)
                }
                SwitchRow(
                    options = listOf(
                        SwitchOption(CategoryChoice.LIKE, "Patinka", background = BlueDark, foreground = Color.White),
                        SwitchOption(CategoryChoice.NEUTRAL, "Galbūt", background = Color.White, foreground = Ink),
                        SwitchOption(CategoryChoice.HIDE, "Slėpti", background = Raspberry, foreground = Color.White),
                    ),
                    selected = prefs.choiceFor(category),
                    onSelect = { onChoice(category, it) },
                    track = Color.White.copy(alpha = 0.55f),
                    idleText = BlueDark,
                    fontSize = 14,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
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
    /** Colours of the words already added. */
    chip: Color,
    onChip: Color,
) {
    var text by rememberSaveable { mutableStateOf("") }
    val submit = {
        text.split(',').map { it.trim() }.filter { it.isNotEmpty() }.forEach(onAdd)
        text = ""
    }
    Column {
        Text(title, color = Ink, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextField(
                value = text,
                onValueChange = { text = it },
                placeholder = { Text(hint, fontSize = 15.sp, maxLines = 1) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                shape = RoundedCornerShape(16.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = QuietButton,
                    unfocusedContainerColor = QuietButton,
                    focusedPlaceholderColor = Muted,
                    unfocusedPlaceholderColor = Muted,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
                modifier = Modifier.weight(1f).semantics { contentDescription = title },
            )
            Spacer(Modifier.width(8.dp))
            val enabled = text.isNotBlank()
            Box(
                Modifier
                    .heightIn(min = 56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (enabled) Ink else QuietButton)
                    .clickable(enabled = enabled, role = Role.Button, onClick = submit)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("Pridėti", color = if (enabled) Color.White else Muted, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
        if (words.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 10.dp),
            ) {
                for (word in words) {
                    Row(
                        Modifier
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(chip)
                            .clickable(role = Role.Button, onClickLabel = "Pašalinti", onClick = { onRemove(word) })
                            .padding(start = 16.dp, end = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(word, color = onChip, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.width(8.dp))
                        Icon(painterResource(R.drawable.ic_close), contentDescription = "Pašalinti „$word“", tint = onChip, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

/** Both word lists, as shown in the settings and on the first start. */
@Composable
fun KeywordEditors(prefs: Preferences, viewModel: MainViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        KeywordEditor(
            title = "Visada rodyti akcijas su žodžiais",
            hint = "Pvz., pienas, kava",
            words = prefs.likeKeywords,
            onAdd = { viewModel.addKeyword(it, like = true) },
            onRemove = viewModel::removeKeyword,
            chip = BlueLight,
            onChip = BlueDark,
        )
        KeywordEditor(
            title = "Niekada nerodyti akcijų su žodžiais",
            hint = "Pvz., gėlės, alus",
            words = prefs.hideKeywords,
            onAdd = { viewModel.addKeyword(it, like = false) },
            onRemove = viewModel::removeKeyword,
            chip = BlueLight,
            onChip = BlueDark,
        )
    }
}
