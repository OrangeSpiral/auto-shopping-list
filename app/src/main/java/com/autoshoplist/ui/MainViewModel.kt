package com.autoshoplist.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.autoshoplist.AutoShopListApp
import com.autoshoplist.data.Category
import com.autoshoplist.data.Deal
import com.autoshoplist.data.DealSnapshot
import com.autoshoplist.data.Store
import com.autoshoplist.prefs.CategoryChoice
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
import java.time.LocalDate

data class Lists(
    val forYou: List<ScoredDeal> = emptyList(),
    /** Every current deal, also disliked and hidden ones; the search narrows this list. */
    val all: List<ScoredDeal> = emptyList(),
    /** Deals not yet given 👍 or 👎, most relevant first. */
    val toRate: List<ScoredDeal> = emptyList(),
    val myList: List<ScoredDeal> = emptyList(),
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

    private data class Status(val loaded: Boolean = false, val refreshing: Boolean = false, val errors: Map<Store, String> = emptyMap())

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
            status.value = status.value.copy(loaded = true)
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
            snapshot.value = result.snapshot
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

    fun clearChecked() = updatePrefs { it.copy(checkedIds = emptySet()) }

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

    private fun restore(previous: Preferences) = updatePrefs { previous }

    private fun updatePrefs(transform: (Preferences) -> Preferences) {
        val next = transform(prefs.value)
        prefs.value = next
        viewModelScope.launch(Dispatchers.IO) { prefsStore.save(next) }
    }

    companion object {
        /** Coming back within this time (e.g. after switching apps) does not download again. */
        private const val RECHECK_AFTER_MS = 10 * 60 * 1000L

        fun buildLists(snapshot: DealSnapshot, prefs: Preferences, store: Store?, query: String): Lists {
            val today = LocalDate.now()
            val active = snapshot.deals.filter { it.isActiveOn(today) && (store == null || it.store == store) }
            val ranked = Ranker.rankAll(active, prefs)
            val forYou = ranked.filter { it.score >= Ranker.FOR_YOU_THRESHOLD }
            val everything = Ranker.everything(active, prefs)
            val all = if (query.isBlank()) everything else everything.filter {
                TextNorm.containsWording("${it.deal.title} ${it.deal.details}", query)
            }
            // Disliked deals and hidden categories are already left out of `ranked`.
            val toRate = ranked.filterNot { prefs.isRated(it.deal) }
            val myList = ranked.filter { prefs.isLiked(it.deal) }
                .sortedWith(compareBy<ScoredDeal> { it.deal.store }.thenBy { it.deal.category }.thenBy { it.deal.title })
            return Lists(forYou = forYou, all = all, toRate = toRate, myList = myList)
        }
    }
}
