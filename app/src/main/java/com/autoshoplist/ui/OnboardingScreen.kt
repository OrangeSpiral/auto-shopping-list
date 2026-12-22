package com.autoshoplist.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autoshoplist.ui.theme.Muted

@Composable
fun OnboardingScreen(state: UiState, viewModel: MainViewModel, onDone: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Color.White).navigationBarsPadding().imePadding()) {
        AppHeader(title = "Sveiki!", subtitle = "Čia AutoShopList, tavo akcijų sąrašas")
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 18.dp),
        ) {
            Text(
                "Kiekvieną savaitę programėlė surenka visas IKI ir MAXIMA akcijas ir palieka tik tas, kurios tau rūpi. " +
                    "Pradžiai pasakyk, kas tau patinka. Vėliau ji mokysis iš tavo nykščių aukštyn ir žemyn.",
                color = Muted,
                fontSize = 15.sp,
                lineHeight = 22.sp,
            )
            Spacer(Modifier.height(20.dp))
            PageHeading("Ką dažniausiai perki?")
            Spacer(Modifier.height(10.dp))
            CategoryChoices(state.prefs) { c, choice -> viewModel.setCategoryChoice(c, choice) }
            Spacer(Modifier.height(24.dp))
            KeywordEditors(state.prefs, viewModel)
            Spacer(Modifier.height(28.dp))
            PrimaryButton("Rodyti mano akcijas", onDone, Modifier.fillMaxWidth())
            Text(
                "Viską galėsi pakeisti nustatymuose.",
                color = Muted,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            )
        }
    }
}
