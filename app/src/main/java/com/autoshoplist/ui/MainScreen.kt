package com.autoshoplist.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.autoshoplist.R
import com.autoshoplist.data.Category
import com.autoshoplist.data.Deal
import com.autoshoplist.data.PriceCheck
import com.autoshoplist.data.Store
import com.autoshoplist.prefs.CategoryChoice
import com.autoshoplist.prefs.Preferences
import com.autoshoplist.prefs.ScoredDeal
import com.autoshoplist.ui.theme.BlueDark
import com.autoshoplist.ui.theme.Ink
import com.autoshoplist.ui.theme.InkButton
import com.autoshoplist.ui.theme.InkRaised
import com.autoshoplist.ui.theme.Lavender
import com.autoshoplist.ui.theme.Line
import com.autoshoplist.ui.theme.Muted
import com.autoshoplist.ui.theme.MutedNav
import com.autoshoplist.ui.theme.OnInkMuted
import com.autoshoplist.ui.theme.OnInkSoft
import com.autoshoplist.ui.theme.storeColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class DealTab(val title: String, @param:DrawableRes val icon: Int) {
    FOR_YOU("Tau", R.drawable.ic_star),
    ALL("Visos", R.drawable.ic_grid),
    TO_RATE("Įvertinti", R.drawable.ic_thumb_up),
    MY_LIST("Sąrašas", R.drawable.ic_list),
}

