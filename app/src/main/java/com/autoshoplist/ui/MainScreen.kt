package com.autoshoplist.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.autoshoplist.R
import com.autoshoplist.data.Category
import com.autoshoplist.data.Store
import com.autoshoplist.prefs.CategoryChoice
import com.autoshoplist.prefs.ScoredDeal

private enum class DealTab(val title: String) { FOR_YOU("For you"), ALL("All"), TO_RATE("To rate"), MY_LIST("My list") }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(state: UiState, viewModel: MainViewModel, onOpenSettings: () -> Unit) {
    var tabIndex by rememberSaveable { mutableIntStateOf(0) }
    val tab = DealTab.entries[tabIndex]
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            val result = snackbar.showSnackbar(
                message.text,
                actionLabel = if (message.undo != null) "Undo" else null,
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) message.undo?.invoke()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("AutoShopList", fontWeight = FontWeight.Bold)
                        Text(statusLine(state), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                actions = {
                    IconButton(onClick = { viewModel.refresh() }, enabled = !state.refreshing) {
                        Icon(painterResource(R.drawable.ic_refresh), contentDescription = "Refresh deals")
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(painterResource(R.drawable.ic_tune), contentDescription = "Settings")
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            val counts = listOf(state.lists.forYou.size, state.lists.all.size, state.lists.toRate.size, state.lists.myList.size)
            PrimaryTabRow(selectedTabIndex = tabIndex) {
                DealTab.entries.forEachIndexed { index, t ->
                    Tab(
                        selected = index == tabIndex,
                        onClick = { tabIndex = index },
                        // Four tabs: name and count on two lines so both fit on a phone screen.
                        text = {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(t.title, maxLines = 1)
                                Text("${counts[index]}", style = MaterialTheme.typography.labelSmall, maxLines = 1)
                            }
                        },
                    )
                }
            }
            AnimatedVisibility(visible = state.refreshing && state.snapshot.deals.isNotEmpty()) {
                CheckingBanner()
            }
            StoreFilterRow(state.storeFilter, viewModel::setStoreFilter)
            if (tab == DealTab.ALL) {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = viewModel::setQuery,
                    placeholder = { Text("Search deals, e.g. pienas") },
                    leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
                    trailingIcon = {
                        if (state.query.isNotEmpty()) {
                            IconButton(onClick = { viewModel.setQuery("") }) {
                                Icon(painterResource(R.drawable.ic_close), contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
            PullToRefreshBox(
                // The "Checking for new deals" banner shows progress, so the pull indicator just springs back.
                isRefreshing = false,
                onRefresh = { viewModel.refresh() },
                modifier = Modifier.fillMaxSize(),
            ) {
                when {
                    !state.loaded || (state.snapshot.deals.isEmpty() && state.refreshing) -> Centered {
                        CircularProgressIndicator()
                        Text("Checking for new deals…", modifier = Modifier.padding(top = 12.dp))
                        Text(
                            "Give us a second",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    state.snapshot.deals.isEmpty() -> EmptyState(
                        "No deals downloaded yet",
                        "Check your internet connection and pull down to try again.",
                    )
                    else -> DealList(tab, state, viewModel, onOpenSettings)
                }
            }
        }
    }
}

private fun statusLine(state: UiState): String = when {
    state.refreshing -> "Checking for new deals…"
    state.snapshot.updatedAt.isEmpty() -> "Not updated yet"
    else -> "Updated ${Format.updated(state.snapshot.updatedAt.values.maxOrNull())}"
}

@Composable
private fun CheckingBanner() {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primaryContainer),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(12.dp))
            Text(
                "Give us a second, checking IKI and MAXIMA for new deals…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
        LinearProgressIndicator(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun StoreFilterRow(selected: Store?, onSelect: (Store?) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = selected == null, onClick = { onSelect(null) }, label = { Text("Both stores") })
        for (store in Store.entries) {
            FilterChip(selected = selected == store, onClick = { onSelect(if (selected == store) null else store) }, label = { Text(store.label) })
        }
    }
}

@Composable
private fun DealList(tab: DealTab, state: UiState, viewModel: MainViewModel, onOpenSettings: () -> Unit) {
    val listState = rememberLazyListState()
    val prefs = state.prefs
    val items: List<ScoredDeal> = when (tab) {
        DealTab.FOR_YOU -> state.lists.forYou
        DealTab.ALL -> state.lists.all
        DealTab.TO_RATE -> state.lists.toRate
        DealTab.MY_LIST -> state.lists.myList
    }
    if (items.isEmpty()) {
        when (tab) {
            DealTab.FOR_YOU -> EmptyState(
                "Nothing picked for you yet",
                "Mark categories you like in Settings, or give 👍 to deals in \"All deals\". The app learns from every tap.",
                action = "Open settings" to onOpenSettings,
            )
            DealTab.ALL -> EmptyState("No deals match", "Try another search or store.")
            DealTab.TO_RATE -> EmptyState("All rated", "You have given 👍 or 👎 to every deal. New deals show up here after the next update.")
            DealTab.MY_LIST -> EmptyState("Your list is empty", "Tap 👍 on a deal to add it here. Tick items off while you shop.")
        }
        return
    }
    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        when (tab) {
            DealTab.FOR_YOU -> dealItems(items, state, viewModel)
            DealTab.ALL, DealTab.TO_RATE -> {
                if (tab == DealTab.TO_RATE) {
                    item(key = "to-rate-hint") {
                        Text(
                            "Deals you haven't rated yet. Tap 👍 or 👎 and the deal leaves this list; the app learns from it.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                val groups = items.groupBy { it.deal.category }
                val order = groups.keys.sortedWith(
                    compareBy<Category> { prefs.choiceFor(it) != CategoryChoice.LIKE }
                        .thenByDescending { c -> groups.getValue(c).maxOf { it.score } },
                )
                for (category in order) {
                    val group = groups.getValue(category)
                    item(key = "header-$category") { SectionHeader("${category.emoji} ${category.label}", group.size) }
                    dealItems(group, state, viewModel)
                }
            }
            DealTab.MY_LIST -> {
                val checkedCount = items.count { it.deal.id in prefs.checkedIds }
                if (checkedCount > 0) {
                    item(key = "clear") {
                        TextButton(onClick = viewModel::clearChecked) { Text("Untick all ($checkedCount)") }
                    }
                }
                for ((store, group) in items.groupBy { it.deal.store }) {
                    item(key = "header-$store") { SectionHeader(store.label, group.size) }
                    items(group, key = { it.deal.id }) { scored ->
                        DealCard(
                            scored = scored,
                            liked = true,
                            onLike = { viewModel.toggleLike(scored.deal) },
                            onDislike = {},
                            showReason = false,
                            checked = scored.deal.id in prefs.checkedIds,
                            onCheck = { viewModel.toggleChecked(scored.deal) },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
            }
        }
    }
}

private fun LazyListScope.dealItems(items: List<ScoredDeal>, state: UiState, viewModel: MainViewModel) {
    items(items, key = { it.deal.id }) { scored ->
        DealCard(
            scored = scored,
            liked = scored.deal.id in state.prefs.likedIds,
            onLike = { viewModel.toggleLike(scored.deal) },
            onDislike = { viewModel.toggleDislike(scored.deal) },
            modifier = Modifier.animateItem(),
        )
    }
}

@Composable
private fun SectionHeader(title: String, count: Int) {
    Text(
        "$title · $count",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
    )
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    // A scrollable box so pull-to-refresh still works on empty screens.
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        item { Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) { content() } }
    }
}

@Composable
private fun EmptyState(title: String, body: String, action: Pair<String, () -> Unit>? = null) {
    Centered {
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp),
        )
        if (action != null) {
            TextButton(onClick = action.second, modifier = Modifier.padding(top = 8.dp)) { Text(action.first) }
        }
    }
}
