package com.autoshoplist.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.autoshoplist.AutoShopListApp
import com.autoshoplist.data.Category
import com.autoshoplist.data.Deal
import com.autoshoplist.data.DealSnapshot
import com.autoshoplist.data.PriceCheck
import com.autoshoplist.data.PriceHistory
import com.autoshoplist.data.Store
import com.autoshoplist.prefs.CategoryChoice
import com.autoshoplist.prefs.OwnItem
import com.autoshoplist.prefs.OwnItems
import com.autoshoplist.prefs.Preferences
import com.autoshoplist.prefs.Ranker
import com.autoshoplist.prefs.ScoredDeal
import com.autoshoplist.prefs.TextNorm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

data class Lists(
    val forYou: List<ScoredDeal> = emptyList(),
    /** Every current deal, also disliked and hidden ones; the search narrows this list. */
    val all: List<ScoredDeal> = emptyList(),
    /** Those of [all] with an extra IKI Pigintuvas offer, shown as a group of their own; empty while searching. */
    val pigintuvas: List<ScoredDeal> = emptyList(),
    /** Deals not yet given 👍 or 👎, most relevant first. */
    val toRate: List<ScoredDeal> = emptyList(),
    val myList: List<ScoredDeal> = emptyList(),
    /** For each of the user's own items (by name) the ids of the liked deals that match it. */
    val ownItemDeals: Map<String, Set<String>> = emptyMap(),
)

data class UiState(
    val loaded: Boolean = false,
    val refreshing: Boolean = false,
    val prefs: Preferences = Preferences(),
    val snapshot: DealSnapshot = DealSnapshot(),
    val storeFilter: Store? = null,
    val query: String = "",
    val lists: Lists = Lists(),
    val errors: Map<Store, String> = emptyMap(),
    /** By deal id; deals whose price is not followed are not in it. */
    val priceChecks: Map<String, PriceCheck> = emptyMap(),
)