private val PagePadding = 14.dp
private val CardGap = 12.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(state: UiState, viewModel: MainViewModel, onOpenSettings: () -> Unit) {
    var tabIndex by rememberSaveable { mutableIntStateOf(0) }
    val tab = DealTab.entries[tabIndex]
    val snackbar = remember { SnackbarHostState() }
    // Each tab remembers how far it was scrolled.
    val gridStates = DealTab.entries.map { rememberLazyGridState() }
    var focusSearch by remember { mutableStateOf(false) }

    // New search results start at the top; otherwise the grid stays at the category it was showing before.
    var shownQuery by rememberSaveable { mutableStateOf(state.query) }
    LaunchedEffect(state.query) {
        if (state.query != shownQuery) {
            shownQuery = state.query
            gridStates[DealTab.ALL.ordinal].requestScrollToItem(0)
        }
    }

    // Multi-select in "Įvertinti": long press a deal, tap more, then rate them all from the bottom bar.
    var selectedIds by rememberSaveable { mutableStateOf(emptySet<String>()) }
    val selectedDeals = if (tab == DealTab.TO_RATE) state.lists.toRate.filter { it.deal.id in selectedIds }.map { it.deal } else emptyList()
    val selecting = selectedDeals.isNotEmpty()
    val toggleSelected: (String) -> Unit = { id -> selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id }
    BackHandler(enabled = selecting) { selectedIds = emptySet() }

    // The product whose price page is open.
    var openDealId by rememberSaveable { mutableStateOf<String?>(null) }
    val openPrices: (Deal) -> Unit = { openDealId = it.id }

    val openTab: (DealTab) -> Unit = {
        tabIndex = it.ordinal
        selectedIds = emptySet()
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            val result = snackbar.showSnackbar(
                message.text,
                actionLabel = if (message.undo != null) "Atšaukti" else null,
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) message.undo?.invoke()
        }
    }

    Box(Modifier.fillMaxSize().background(Color.White)) {
        Column(Modifier.fillMaxSize()) {
            AppHeader(
                title = tab.title,
                subtitle = subtitle(tab, state),
                actions = {
                    if (tab != DealTab.ALL) {
                        IconAction(R.drawable.ic_search, "Ieškoti", onClick = {
                            openTab(DealTab.ALL)
                            focusSearch = true
                        })
                    }
                    IconAction(R.drawable.ic_tune, "Nustatymai", onOpenSettings)
                },
            ) {
                if (tab == DealTab.ALL) {
                    SearchField(state.query, viewModel::setQuery, focusNow = focusSearch, onFocused = { focusSearch = false })
                }
                StoreSwitch(state.storeFilter, viewModel::setStoreFilter)
            }
            AnimatedVisibility(visible = state.refreshing && state.snapshot.deals.isNotEmpty()) {
                CheckingBanner()
            }
            Box(Modifier.weight(1f)) {
                PullToRefreshBox(
                    // The "checking" banner shows progress, so the pull indicator just springs back.
                    isRefreshing = false,
                    onRefresh = { viewModel.refresh() },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    when {
                        // The user's own items are there even without any deals.
                        state.loaded && tab == DealTab.MY_LIST -> MyListPage(state, viewModel, gridStates[tabIndex], openPrices)
                        !state.loaded || (state.snapshot.deals.isEmpty() && state.refreshing) -> CheckingPage()
                        state.snapshot.deals.isEmpty() -> EmptyState(
                            R.drawable.ic_refresh,
                            "Akcijų dar nėra",
                            "Patikrink interneto ryšį ir pabandyk dar kartą.",
                            action = "Bandyti dar kartą" to { viewModel.refresh() },
                        )
                        else -> DealGrid(
                            tab, state, viewModel, onOpenSettings, gridStates[tabIndex], openPrices,
                            selection = Selection(
                                active = selecting,
                                ids = selectedIds,
                                toggle = toggleSelected,
                                setGroup = { ids, on -> selectedIds = if (on) selectedIds + ids else selectedIds - ids.toSet() },
                            ),
                        )
                    }
                }
                SnackbarHost(
                    snackbar,
                    Modifier.align(Alignment.BottomCenter).padding(bottom = if (selecting) SelectionBarSpace else 0.dp),
                ) { data ->
                    Snackbar(data, shape = RoundedCornerShape(16.dp), containerColor = Ink, contentColor = Color.White, actionColor = OnInkSoft)
                }
            }
            // While selecting, the floating bar takes the place of the tabs.
            if (!selecting) BottomNav(tab, openTab) else Spacer(Modifier.navigationBarsPadding())
        }
        AnimatedVisibility(
            visible = selecting,
            enter = slideInVertically { it },
            exit = slideOutVertically { it },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            SelectionBar(
                count = selectedDeals.size,
                onCancel = { selectedIds = emptySet() },
                onLike = {
                    viewModel.likeAll(selectedDeals)
                    selectedIds = emptySet()
                },
                onDislike = {
                    viewModel.dislikeAll(selectedDeals)
                    selectedIds = emptySet()
                },
            )
        }
    }
    state.snapshot.deals.find { it.id == openDealId }?.let { deal ->
        PriceSheet(deal, state.priceChecks[deal.id], onClose = { openDealId = null })
    }
}

private fun subtitle(tab: DealTab, state: UiState): String {
    if (state.snapshot.deals.isEmpty() && (tab != DealTab.MY_LIST || state.prefs.ownItems.isEmpty())) return if (state.refreshing || !state.loaded) "Ieškome naujų akcijų…" else "Dar neatnaujinta"
    val lists = state.lists
    return when (tab) {
        DealTab.FOR_YOU -> Format.plural(lists.forYou.size, "šios savaitės akcija", "šios savaitės akcijos", "šios savaitės akcijų")
        DealTab.ALL -> "${Format.deals(lists.all.size)}, ${Format.updated(state.snapshot.updatedAt.values.maxOrNull())}"
        DealTab.TO_RATE -> if (lists.toRate.isEmpty()) "Nieko neliko" else "Liko ${lists.toRate.size}. Palaikyk ir žymėk kelias"
        DealTab.MY_LIST -> {
            val own = state.prefs.ownItems
            val ticked = lists.myList.count { it.deal.id in state.prefs.checkedIds } + own.count { it.checked }
            Format.plural(lists.myList.size + own.size, "prekė", "prekės", "prekių") + if (ticked > 0) ", pažymėta $ticked" else ""
        }
    }
}

