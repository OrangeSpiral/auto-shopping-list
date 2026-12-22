package com.autoshoplist.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autoshoplist.data.Store
import com.autoshoplist.ui.theme.BlueDark
import com.autoshoplist.ui.theme.Ink
import com.autoshoplist.ui.theme.Lavender
import com.autoshoplist.ui.theme.Line
import com.autoshoplist.ui.theme.Muted
import com.autoshoplist.ui.theme.QuietButton
import com.autoshoplist.ui.theme.Raspberry

@Composable
fun SettingsScreen(state: UiState, viewModel: MainViewModel, onBack: () -> Unit) {
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(Color.White).navigationBarsPadding().imePadding()) {
        AppHeader(title = "Nustatymai", onBack = onBack)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PageHeading("Kategorijos")
            CategoryChoices(state.prefs) { c, choice -> viewModel.setCategoryChoice(c, choice) }

            PageHeading("Žodžiai", Modifier.padding(top = 12.dp))
            Panel { KeywordEditors(state.prefs, viewModel) }

            PageHeading("Atnaujinimas", Modifier.padding(top = 12.dp))
            Panel {
                for (store in Store.entries) {
                    val count = state.snapshot.deals.count { it.store == store }
                    Column {
                        Text(store.label, color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Body("${Format.deals(count)}, ${Format.updated(state.snapshot.updatedAt[store])}")
                    }
                }
                Body(
                    "IKI naujas akcijas skelbia pirmadieniais, MAXIMA – antradieniais. Programėlė abi parduotuves patikrina, " +
                        "kai ją atidarai. Fone ji neveikia ir pranešimų nesiunčia.",
                )
                PrimaryButton(
                    if (state.refreshing) "Ieškome naujų akcijų…" else "Tikrinti dabar",
                    { viewModel.refresh() },
                    Modifier.fillMaxWidth(),
                    background = Lavender,
                    foreground = Ink,
                )
            }

            PageHeading("Ko programėlė išmoko", Modifier.padding(top = 12.dp))
            Panel {
                val learned = state.prefs.learnedCategories.entries.sortedByDescending { it.value }
                if (learned.isEmpty()) {
                    Body("Dar nieko. Vertink prekes nykščiais aukštyn ir žemyn.")
                } else {
                    for ((category, value) in learned) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${category.emoji}  ${category.label}",
                                color = BlueDark,
                                fontSize = 14.sp,
                                lineHeight = 19.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f).padding(end = 12.dp),
                            )
                            Body((if (value > 0) "daugiau" else "mažiau") + " (${String.format(Format.lt, "%+.1f", value)})")
                        }
                    }
                    Body("Iš tavo pasirinkimų išmokta žodžių: ${state.prefs.learnedStems.size}")
                }
                PrimaryButton(
                    "Ištrinti, ko išmoko",
                    { confirmReset = true },
                    Modifier.fillMaxWidth(),
                    background = QuietButton,
                    foreground = Raspberry,
                )
            }

            Body(
                "Akcijos skaitomos iš viešų iki.lt ir maxima.lt puslapių. Viskas, ką pasirenki, lieka tik šiame telefone. " +
                    "AutoShopList nesusijusi su IKI ir MAXIMA.",
                Modifier.padding(top = 8.dp, bottom = 12.dp),
            )
        }
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            containerColor = Color.White,
            title = { Text("Ištrinti, ko programėlė išmoko?", fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.ExtraBold) },
            text = {
                Text(
                    "Programėlė pamirš, ko išmoko iš tavo nykščių, ir vėl siūlys prekes, kurios tau nepatiko. " +
                        "Kategorijos, žodžiai ir sąrašas liks.",
                    fontSize = 15.sp,
                    lineHeight = 22.sp,
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmReset = false; viewModel.resetLearning() }) {
                    Text("Ištrinti", color = Raspberry, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text("Atšaukti", color = Ink, fontWeight = FontWeight.Bold) }
            },
        )
    }
}

@Composable
fun PageHeading(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        color = Ink,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.ExtraBold,
        modifier = modifier.semantics { heading() },
    )
}

@Composable
private fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().border(1.dp, Line, RoundedCornerShape(20.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

@Composable
private fun Body(text: String, modifier: Modifier = Modifier) {
    Text(text, color = Muted, fontSize = 14.sp, lineHeight = 20.sp, modifier = modifier)
}