data class UserMessage(val text: String, val undo: (() -> Unit)? = null)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as AutoShopListApp
    private val repository = app.repository
    private val prefsStore = app.preferencesStore

    private val snapshot = MutableStateFlow(DealSnapshot())
    private val prefs = MutableStateFlow(Preferences())
    private val storeFilter = MutableStateFlow<Store?>(null)
    private val query = MutableStateFlow("")
    private val status = MutableStateFlow(Status())

    private data class Status(
        val loaded: Boolean = false,
        val refreshing: Boolean = false,
        val errors: Map<Store, String> = emptyMap(),
        val priceChecks: Map<String, PriceCheck> = emptyMap(),
    )

    private val _messages = MutableSharedFlow<UserMessage>(extraBufferCapacity = 4)
    val messages: SharedFlow<UserMessage> = _messages

    val state: StateFlow<UiState> = combine(snapshot, prefs, storeFilter, query, status) { snap, p, store, q, st ->
        UiState(
            loaded = st.loaded,
            refreshing = st.refreshing,
            prefs = p,
            snapshot = snap,
            storeFilter = store,
            query = q,
            lists = buildLists(snap, p, store, q),
            errors = st.errors,
            priceChecks = st.priceChecks,
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.Eagerly, UiState())

    init {
        viewModelScope.launch(Dispatchers.IO) {
            val snap = repository.load()
            snapshot.value = snap
            // Turn ratings from older versions into product ratings while last week's deals are still saved.
            val saved = prefsStore.load()
            val converted = saved.ratingsByProduct(snap.deals)
            if (converted != saved) prefsStore.save(converted)
            prefs.value = converted
            status.value = status.value.copy(loaded = true, priceChecks = priceChecks(snap.deals, repository.loadPrices()))
            refreshOnOpen()
        }
    }

    private var lastCheckMs = 0L

    /**
     * Called whenever the app comes to the screen. Deals are only ever downloaded here (or by the
     * refresh button), never in the background. Quickly switching away and back does not download again.
     */
    fun refreshOnOpen() {
        if (!status.value.loaded) return // init calls this again once saved data is loaded
        if (System.currentTimeMillis() - lastCheckMs < RECHECK_AFTER_MS) return
        refresh(userInitiated = false)
    }

    fun refresh(userInitiated: Boolean = true) {
        if (status.value.refreshing) return
        lastCheckMs = System.currentTimeMillis()
        val hadDeals = snapshot.value.deals.isNotEmpty()
        status.value = status.value.copy(refreshing = true)
        viewModelScope.launch {
            val result = repository.refresh()
            val checks = withContext(Dispatchers.Default) { priceChecks(result.snapshot.deals, result.prices) }
            snapshot.value = result.snapshot
            status.value = status.value.copy(priceChecks = checks)
            val currentIds = result.snapshot.deals.mapTo(HashSet()) { it.id }
            updatePrefs {
                val converted = it.ratingsByProduct(result.snapshot.deals)
                if (result.errors.isEmpty()) converted.pruneIds(currentIds) else converted
            }
            status.value = status.value.copy(refreshing = false, errors = result.errors)
            if (result.errors.isNotEmpty()) {
                val stores = result.errors.keys.joinToString(" ir ") { it.label }
                val saved = if (result.snapshot.deals.isEmpty()) "" else " Rodomos paskutinės išsaugotos."
                _messages.tryEmit(UserMessage("Nepavyko atnaujinti $stores akcijų.$saved"))
            } else if (hadDeals && result.storesWithNewDeals.isNotEmpty()) {
                val stores = result.storesWithNewDeals.joinToString(" ir ") { it.label }
                _messages.tryEmit(UserMessage("Atsirado naujų $stores akcijų"))
            } else if (hadDeals) {
                _messages.tryEmit(UserMessage(if (userInitiated) "Naujesnių akcijų nėra" else "Rodomos naujausios akcijos"))
            }
        }
    }

    fun setStoreFilter(store: Store?) { storeFilter.value = store }
    fun setQuery(text: String) { query.value = text }

    fun toggleLike(deal: Deal) {
        val before = prefs.value
        updatePrefs { Ranker.toggleLike(it, deal) }
        if (!before.isLiked(deal)) {
            _messages.tryEmit(UserMessage("Įdėta į sąrašą. Panašių prekių matysi daugiau.", undo = { restore(before) }))
        }
    }

    fun toggleDislike(deal: Deal) {
        val before = prefs.value
        updatePrefs { Ranker.toggleDislike(it, deal) }
        if (!before.isDisliked(deal)) {
            _messages.tryEmit(UserMessage("Nebesiūlysime, bet prekę visada rasi skiltyje „Visos“.", undo = { restore(before) }))
        } else {
            _messages.tryEmit(UserMessage("Prekę vėl siūlysime.", undo = { restore(before) }))
        }
    }

    fun dislikeAll(deals: List<Deal>) {
        val before = prefs.value
        val count = deals.count { !before.isDisliked(it) }
        if (count == 0) return
        updatePrefs { Ranker.dislikeAll(it, deals) }
        val products = Format.plural(count, "prekė", "prekės", "prekių")
        _messages.tryEmit(UserMessage("Nebesiūlysime: $products. Rasi skiltyje „Visos“.", undo = { restore(before) }))
    }

    fun likeAll(deals: List<Deal>) {
        val before = prefs.value
        val count = deals.count { !before.isLiked(it) }
        if (count == 0) return
        updatePrefs { Ranker.likeAll(it, deals) }
        val products = Format.plural(count, "prekė", "prekės", "prekių")
        _messages.tryEmit(UserMessage("Į sąrašą įdėta: $products.", undo = { restore(before) }))
    }

    fun toggleChecked(deal: Deal) = updatePrefs {
        it.copy(checkedIds = if (deal.id in it.checkedIds) it.checkedIds - deal.id else it.checkedIds + deal.id)
    }

    /** Unticks everything on the shopping list. */
    fun clearChecked() = updatePrefs { p ->
        p.copy(checkedIds = emptySet(), ownItems = p.ownItems.map { it.copy(checked = false) })
    }

    fun addOwnItem(text: String) = updatePrefs { it.copy(ownItems = OwnItems.add(it.ownItems, text)) }

    fun toggleOwnItem(name: String) = updatePrefs { it.copy(ownItems = OwnItems.toggle(it.ownItems, name)) }

    fun removeOwnItem(name: String) = removeOwnItems("Išimta: $name.") { it.name == name }

    fun removeCheckedOwnItems() {
        val count = prefs.value.ownItems.count { it.checked }
        removeOwnItems("Išimta: ${Format.plural(count, "prekė", "prekės", "prekių")}.") { it.checked }
    }

    private fun removeOwnItems(message: String, which: (OwnItem) -> Boolean) {
        val before = prefs.value.ownItems
        val removed = before.filter(which).mapTo(HashSet()) { it.name }
        if (removed.isEmpty()) return
        updatePrefs { p -> p.copy(ownItems = p.ownItems.filterNot { it.name in removed }) }
        _messages.tryEmit(
            UserMessage(message, undo = { updatePrefs { it.copy(ownItems = OwnItems.putBack(it.ownItems, before, removed)) } }),
        )
    }

    fun setCategoryChoice(category: Category, choice: CategoryChoice) = updatePrefs {
        it.copy(categoryChoices = it.categoryChoices + (category to choice))
    }

    fun addKeyword(word: String, like: Boolean) {
        val clean = word.trim()
        if (clean.isEmpty() || TextNorm.normalize(clean).isEmpty()) return
        updatePrefs {
            if (like) it.copy(likeKeywords = (it.likeKeywords - clean) + clean, hideKeywords = it.hideKeywords - clean)
            else it.copy(hideKeywords = (it.hideKeywords - clean) + clean, likeKeywords = it.likeKeywords - clean)
        }
    }

    fun removeKeyword(word: String) = updatePrefs {
        it.copy(likeKeywords = it.likeKeywords - word, hideKeywords = it.hideKeywords - word)
    }

    fun finishOnboarding() = updatePrefs { it.copy(onboarded = true) }

    fun resetLearning() {
        updatePrefs {
            it.copy(
                learnedCategories = emptyMap(), learnedStems = emptyMap(),
                dislikedProducts = emptySet(), oldDislikedIds = emptySet(),
            )
        }
        _messages.tryEmit(UserMessage("Išmokti dalykai ištrinti. Kategorijos ir žodžiai liko."))
    }

    /** Undoes a rating. The user's own items stay as they are now. */
    private fun restore(previous: Preferences) = updatePrefs { previous.copy(ownItems = it.ownItems) }

    private fun updatePrefs(transform: (Preferences) -> Preferences) {
        val next = transform(prefs.value)
        prefs.value = next
        viewModelScope.launch(Dispatchers.IO) { prefsStore.save(next) }
    }

    companion object {
        /** Coming back within this time (e.g. after switching apps) does not download again. */
        private const val RECHECK_AFTER_MS = 10 * 60 * 1000L

        private fun priceChecks(deals: List<Deal>, history: PriceHistory): Map<String, PriceCheck> {
            val today = LocalDate.now()
            return deals.mapNotNull { deal -> history.check(deal, today)?.let { deal.id to it } }.toMap()
        }

        fun buildLists(snapshot: DealSnapshot, prefs: Preferences, store: Store?, query: String): Lists {
            val today = LocalDate.now()
            val active = snapshot.deals.filter { it.isActiveOn(today) && (store == null || it.store == store) }
            val ranked = Ranker.rankAll(active, prefs)
            val forYou = ranked.filter { it.score >= Ranker.FOR_YOU_THRESHOLD }
            val everything = Ranker.everything(active, prefs)
            val all = if (query.isBlank()) everything else search(everything, query)
            val pigintuvas = if (query.isBlank()) everything.filter { it.deal.pigintuvas != null } else emptyList()
            // Disliked deals and hidden categories are already left out of `ranked`.
            val toRate = ranked.filterNot { prefs.isRated(it.deal) }
            val myList = ranked.filter { prefs.isLiked(it.deal) }
                .sortedWith(compareBy<ScoredDeal> { it.deal.store }.thenBy { it.deal.category }.thenBy { it.deal.title })
            val ownItemDeals = prefs.ownItems.associate { item -> item.name to matching(myList, item.name).mapTo(LinkedHashSet()) { it.deal.id } }
            return Lists(forYou = forYou, all = all, pigintuvas = pigintuvas, toRate = toRate, myList = myList, ownItemDeals = ownItemDeals)
        }

        /** Current deals that match what is being typed as a new item, liked or not, names that begin with it first. */
        fun suggestions(snapshot: DealSnapshot, prefs: Preferences, store: Store?, text: String): List<ScoredDeal> {
            if (OwnItems.searchWords(text) == null) return emptyList()
            val today = LocalDate.now()
            val active = snapshot.deals.filter { it.isActiveOn(today) && (store == null || it.store == store) }
            return matching(Ranker.everything(active, prefs), text).take(MAX_SUGGESTIONS)
        }

        private const val MAX_SUGGESTIONS = 20

        private fun matching(deals: List<ScoredDeal>, itemName: String): List<ScoredDeal> {
            val words = OwnItems.searchWords(itemName) ?: return emptyList()
            return search(deals, words)
        }

        /** The deals that match [query], those whose name begins with it first and otherwise in the same order. */
        private fun search(deals: List<ScoredDeal>, query: String): List<ScoredDeal> =
            deals.mapNotNull { scored -> TextNorm.searchRank(scored.deal.title, scored.deal.details, query)?.let { it to scored } }
                .sortedBy { it.first }
                .map { it.second }
    }
}