@Composable
private fun SearchField(query: String, onQuery: (String) -> Unit, focusNow: Boolean, onFocused: () -> Unit) {
    // The box keeps its own text so typing shows up at once. The filtered list is worked out in
    // the background and arrives a moment later; feeding that slower value back into the box made
    // the keyboard's cursor jump back a character while typing.
    var searchText by rememberSaveable { mutableStateOf(query) }
    val setSearch: (String) -> Unit = {
        searchText = it
        onQuery(it)
    }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(focusNow) {
        if (focusNow) {
            focus.requestFocus()
            onFocused()
        }
    }
    TextField(
        value = searchText,
        onValueChange = setSearch,
        placeholder = { Text("Ieškok, pvz., pienas", fontSize = 16.sp) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null, modifier = Modifier.size(22.dp)) },
        trailingIcon = {
            if (searchText.isNotEmpty()) IconAction(R.drawable.ic_close, "Išvalyti paiešką", { setSearch("") })
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
        shape = RoundedCornerShape(16.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = InkRaised,
            unfocusedContainerColor = InkRaised,
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White,
            cursorColor = Color.White,
            focusedPlaceholderColor = OnInkMuted,
            unfocusedPlaceholderColor = OnInkMuted,
            focusedLeadingIconColor = OnInkSoft,
            unfocusedLeadingIconColor = OnInkSoft,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 12.dp)
            .focusRequester(focus)
            .semantics { contentDescription = "Akcijų paieška" },
    )
}

@Composable
private fun StoreSwitch(selected: Store?, onSelect: (Store?) -> Unit) {
    SwitchRow(
        options = listOf(SwitchOption<Store?>(null, "Abi", weight = 1.4f)) + Store.entries.map { SwitchOption<Store?>(it, it.label) },
        selected = selected,
        onSelect = { onSelect(if (it == selected) null else it) },
        track = InkRaised,
        idleText = OnInkSoft,
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp),
    )
}

@Composable
private fun CheckingBanner() {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = PagePadding, end = PagePadding, top = 12.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Lavender)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(strokeWidth = 2.5.dp, color = Ink, trackColor = Color.White, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text("Palauk sekundėlę, ieškome naujų IKI ir MAXIMA akcijų…", color = Ink, fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun BottomNav(selected: DealTab, onSelect: (DealTab) -> Unit) {
    Column(Modifier.fillMaxWidth().background(Color.White)) {
        HorizontalDivider(color = Line)
        Row(Modifier.fillMaxWidth().navigationBarsPadding().selectableGroup()) {
            for (tab in DealTab.entries) {
                val on = tab == selected
                Column(
                    Modifier
                        .weight(1f)
                        .selectable(selected = on, role = Role.Tab, onClick = { onSelect(tab) })
                        .heightIn(min = 72.dp)
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                ) {
                    val color = if (on) Ink else MutedNav
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (on) Lavender else Color.Transparent)
                            .padding(horizontal = 18.dp, vertical = 4.dp),
                    ) {
                        Icon(painterResource(tab.icon), contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
                    }
                    Text(
                        tab.title,
                        color = color,
                        fontSize = 13.sp,
                        lineHeight = 17.sp,
                        letterSpacing = 0.sp,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun DealGrid(
    tab: DealTab,
    state: UiState,
    viewModel: MainViewModel,
    onOpenSettings: () -> Unit,
    gridState: LazyGridState,
    openPrices: (Deal) -> Unit,
    selection: Selection,
) {
    val prefs = state.prefs
    val items: List<ScoredDeal> = when (tab) {
        DealTab.FOR_YOU -> state.lists.forYou
        DealTab.ALL -> state.lists.all
        DealTab.TO_RATE -> state.lists.toRate
        DealTab.MY_LIST -> return // has its own page
    }
    if (items.isEmpty()) {
        when (tab) {
            DealTab.FOR_YOU -> EmptyState(
                R.drawable.ic_star,
                "Tau dar nieko neparinkta",
                "Nustatymuose pažymėk patinkančias kategorijas arba vertink prekes nykščiais. Programėlė mokosi iš kiekvieno paspaudimo.",
                action = "Atidaryti nustatymus" to onOpenSettings,
            )
            DealTab.ALL -> EmptyState(R.drawable.ic_search, "Nieko nerasta", "Pabandyk kitą žodį arba kitą parduotuvę.")
            DealTab.TO_RATE -> EmptyState(
                R.drawable.ic_check,
                "Viskas įvertinta",
                "Naujos prekės čia atsiras, kai parduotuvės paskelbs naujas akcijas.",
            )
            DealTab.MY_LIST -> Unit
        }
        return
    }
    CardGrid(state, viewModel, gridState, openPrices, bottomSpace = if (selection.active) SelectionBarSpace else 20.dp) { cards ->
        val pigintuvas = if (tab == DealTab.ALL) state.lists.pigintuvas else emptyList()
        if (pigintuvas.isNotEmpty()) {
            fullWidth("header-pigintuvas") { SectionHeader("Pigintuvas", pigintuvas.size, color = storeColors(Store.IKI).dark) }
            dealCards(pigintuvas, cards, selection = null)
        }
        // Every deal is on the page once.
        val groups = (if (pigintuvas.isEmpty()) items else items - pigintuvas.toSet()).groupBy { it.deal.category }
        val order = groups.keys.sortedWith(
            compareBy<Category> { prefs.choiceFor(it) != CategoryChoice.LIKE }
                .thenByDescending { c -> groups.getValue(c).maxOf { it.score } },
        )
        val rateTab = tab == DealTab.TO_RATE
        for (category in order) {
            val group = groups.getValue(category)
            fullWidth("header-$category") {
                val ids = group.map { it.deal.id }
                val allSelected = ids.all { it in selection.ids }
                SectionHeader(
                    category.label,
                    group.size,
                    color = BlueDark,
                    action = if (rateTab && selection.active) {
                        (if (allSelected) "Atžymėti visus" else "Žymėti visus") to { selection.setGroup(ids, !allSelected) }
                    } else {
                        null
                    },
                )
            }
            dealCards(group, cards, selection.takeIf { rateTab })
        }
    }
}

/** The two-column grid all tabs share. */
@Composable
private fun CardGrid(
    state: UiState,
    viewModel: MainViewModel,
    gridState: LazyGridState,
    openPrices: (Deal) -> Unit,
    bottomSpace: Dp,
    content: LazyGridScope.(CardContext) -> Unit,
) {
    val measurer = rememberTextMeasurer(cacheSize = 64)
    // The keyboard covers the bottom of the page; this lets the last products scroll above it.
    val keyboard = WindowInsets.ime.asPaddingValues().calculateBottomPadding()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val textWidth = with(LocalDensity.current) {
            ((maxWidth - PagePadding * 2 - CardGap) / 2 - CardTextPadding * 2).roundToPx().coerceAtLeast(1)
        }
        val cards = CardContext(state.prefs, viewModel, measurer, textWidth, state.priceChecks, openPrices)
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            state = gridState,
            contentPadding = PaddingValues(start = PagePadding, end = PagePadding, top = 6.dp, bottom = maxOf(keyboard, bottomSpace)),
            horizontalArrangement = Arrangement.spacedBy(CardGap),
            verticalArrangement = Arrangement.spacedBy(CardGap),
            modifier = Modifier.fillMaxSize(),
        ) { content(cards) }
    }
}

/** "Sąrašas": the user's own items, then the liked deals of each store. */
@Composable
private fun MyListPage(state: UiState, viewModel: MainViewModel, gridState: LazyGridState, openPrices: (Deal) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val suggestions by produceState(emptyList<ScoredDeal>(), text, state.snapshot, state.prefs, state.storeFilter) {
        value = withContext(Dispatchers.Default) {
            MainViewModel.suggestions(state.snapshot, state.prefs, state.storeFilter, text)
        }
    }
    // Deals the user was just taken to from one of their own items.
    var highlighted by remember { mutableStateOf(emptySet<String>()) }
    LaunchedEffect(highlighted) {
        if (highlighted.isNotEmpty()) {
            delay(HIGHLIGHT_MS)
            highlighted = emptySet()
        }
    }
    val scope = rememberCoroutineScope()
    val ownItems = state.prefs.ownItems
    val stores = state.lists.myList.groupBy { it.deal.store }
    val typing = text.isNotBlank()
    // Suggestions come in above the list; without this the grid would stay at the row it was showing before.
    LaunchedEffect(typing, suggestions) {
        if (typing) gridState.requestScrollToItem(0)
    }

    Column(Modifier.fillMaxSize()) {
        AddItemField(
            text,
            onText = { text = it },
            onAdd = {
                viewModel.addOwnItem(text)
                text = ""
                gridState.requestScrollToItem(0)
            },
            modifier = Modifier.padding(start = PagePadding, end = PagePadding, top = 10.dp, bottom = 2.dp),
        )
        if (!typing && ownItems.isEmpty() && stores.isEmpty()) {
            EmptyState(
                R.drawable.ic_list,
                "Sąrašas tuščias",
                "Įrašyk prekę viršuje arba paspausk nykštį aukštyn prie akcijos. Parduotuvėje galėsi pažymėti, ką jau turi.",
            )
            return@Column
        }
        CardGrid(state, viewModel, gridState, openPrices, bottomSpace = 20.dp) { cards ->
            // How many grid items come before the stores' deals.
            var before = 0
            if (typing) {
                fullWidth("suggestions") {
                    ListHint(if (suggestions.isEmpty()) "Paspausk +, kad įdėtum į sąrašą" else "Šią savaitę su nuolaida", minHeight = 20.dp)
                }
                items(suggestions, key = { "suggestion-${it.deal.id}" }, span = { GridItemSpan(maxLineSpan) }, contentType = { "suggestion" }) {
                    SuggestionRow(it.deal, onList = state.prefs.isLiked(it.deal), onAdd = {
                        viewModel.toggleLike(it.deal)
                        text = ""
                    })
                }
                before += 1 + suggestions.size
            }
            if (ownItems.isNotEmpty() || stores.isNotEmpty()) {
                // Always there, so the button shows up in place instead of above the visible part of the list.
                fullWidth("clear") {
                    val tickedDeals = state.lists.myList.count { it.deal.id in state.prefs.checkedIds }
                    val ticked = tickedDeals + ownItems.count { it.checked }
                    ListHint("Paliesk prekę, kai ją turi") {
                        if (tickedDeals > 0) HeaderAction("Atžymėti visus ($ticked)", viewModel::clearChecked)
                    }
                }
                before += 1
            }
            if (ownItems.isNotEmpty()) {
                fullWidth("own-header") {
                    val ticked = ownItems.count { it.checked }
                    SectionHeader(
                        "Mano prekės",
                        ownItems.size,
                        color = Ink,
                        action = if (ticked > 0) "Išimti pažymėtas ($ticked)" to viewModel::removeCheckedOwnItems else null,
                        countWithAction = true,
                    )
                }
                before += 2
                val storesStart = before
                fullWidth("own") {
                    OwnItemRows(
                        ownItems,
                        dealCount = { state.lists.ownItemDeals[it]?.size ?: 0 },
                        onToggle = viewModel::toggleOwnItem,
                        onShowDeals = { name ->
                            val ids = state.lists.ownItemDeals[name].orEmpty()
                            highlighted = ids
                            scope.launch { gridState.animateScrollToItem(storesStart + positionOfFirst(ids, stores)) }
                        },
                        onRemove = viewModel::removeOwnItem,
                    )
                }
            }
            storeDeals(stores, cards, highlighted)
        }
    }
}

private const val HIGHLIGHT_MS = 2500L

/** Place of the first of [ids] among the stores' headers and cards, as laid out by [storeDeals]. */
private fun positionOfFirst(ids: Set<String>, stores: Map<Store, List<ScoredDeal>>): Int {
    var position = 0
    for (group in stores.values) {
        val index = group.indexOfFirst { it.deal.id in ids }
        if (index >= 0) return position + 1 + index
        position += 1 + group.size
    }
    return 0
}

@Composable
private fun ListHint(text: String, minHeight: Dp = 36.dp, action: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().heightIn(min = minHeight), verticalAlignment = Alignment.CenterVertically) {
        Text(text, color = Muted, fontSize = 14.sp, modifier = Modifier.weight(1f))
        action()
    }
}

/** What every card in the grid needs. */
private class CardContext(
    val prefs: Preferences,
    val viewModel: MainViewModel,
    val measurer: TextMeasurer,
    val textWidthPx: Int,
    val priceChecks: Map<String, PriceCheck>,
    val openPrices: (Deal) -> Unit,
) {
    fun hasPriceNote(row: List<ScoredDeal>, always: Boolean) = row.any { priceNote(priceChecks[it.deal.id], always) != null }
}

/** Multi-select state of the "Įvertinti" tab. */
private class Selection(
    val active: Boolean,
    val ids: Set<String>,
    val toggle: (String) -> Unit,
    val setGroup: (List<String>, Boolean) -> Unit,
)

private fun LazyGridScope.fullWidth(key: String, content: @Composable () -> Unit) {
    item(key = key, span = { GridItemSpan(maxLineSpan) }, contentType = "full") { content() }
}

/** The card at [index] together with the one it shares a row with. */
private fun rowOf(group: List<ScoredDeal>, index: Int): List<ScoredDeal> {
    val first = index - index % 2
    return group.subList(first, minOf(first + 2, group.size))
}

private fun LazyGridScope.dealCards(group: List<ScoredDeal>, cards: CardContext, selection: Selection?) {
    itemsIndexed(group, key = { _, it -> it.deal.id }, contentType = { _, _ -> "card" }) { index, scored ->
        val row = rowOf(group, index)
        DealCard(
            scored = scored,
            lines = rememberCardLines(row, cards.measurer, cards.textWidthPx, showReason = true, withStore = true, priceNote = cards.hasPriceNote(row, always = false)),
            liked = cards.prefs.isLiked(scored.deal),
            disliked = cards.prefs.isDisliked(scored.deal),
            onLike = { cards.viewModel.toggleLike(scored.deal) },
            onDislike = { cards.viewModel.toggleDislike(scored.deal) },
            selected = if (selection?.active == true) scored.deal.id in selection.ids else null,
            onSelect = selection?.let { s -> { s.toggle(scored.deal.id) } },
            priceCheck = cards.priceChecks[scored.deal.id],
            onOpen = { cards.openPrices(scored.deal) },
            modifier = Modifier.animateItem(),
        )
    }
}

private fun LazyGridScope.storeDeals(stores: Map<Store, List<ScoredDeal>>, cards: CardContext, highlighted: Set<String>) {
    val checkedIds = cards.prefs.checkedIds
    for ((store, group) in stores) {
        fullWidth("header-$store") { SectionHeader(store.label, group.size, color = storeColors(store).dark) }
        itemsIndexed(group, key = { _, it -> it.deal.id }, contentType = { _, _ -> "card" }) { index, scored ->
            val row = rowOf(group, index)
            DealCard(
                scored = scored,
                lines = rememberCardLines(row, cards.measurer, cards.textWidthPx, showReason = false, withStore = false, priceNote = cards.hasPriceNote(row, always = true)),
                liked = true,
                disliked = false,
                onLike = { cards.viewModel.toggleLike(scored.deal) },
                onDislike = {},
                showReason = false,
                withStore = false,
                checked = scored.deal.id in checkedIds,
                onCheck = { cards.viewModel.toggleChecked(scored.deal) },
                highlighted = scored.deal.id in highlighted,
                priceCheck = cards.priceChecks[scored.deal.id],
                onOpen = { cards.openPrices(scored.deal) },
                modifier = Modifier.animateItem(),
            )
        }
    }
}

private val SelectionBarSpace = 90.dp

@Composable
private fun SelectionBar(count: Int, onCancel: () -> Unit, onLike: () -> Unit, onDislike: () -> Unit) {
    // Keeps the last number on screen while the bar slides away.
    var shown by remember { mutableIntStateOf(count) }
    if (count > 0) shown = count
    Row(
        Modifier
            .navigationBarsPadding()
            .padding(start = 10.dp, end = 10.dp, bottom = 10.dp)
            .fillMaxWidth()
            .shadow(12.dp, RoundedCornerShape(22.dp), ambientColor = Ink, spotColor = Ink)
            .clip(RoundedCornerShape(22.dp))
            .background(Ink)
            .padding(start = 2.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        IconAction(R.drawable.ic_close, "Atšaukti žymėjimą", onCancel)
        Text(
            "Pažymėta: $shown",
            color = Color.White,
            // Shrinks a little on narrow phones so the number is always visible.
            autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = 16.sp, stepSize = 0.5.sp),
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
        )
        Box(
            Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(InkButton).clickable(role = Role.Button, onClick = onLike),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.ic_thumb_up), contentDescription = "Patinka visi pažymėti", tint = Color.White, modifier = Modifier.size(22.dp))
        }
        Row(
            Modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White)
                .clickable(role = Role.Button, onClick = onDislike)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(R.drawable.ic_thumb_down), contentDescription = null, tint = BlueDark, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
            Text("Nepatinka", color = BlueDark, fontSize = 15.sp, letterSpacing = 0.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    count: Int,
    color: Color,
    action: Pair<String, () -> Unit>? = null,
    /** Off where a long title needs the space next to the action. */
    countWithAction: Boolean = false,
) {
    Row(Modifier.fillMaxWidth().heightIn(min = 36.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            title,
            color = color,
            fontSize = 18.sp,
            lineHeight = 22.sp,
            letterSpacing = 0.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = (if (countWithAction) Modifier else Modifier.weight(1f, fill = action != null)).semantics { heading() },
        )
        if (action == null || countWithAction) {
            Text("$count", color = Muted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 8.dp))
        }
        if (action != null) {
            if (countWithAction) Spacer(Modifier.weight(1f))
            HeaderAction(action.first, action.second)
        }
    }
}

@Composable
private fun HeaderAction(text: String, onClick: () -> Unit) {
    Box(
        Modifier.heightIn(min = 36.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Ink, fontSize = 14.sp, letterSpacing = 0.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun CheckingPage() {
    Centered {
        CircularProgressIndicator(color = Ink, trackColor = Lavender)
        Text("Ieškome naujų akcijų…", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 20.dp))
        Text("Palauk sekundėlę", color = Muted, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    // A scrollable box so pull-to-refresh still works on empty screens.
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        item { Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) { content() } }
    }
}

@Composable
private fun EmptyState(@DrawableRes icon: Int, title: String, body: String, action: Pair<String, () -> Unit>? = null) {
    Centered {
        Box(Modifier.size(88.dp).clip(CircleShape).background(Lavender), contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), contentDescription = null, tint = Ink, modifier = Modifier.size(38.dp))
        }
        Text(
            title,
            color = Ink,
            fontSize = 20.sp,
            lineHeight = 26.sp,
            fontWeight = FontWeight.ExtraBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 20.dp),
        )
        Text(
            body,
            color = Muted,
            fontSize = 15.sp,
            lineHeight = 22.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
        if (action != null) PrimaryButton(action.first, action.second, Modifier.padding(top = 20.dp))
    }
}
