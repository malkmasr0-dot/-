package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.MarketplaceRepository
import com.example.data.UiState
import com.example.model.BrokerProfile
import com.example.model.ClothingCategory
import com.example.model.FavoriteItem
import com.example.model.ItemCondition
import com.example.model.Listing
import com.example.model.ListingReport
import com.example.model.ListingStatus
import com.example.model.MarketplaceConversation
import com.example.model.MarketplaceMessage
import com.example.model.MarketplaceNotification
import com.example.model.Order
import com.example.model.OrderDispute
import com.example.model.OrderStatus
import com.example.model.PlatformConfig
import com.example.model.PriceOffer
import com.example.model.PromoCode
import com.example.model.ReportStatus
import com.example.model.SellerReview
import com.example.model.SavedSearch
import com.example.model.SortOption
import com.example.model.UserProfile
import com.google.firebase.Timestamp
import com.example.model.ListingPriceAlert
import com.example.model.RewardTransaction
import com.example.model.RewardWallet
import com.example.model.SellerVerification
import com.example.model.ProductAuction
import com.example.model.BuyerProductRequest
import com.example.model.ProductSwapOffer
import com.example.model.isAssiutDairutLocation
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private val MARKETPLACE_CATEGORIES = setOf(
    ClothingCategory.WOMENS_CLOTHING,
    ClothingCategory.KIDS_CLOTHING,
    ClothingCategory.WOMEN_SHOES,
    ClothingCategory.BAGS,
    ClothingCategory.ACCESSORIES,
    ClothingCategory.WATCHES,
    ClothingCategory.BEAUTY
)

enum class DepartmentFilter(val labelAr: String) {
    ALL("الكل"),
    WOMEN_SHOES("شوزات حريمي"),
    WOMENS_CLOTHING("ملابس حريمي"),
    KIDS_CLOTHING("ملابس أطفال"),
    ACCESSORIES("إكسسوارات"),
    BAGS("شنط"),
    BEAUTY("ميك أب وعناية"),
    WATCHES("ساعات")
}

data class BrowseFilters(
    val searchQuery: String = "",
    val selectedDepartment: DepartmentFilter = DepartmentFilter.ALL,
    val selectedCategory: ClothingCategory? = null,
    val selectedSize: String? = null,
    val selectedGovernorate: String? = null,
    val selectedCondition: ItemCondition? = null,
    val selectedSellerId: String? = null,
    val selectedSellerName: String? = null,
    val onlyFeatured: Boolean = false,
    val maxPriceEgp: Long? = null,
    val sortOption: SortOption = SortOption.NEWEST
)

@OptIn(ExperimentalCoroutinesApi::class)
class MarketplaceViewModel(
    private val repository: MarketplaceRepository,
    val currentUserId: String,
    val currentUserDisplayName: String,
    val isAdminUser: Boolean = false
) : ViewModel() {

    private fun <T> Flow<T>.toUiStateFlow(tagLabel: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $tagLabel", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "تعذر تحميل البيانات"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val availableListingsState: StateFlow<UiState<List<Listing>>> =
        repository.observeAvailableListings()
            .map { listings -> listings.filter { listing ->
                isAssiutDairutLocation(listing.governorate) && listing.categoryEnum() in MARKETPLACE_CATEGORIES
            } }
            .toUiStateFlow("available_listings")

    val conversationsState: StateFlow<UiState<List<MarketplaceConversation>>> =
        repository.observeConversations(currentUserId).toUiStateFlow("conversations")

    val notificationsState: StateFlow<UiState<List<MarketplaceNotification>>> =
        repository.observeNotifications(currentUserId).toUiStateFlow("notifications")


    val priceAlertsState: StateFlow<UiState<List<ListingPriceAlert>>> =
        repository.observePriceAlerts(currentUserId).toUiStateFlow("price_alerts")

    val openBuyerRequestsState: StateFlow<UiState<List<BuyerProductRequest>>> =
        repository.observeOpenBuyerRequests().toUiStateFlow("buyer_requests")


    val sellerVerificationState: StateFlow<UiState<SellerVerification?>> =
        repository.observeSellerVerification(currentUserId).toUiStateFlow("seller_verification")

    val rewardWalletState: StateFlow<UiState<RewardWallet?>> =
        repository.observeRewardWallet(currentUserId).toUiStateFlow("reward_wallet")

    val rewardTransactionsState: StateFlow<UiState<List<RewardTransaction>>> =
        repository.observeRewardTransactions(currentUserId).toUiStateFlow("reward_transactions")

    val auctionsState: StateFlow<UiState<List<ProductAuction>>> =
        repository.observeAuctions().toUiStateFlow("product_auctions")

    val unreadNotificationsCount: StateFlow<Int> = notificationsState
        .map { state -> (state as? UiState.Success)?.data?.count { !it.read } ?: 0 }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), 0)

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    val activeConversationMessagesState: StateFlow<UiState<List<MarketplaceMessage>>> =
        _activeConversationId.flatMapLatest { conversationId ->
            if (conversationId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeConversationMessages(conversationId)
        }.toUiStateFlow("conversation_messages")

    val myListingsState: StateFlow<UiState<List<Listing>>> =
        repository.observeMyListings(currentUserId)
            .map { listings -> listings.filter { listing ->
                listing.categoryEnum() in MARKETPLACE_CATEGORIES
            } }
            .toUiStateFlow("my_listings")

    val favoritesState: StateFlow<UiState<List<FavoriteItem>>> =
        repository.observeFavorites(currentUserId)
            .map { favorites -> favorites.filter { favorite ->
                favorite.categoryEnum() in MARKETPLACE_CATEGORIES
            } }
            .toUiStateFlow("favorites")

    val profileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).toUiStateFlow("profile")

    val savedSearchesState: StateFlow<UiState<List<SavedSearch>>> =
        repository.observeSavedSearches(currentUserId).toUiStateFlow("saved_searches")

    val myPurchasesState: StateFlow<UiState<List<Order>>> =
        repository.observeMyPurchases(currentUserId).toUiStateFlow("purchases")

    val mySalesState: StateFlow<UiState<List<Order>>> =
        repository.observeMySales(currentUserId).toUiStateFlow("sales")

    val platformConfig: StateFlow<PlatformConfig> =
        repository.observePlatformConfig()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = PlatformConfig()
            )

    val buyerOrderPins: StateFlow<Map<String, String>> =
        myPurchasesState.flatMapLatest { state ->
            val activeOrders = (state as? UiState.Success)?.data
                ?.filter {
                    it.statusEnum() == OrderStatus.PENDING ||
                        it.statusEnum() == OrderStatus.CONFIRMED
                }.orEmpty()
            if (activeOrders.isEmpty()) {
                flowOf(emptyMap())
            } else {
                combine(
                    activeOrders.map { order ->
                        repository.observeOrderProtectionPin(order.id)
                            .map { pin -> order.id to pin }
                    }
                ) { pairs ->
                    buildMap {
                        pairs.forEach { (orderId, pin) ->
                            if (!pin.isNullOrBlank()) put(orderId, pin)
                        }
                    }
                }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyMap()
        )

    val adminOrdersState: StateFlow<UiState<List<Order>>> =
        if (isAdminUser) {
            repository.observeAllOrdersForAdmin().toUiStateFlow("admin_orders")
        } else {
            MutableStateFlow(UiState.Success(emptyList()))
        }

    val adminListingsState: StateFlow<UiState<List<Listing>>> =
        if (isAdminUser) {
            repository.observeAllListingsForAdmin().toUiStateFlow("admin_listings")
        } else {
            MutableStateFlow(UiState.Success(emptyList()))
        }

    val pendingSellerVerificationsState: StateFlow<UiState<List<SellerVerification>>> =
        if (isAdminUser) {
            repository.observePendingSellerVerificationsForAdmin().toUiStateFlow("pending_seller_verifications")
        } else {
            MutableStateFlow(UiState.Success(emptyList()))
        }

    val adminOrderDisputesState: StateFlow<UiState<List<OrderDispute>>> =
        if (isAdminUser) {
            repository.observeOrderDisputesForAdmin().toUiStateFlow("admin_order_disputes")
        } else {
            MutableStateFlow(UiState.Success(emptyList()))
        }

    val adminReportsState: StateFlow<UiState<List<ListingReport>>> =
        if (isAdminUser) {
            repository.observeAllReportsForAdmin().toUiStateFlow("admin_reports")
        } else {
            MutableStateFlow(UiState.Success(emptyList()))
        }

    val adminPromoCodesState: StateFlow<UiState<List<PromoCode>>> =
        if (isAdminUser) {
            repository.observePromoCodesForAdmin().toUiStateFlow("admin_promo_codes")
        } else {
            MutableStateFlow(UiState.Success(emptyList()))
        }

    val incomingOffersState: StateFlow<UiState<List<PriceOffer>>> =
        repository.observeIncomingOffers(currentUserId).toUiStateFlow("incoming_offers")

    val mySentOffersState: StateFlow<UiState<List<PriceOffer>>> =
        repository.observeMySentOffers(currentUserId).toUiStateFlow("sent_offers")

    val allReviewsState: StateFlow<List<SellerReview>> =
        repository.observeAllReviews()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList()
            )

    val myBrokerProfileState: StateFlow<UiState<BrokerProfile?>> =
        repository.observeMyBrokerProfile(currentUserId).toUiStateFlow("my_broker_profile")

    val myBrokerOrdersState: StateFlow<UiState<List<Order>>> =
        repository.observeMyBrokerOrders(currentUserId).toUiStateFlow("my_broker_orders")

    val adminBrokersState: StateFlow<UiState<List<BrokerProfile>>> =
        if (isAdminUser) {
            repository.observeAllBrokersForAdmin().toUiStateFlow("admin_brokers")
        } else {
            MutableStateFlow(UiState.Success(emptyList()))
        }

    private val _filters = MutableStateFlow(BrowseFilters())
    val filters: StateFlow<BrowseFilters> = _filters.asStateFlow()

    val filteredListingsState: StateFlow<UiState<List<Listing>>> =
        combine(availableListingsState, _filters) { state, filter ->
            when (state) {
                is UiState.Loading -> UiState.Loading
                is UiState.Error -> state
                is UiState.Success -> {
                    val query = filter.searchQuery.trim().lowercase()
                    val filtered = state.data.filter { item ->
                        val catEnum = item.categoryEnum()
                        val matchesQuery = query.isEmpty() ||
                            item.title.lowercase().contains(query) ||
                            item.description.lowercase().contains(query) ||
                            (item.brand?.lowercase()?.contains(query) == true) ||
                            item.governorate.lowercase().contains(query) ||
                            (item.area?.lowercase()?.contains(query) == true) ||
                            item.size.lowercase().contains(query)
                        val matchesDept = when (filter.selectedDepartment) {
                            DepartmentFilter.ALL -> true
                            DepartmentFilter.WOMEN_SHOES -> catEnum == ClothingCategory.WOMEN_SHOES
                            DepartmentFilter.WOMENS_CLOTHING -> catEnum == ClothingCategory.WOMENS_CLOTHING
                            DepartmentFilter.KIDS_CLOTHING -> catEnum == ClothingCategory.KIDS_CLOTHING
                            DepartmentFilter.ACCESSORIES -> catEnum == ClothingCategory.ACCESSORIES
                            DepartmentFilter.BAGS -> catEnum == ClothingCategory.BAGS
                            DepartmentFilter.BEAUTY -> catEnum == ClothingCategory.BEAUTY
                            DepartmentFilter.WATCHES -> catEnum == ClothingCategory.WATCHES
                        }
                        val matchesCategory = filter.selectedCategory == null ||
                            catEnum == filter.selectedCategory
                        val matchesSize = filter.selectedSize == null ||
                            item.size.trim().equals(filter.selectedSize.trim(), ignoreCase = true)
                        val matchesGov = filter.selectedGovernorate == null ||
                            item.governorate.contains(filter.selectedGovernorate, ignoreCase = true) ||
                            (item.area?.contains(filter.selectedGovernorate, ignoreCase = true) == true)
                        val matchesCond = filter.selectedCondition == null ||
                            item.conditionEnum() == filter.selectedCondition
                        val matchesSeller = filter.selectedSellerId == null ||
                            item.sellerId == filter.selectedSellerId
                        val matchesFeatured = !filter.onlyFeatured || item.isFeatured()
                        val matchesMaxPrice = filter.maxPriceEgp == null || item.priceEgp <= filter.maxPriceEgp
                        matchesQuery && matchesDept && matchesCategory && matchesSize && matchesGov && matchesCond && matchesSeller && matchesFeatured && matchesMaxPrice
                    }
                    val sorted = when (filter.sortOption) {
                        SortOption.NEWEST -> filtered
                        SortOption.PRICE_LOW_HIGH -> filtered.sortedWith(
                            compareByDescending<Listing> { it.isFeatured() }.thenBy { it.priceEgp }
                        )
                        SortOption.PRICE_HIGH_LOW -> filtered.sortedWith(
                            compareByDescending<Listing> { it.isFeatured() }.thenByDescending { it.priceEgp }
                        )
                    }
                    UiState.Success(sorted)
                }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val favoriteIds: StateFlow<Set<String>> = favoritesState
        .map { state ->
            when (state) {
                is UiState.Success -> state.data.map { it.listingId }.toSet()
                else -> emptySet()
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptySet()
        )

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    init {
        viewModelScope.launch {
            var knownListingIds: Set<String>? = null
            combine(availableListingsState, savedSearchesState) { listingsUi, searchesUi ->
                val listings = (listingsUi as? UiState.Success)?.data
                val searches = (searchesUi as? UiState.Success)?.data
                if (listings == null || searches == null) null else listings to searches
            }.collect { snapshot ->
                if (snapshot == null) return@collect
                val (listings, searches) = snapshot
                val previousIds = knownListingIds
                if (previousIds != null && searches.isNotEmpty()) {
                    val newMatches = listings.count { listing ->
                        listing.id !in previousIds && searches.any { saved ->
                            val term = saved.searchTerm.trim()
                            val categoryMatches = saved.category == "ALL" ||
                                saved.category == listing.categoryEnum().name
                            val locationMatches = saved.location.isBlank() ||
                                saved.location == listing.governorate
                            val minMatches = saved.minPriceEgp == null ||
                                listing.priceEgp >= saved.minPriceEgp
                            val maxMatches = saved.maxPriceEgp == null ||
                                listing.priceEgp <= saved.maxPriceEgp
                            val sizeMatches = saved.size.isBlank() || saved.size == listing.size
                            val conditionMatches = saved.condition.isBlank() ||
                                saved.condition == listing.condition
                            val featuredMatches = !saved.onlyFeatured || listing.isFeatured()
                            val textMatches = term.isBlank() ||
                                listOf(listing.title, listing.description, listing.brand, listing.governorate, listing.area)
                                    .joinToString(" ").contains(term, ignoreCase = true)
                            categoryMatches && locationMatches && minMatches && maxMatches &&
                                sizeMatches && conditionMatches && featuredMatches && textMatches
                        }
                    }
                    if (newMatches > 0) {
                        _messages.trySend("ظهر $newMatches إعلان جديد يطابق بحثك المحفوظ.")
                    }
                }
                knownListingIds = listings.mapTo(mutableSetOf()) { it.id }
            }
        }
        viewModelScope.launch {
            combine(availableListingsState, priceAlertsState) { listingsUi, alertsUi ->
                val listings = (listingsUi as? UiState.Success)?.data
                val alerts = (alertsUi as? UiState.Success)?.data
                if (listings == null || alerts == null) null else listings to alerts
            }.collect { snapshot ->
                if (snapshot == null) return@collect
                val (listings, alerts) = snapshot
                alerts.filter { it.isActive }.forEach { alert ->
                    val listing = listings.firstOrNull { it.id == alert.listingId }
                    if (listing != null && listing.priceEgp <= alert.targetPriceEgp) {
                        repository.markPriceAlertTriggered(alert, listing.priceEgp).onSuccess {
                            _messages.trySend("السعر نزل! ${alert.listingTitle} وصل إلى ${listing.priceEgp} ج.م")
                        }.onFailure { error ->
                            Log.w(TAG, "Could not trigger price alert ${alert.id}", error)
                        }
                    }
                }
            }
        }
    }

    fun openConversation(conversationId: String?) {
        _activeConversationId.value = conversationId
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(notificationId).onFailure { error ->
                _messages.trySend(error.localizedMessage ?: "تعذر تحديث الإشعار.")
            }
        }
    }

    fun startConversation(listing: Listing, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            val result = repository.startConversation(listing, effectiveUserName())
            result.onSuccess { conversationId ->
                _activeConversationId.value = conversationId
                _messages.trySend("تم فتح المحادثة مع البائع.")
                onSuccess()
            }.onFailure { error ->
                _messages.trySend(error.localizedMessage ?: "تعذر فتح المحادثة.")
            }
        }
    }

    fun sendConversationMessage(text: String) {
        val conversationId = _activeConversationId.value ?: return
        viewModelScope.launch {
            val result = repository.sendConversationMessage(conversationId, text)
            result.onFailure { error ->
                _messages.trySend(error.localizedMessage ?: "تعذر إرسال الرسالة.")
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _filters.value = _filters.value.copy(searchQuery = query)
    }

    fun saveCurrentSearch() {
        val current = _filters.value
        val category = current.selectedCategory?.name ?: when (current.selectedDepartment) {
            DepartmentFilter.ALL -> "ALL"
            DepartmentFilter.WOMEN_SHOES -> ClothingCategory.WOMEN_SHOES.name
            DepartmentFilter.WOMENS_CLOTHING -> ClothingCategory.WOMENS_CLOTHING.name
            DepartmentFilter.KIDS_CLOTHING -> ClothingCategory.KIDS_CLOTHING.name
            DepartmentFilter.ACCESSORIES -> ClothingCategory.ACCESSORIES.name
            DepartmentFilter.BAGS -> ClothingCategory.BAGS.name
            DepartmentFilter.BEAUTY -> ClothingCategory.BEAUTY.name
            DepartmentFilter.WATCHES -> ClothingCategory.WATCHES.name
        }
        val location = current.selectedGovernorate.orEmpty()
        if (current.searchQuery.isBlank() && category == "ALL" && location.isBlank() &&
            !current.onlyFeatured && current.maxPriceEgp == null && current.selectedSize == null &&
            current.selectedCondition == null
        ) {
            _messages.trySend("اختار كلمة بحث أو فلتر واحد على الأقل.")
            return
        }
        val name = current.searchQuery.trim().takeIf { it.isNotBlank() }
            ?: current.selectedCategory?.labelAr
            ?: current.selectedDepartment.labelAr.takeIf { current.selectedDepartment != DepartmentFilter.ALL }
            ?: location.takeIf { it.isNotBlank() }
            ?: "بحث محفوظ"
        viewModelScope.launch {
            repository.saveSearch(
                name = name,
                searchTerm = current.searchQuery,
                category = category,
                location = current.selectedGovernorate,
                minPriceEgp = null,
                maxPriceEgp = current.maxPriceEgp,
                size = current.selectedSize.orEmpty(),
                condition = current.selectedCondition?.name.orEmpty(),
                onlyFeatured = current.onlyFeatured
            ).onSuccess {
                _messages.trySend("تم حفظ البحث.")
            }.onFailure { error ->
                _messages.trySend(error.localizedMessage ?: "تعذر حفظ البحث.")
            }
        }
    }

    fun applySavedSearch(search: SavedSearch) {
        val category = search.category.takeIf { it != "ALL" }?.let { ClothingCategory.fromRaw(it) }
        val department = when (category) {
            ClothingCategory.WOMEN_SHOES -> DepartmentFilter.WOMEN_SHOES
            ClothingCategory.WOMENS_CLOTHING -> DepartmentFilter.WOMENS_CLOTHING
            ClothingCategory.ACCESSORIES -> DepartmentFilter.ACCESSORIES
            ClothingCategory.BAGS, ClothingCategory.HANDBAGS, ClothingCategory.BACKPACKS, ClothingCategory.CROSSBODY -> DepartmentFilter.BAGS
            ClothingCategory.BEAUTY -> DepartmentFilter.BEAUTY
            ClothingCategory.WATCHES -> DepartmentFilter.WATCHES
            else -> DepartmentFilter.ALL
        }
        _filters.value = BrowseFilters(
            searchQuery = search.searchTerm,
            selectedDepartment = department,
            selectedCategory = category,
            selectedGovernorate = search.location.takeIf { it.isNotBlank() },
            selectedSize = search.size.takeIf { it.isNotBlank() },
            selectedCondition = ItemCondition.values().firstOrNull { it.name == search.condition },
            onlyFeatured = search.onlyFeatured,
            maxPriceEgp = search.maxPriceEgp
        )
        _messages.trySend("تم تطبيق البحث المحفوظ.")
    }

    fun deleteSavedSearch(searchId: String) {
        viewModelScope.launch {
            repository.deleteSavedSearch(searchId).onFailure { error ->
                _messages.trySend(error.localizedMessage ?: "تعذر حذف البحث.")
            }
        }
    }

    fun selectDepartment(department: DepartmentFilter) {
        val currentCat = _filters.value.selectedCategory
        val keepCat = when (department) {
            DepartmentFilter.ALL -> null
            DepartmentFilter.WOMEN_SHOES -> currentCat?.takeIf { it == ClothingCategory.WOMEN_SHOES }
            DepartmentFilter.WOMENS_CLOTHING -> currentCat?.takeIf { it == ClothingCategory.WOMENS_CLOTHING }
            DepartmentFilter.KIDS_CLOTHING -> currentCat?.takeIf { it == ClothingCategory.KIDS_CLOTHING }
            DepartmentFilter.ACCESSORIES -> currentCat?.takeIf { it == ClothingCategory.ACCESSORIES }
            DepartmentFilter.BAGS -> currentCat?.takeIf { it == ClothingCategory.BAGS }
            DepartmentFilter.BEAUTY -> currentCat?.takeIf { it == ClothingCategory.BEAUTY }
            DepartmentFilter.WATCHES -> currentCat?.takeIf { it == ClothingCategory.WATCHES }
        }
        _filters.value = _filters.value.copy(
            selectedDepartment = department,
            selectedCategory = keepCat,
            selectedSize = _filters.value.selectedSize,
            selectedCondition = _filters.value.selectedCondition
        )
    }

    fun selectCategory(category: ClothingCategory?) {
        val dept = when (category) {
            null -> DepartmentFilter.ALL
            ClothingCategory.WOMEN_SHOES -> DepartmentFilter.WOMEN_SHOES
            ClothingCategory.WOMENS_CLOTHING -> DepartmentFilter.WOMENS_CLOTHING
            ClothingCategory.ACCESSORIES -> DepartmentFilter.ACCESSORIES
            ClothingCategory.BAGS, ClothingCategory.HANDBAGS, ClothingCategory.BACKPACKS, ClothingCategory.CROSSBODY -> DepartmentFilter.BAGS
            ClothingCategory.BEAUTY -> DepartmentFilter.BEAUTY
            ClothingCategory.WATCHES -> DepartmentFilter.WATCHES
            else -> DepartmentFilter.ALL
        }
        _filters.value = _filters.value.copy(
            selectedDepartment = dept,
            selectedCategory = category,
            selectedSize = _filters.value.selectedSize,
            selectedCondition = _filters.value.selectedCondition
        )
    }

    fun selectSize(size: String?) {
        _filters.value = _filters.value.copy(selectedSize = size)
    }

    fun selectGovernorate(governorate: String?) {
        _filters.value = _filters.value.copy(selectedGovernorate = governorate)
    }

    fun selectCondition(condition: ItemCondition?) {
        _filters.value = _filters.value.copy(selectedCondition = condition)
    }

    fun selectSeller(sellerId: String?, sellerName: String?) {
        _filters.value = _filters.value.copy(
            selectedSellerId = sellerId,
            selectedSellerName = sellerName
        )
    }

    fun toggleOnlyFeatured() {
        _filters.value = _filters.value.copy(onlyFeatured = !_filters.value.onlyFeatured)
    }

    fun toggleUnder1000() {
        val next = if (_filters.value.maxPriceEgp == 1000L) null else 1000L
        _filters.value = _filters.value.copy(maxPriceEgp = next)
    }

    fun selectSortOption(sortOption: SortOption) {
        _filters.value = _filters.value.copy(sortOption = sortOption)
    }

    fun clearFilters() {
        _filters.value = BrowseFilters()
    }

    fun effectiveUserName(): String {
        val profileName = (profileState.value as? UiState.Success)?.data?.displayName
        return profileName?.takeIf { it.isNotBlank() }
            ?: currentUserDisplayName.takeIf { it.isNotBlank() }
            ?: "عضو مستعملك"
    }

    fun effectiveGovernorate(): String {
        val profileGov = (profileState.value as? UiState.Success)?.data?.governorate
        return profileGov?.takeIf { it.isNotBlank() } ?: "ملوي - المدينة"
    }

    fun effectivePhone(): String {
        val profilePhone = (profileState.value as? UiState.Success)?.data?.phone
        return profilePhone ?: ""
    }

    fun saveUserProfile(
        displayName: String,
        governorate: String,
        phone: String?,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.saveUserProfile(displayName, governorate, phone)
            _isSubmitting.value = false
            result.onSuccess {
                _messages.trySend("تم حفظ بيانات حسابك بنجاح")
                onSuccess()
            }.onFailure { err ->
                _messages.trySend(err.localizedMessage ?: "تعذر حفظ الملف الشخصي")
            }
        }
    }

    fun publishListing(
        title: String,
        description: String,
        category: ClothingCategory,
        size: String,
        condition: ItemCondition,
        brand: String?,
        governorate: String,
        area: String?,
        priceEgp: Long,
        originalPriceEgp: Long?,
        imageBase64: String?,
        isFeatured: Boolean,
        onSuccess: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val boostFee = if (isFeatured) platformConfig.value.boostFeeEgp else 0L
            val result = repository.createListing(
                sellerName = effectiveUserName(),
                title = title,
                description = description,
                category = category,
                size = size,
                condition = condition,
                brand = brand,
                governorate = governorate,
                area = area,
                priceEgp = priceEgp,
                originalPriceEgp = originalPriceEgp,
                imageBase64 = imageBase64,
                isFeatured = isFeatured,
                boostFeeEgp = boostFee
            )
            _isSubmitting.value = false
            result.onSuccess { newId ->
                _messages.trySend(
                    if (isFeatured) "تم نشر القطعة وإبرازها في المقدمة بنجاح!" else "تم نشر القطعة في المتجر بنجاح!"
                )
                onSuccess(newId)
            }.onFailure { err ->
                _messages.trySend(err.localizedMessage ?: "تعذر نشر القطعة")
            }
        }
    }

    fun updateListing(
        listingId: String,
        title: String,
        description: String,
        category: ClothingCategory,
        size: String,
        condition: ItemCondition,
        brand: String?,
        governorate: String,
        area: String?,
        priceEgp: Long,
        originalPriceEgp: Long?,
        imageBase64: String?,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.updateListing(
                listingId = listingId,
                title = title,
                description = description,
                category = category,
                size = size,
                condition = condition,
                brand = brand,
                governorate = governorate,
                area = area,
                priceEgp = priceEgp,
                originalPriceEgp = originalPriceEgp,
                imageBase64 = imageBase64
            )
            _isSubmitting.value = false
            result.onSuccess {
                _messages.trySend("تم تحديث بيانات القطعة")
                onSuccess()
            }.onFailure { err ->
                _messages.trySend(err.localizedMessage ?: "تعذر تحديث القطعة")
            }
        }
    }

    fun boostListing(listingId: String) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val fee = platformConfig.value.boostFeeEgp
            val result = repository.boostListing(listingId, fee)
            _isSubmitting.value = false
            result.onSuccess {
                _messages.trySend("تم ترقية الإعلان إلى مميز ليظهر في أعلى المتجر!")
            }.onFailure { err ->
                _messages.trySend(err.localizedMessage ?: "تعذر تمييز الإعلان")
            }
        }
    }

    fun markListingSold(listingId: String) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.updateListingStatus(listingId, ListingStatus.SOLD)
            _isSubmitting.value = false
            result.onSuccess {
                _messages.trySend("تم تحديث حالة القطعة إلى مباعة")
            }.onFailure { err ->
                _messages.trySend(err.localizedMessage ?: "تعذر تحديث حالة القطعة")
            }
        }
    }

    fun reactivateListing(listingId: String) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.updateListingStatus(listingId, ListingStatus.AVAILABLE)
            _isSubmitting.value = false
            result.onSuccess {
                _messages.trySend("تم إعادة إتاحة القطعة للبيع")
            }.onFailure { err ->
                _messages.trySend(err.localizedMessage ?: "تعذر إعادة إتاحة القطعة")
            }
        }
    }

    fun deleteListing(listingId: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.deleteListing(listingId)
            _isSubmitting.value = false
            result.onSuccess {
                _messages.trySend("تم حذف الإعلان")
                onSuccess()
            }.onFailure { err ->
                _messages.trySend(err.localizedMessage ?: "تعذر حذف الإعلان")
            }
        }
    }

    fun toggleFavorite(listing: Listing) {
        val isFav = favoriteIds.value.contains(listing.id)
        viewModelScope.launch {
            val result = repository.toggleFavorite(listing, isFav)
            result.onSuccess {
                _messages.trySend(if (isFav) "تمت الإزالة من المفضلة" else "تمت الإضافة للمفضلة")
            }.onFailure { err ->
                _messages.trySend(err.localizedMessage ?: "تعذر تحديث المفضلة")
            }
        }
    }

    fun removeFavorite(listingId: String) {
        viewModelScope.launch {
            val result = repository.removeFavoriteById(listingId)
            result.onSuccess {
                _messages.trySend("تمت الإزالة من المفضلة")
            }.onFailure { err ->
                _messages.trySend(err.localizedMessage ?: "تعذر الإزالة من المفضلة")
            }
        }
    }

    fun placeOrder(
        listing: Listing,
        buyerName: String,
        buyerPhone: String,
        governorate: String,
        address: String,
        note: String?,
        promoCode: PromoCode? = null,
        brokerProfile: BrokerProfile? = null,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.placeOrder(
                listing = listing,
                buyerName = buyerName,
                buyerPhone = buyerPhone,
                deliveryGovernorate = governorate,
                deliveryAddress = address,
                buyerNote = note,
                commissionPercent = platformConfig.value.commissionPercent,
                promoCode = promoCode,
                brokerProfile = brokerProfile
            )
            _isSubmitting.value = false
            result.onSuccess {
                _messages.trySend("تم إرسال طلبك بكود حماية خاص! راجع تبويب الطلبات")
                onSuccess()
            }.onFailure { err ->
                _messages.trySend(err.localizedMessage ?: "تعذر إتمام الطلب")
            }
        }
    }

    fun cancelOrder(orderId: String) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.cancelOrderByBuyer(orderId)
            _isSubmitting.value = false
            result.onSuccess {
                _messages.trySend("تم إلغاء الطلب")
            }.onFailure { err ->
                _messages.trySend(err.localizedMessage ?: "تعذر إلغاء الطلب")
            }
        }
    }

    fun confirmOrder(order: Order) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.confirmOrderBySeller(order)
            _isSubmitting.value = false
            result.onSuccess {
                _messages.trySend("تم تأكيد الطلب وحجز القطعة للمشتري")
            }.onFailure { err ->
                _messages.trySend(err.localizedMessage ?: "تعذر تأكيد الطلب")
            }
        }
    }

    fun deliverOrder(order: Order, submittedPin: String) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.deliverOrderBySeller(order, submittedPin)
            _isSubmitting.value = false
            result.onSuccess {
                _messages.trySend("مبروك! تم التحقق من كود الحماية وإتمام البيع بنجاح")
            }.onFailure { err ->
                val isPermissionDenied = (err as? FirebaseFirestoreException)?.code ==
                    FirebaseFirestoreException.Code.PERMISSION_DENIED
                _messages.trySend(
                    if (isPermissionDenied) {
                        "كود الحماية غير مطابق! اطلب الكود المكون من ٦ أرقام من المشتري"
                    } else {
                        err.localizedMessage ?: "تعذر تأكيد التسليم"
                    }
                )
            }
        }
    }

    fun declineOrder(order: Order) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.declineOrderBySeller(order)
            _isSubmitting.value = false
            result.onSuccess {
                _messages.trySend("تم رفض الطلب وإعادة إتاحة القطعة")
            }.onFailure { err ->
                _messages.trySend(err.localizedMessage ?: "تعذر رفض الطلب")
            }
        }
    }

    fun submitReport(
        listing: Listing,
        reason: String,
        details: String?,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.submitReport(listing, reason, details)
            _isSubmitting.value = false
            result.onSuccess {
                _messages.trySend("شكراً لحرصك! تم إرسال البلاغ للإدارة للمراجعة")
                onSuccess()
            }.onFailure { err ->
                _messages.trySend(err.localizedMessage ?: "تعذر إرسال البلاغ")
            }
        }
    }

    fun updatePlatformConfig(commissionPercent: Long, boostFeeEgp: Long) {
        if (!isAdminUser) return
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.updatePlatformConfig(commissionPercent, boostFeeEgp)
            _isSubmitting.value = false
            result.onSuccess {
                _messages.trySend("تم تحديث إعدادات الأرباح والعمولة بنجاح")
            }.onFailure { err ->
                _messages.trySend(err.localizedMessage ?: "تعذر تحديث الإعدادات")
            }
        }
    }

    fun resolveReport(reportId: String, status: ReportStatus) {
        if (!isAdminUser) return
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.resolveReport(reportId, status)
            _isSubmitting.value = false
            result.onSuccess {
                _messages.trySend("تم تحديث حالة البلاغ")
            }.onFailure { err ->
                _messages.trySend(err.localizedMessage ?: "تعذر تحديث البلاغ")
            }
        }
    }

    fun adminRemoveListing(listingId: String, reportId: String? = null) {
        if (!isAdminUser) return
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.adminRemoveListing(listingId, reportId)
            _isSubmitting.value = false
            result.onSuccess {
                _messages.trySend("تمت إزالة الإعلان المخالف بنجاح")
            }.onFailure { err ->
                _messages.trySend(err.localizedMessage ?: "تعذر إزالة الإعلان")
            }
        }
    }

    fun verifyPromoCode(rawCode: String, onResult: (PromoCode?, String?) -> Unit) {
        viewModelScope.launch {
            val result = repository.verifyPromoCode(rawCode)
            result.onSuccess { promo ->
                onResult(promo, null)
            }.onFailure { err ->
                onResult(null, err.localizedMessage ?: "كود الخصم غير صالح")
            }
        }
    }

    fun createPromoCode(rawCode: String, discountPercent: Long, onSuccess: () -> Unit = {}) {
        if (!isAdminUser) return
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.createPromoCode(rawCode, discountPercent)
            _isSubmitting.value = false
            result.onSuccess {
                _messages.trySend("تم إنشاء كود الخصم (${rawCode.trim().uppercase()}) بنجاح")
                onSuccess()
            }.onFailure { err ->
                _messages.trySend(err.localizedMessage ?: "تعذر إنشاء كود الخصم")
            }
        }
    }

    fun togglePromoCode(code: String, isActive: Boolean) {
        if (!isAdminUser) return
        viewModelScope.launch {
            val result = repository.togglePromoCode(code, isActive)
            result.onSuccess {
                _messages.trySend(if (isActive) "تم تفعيل الكود $code" else "تم إيقاف الكود $code")
            }.onFailure { err ->
                _messages.trySend(err.localizedMessage ?: "تعذر تحديث الكود")
            }
        }
    }

    fun deletePromoCode(code: String) {
        if (!isAdminUser) return
        viewModelScope.launch {
            val result = repository.deletePromoCode(code)
            result.onSuccess {
                _messages.trySend("تم حذف كود الخصم $code")
            }.onFailure { err ->
                _messages.trySend(err.localizedMessage ?: "تعذر حذف الكود")
            }
        }
    }

    fun submitPriceOffer(
        listing: Listing,
        offeredPriceEgp: Long,
        note: String?,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.submitPriceOffer(
                listing = listing,
                buyerName = effectiveUserName(),
                offeredPriceEgp = offeredPriceEgp,
                note = note
            )
            _isSubmitting.value = false
            result.onSuccess {
                _messages.trySend("تم إرسال عرض سعرك للبائع! راجع تبويب عروض الأسعار")
                onSuccess()
            }.onFailure { err ->
                _messages.trySend(err.localizedMessage ?: "تعذر إرسال عرض السعر")
            }
        }
    }

    fun acceptPriceOffer(offer: PriceOffer) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.acceptPriceOffer(offer)
            _isSubmitting.value = false
            result.onSuccess {
                _messages.trySend("تم قبول العرض وتحديث سعر القطعة إلى ${offer.offeredPriceEgp} ج.م")
            }.onFailure { err ->
                _messages.trySend(err.localizedMessage ?: "تعذر قبول العرض")
            }
        }
    }

    fun declinePriceOffer(offer: PriceOffer) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.declinePriceOffer(offer)
            _isSubmitting.value = false
            result.onSuccess {
                _messages.trySend("تم رفض عرض السعر")
            }.onFailure { err ->
                _messages.trySend(err.localizedMessage ?: "تعذر رفض العرض")
            }
        }
    }

    fun cancelPriceOffer(offerId: String) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.cancelPriceOffer(offerId)
            _isSubmitting.value = false
            result.onSuccess {
                _messages.trySend("تم سحب عرض السعر")
            }.onFailure { err ->
                _messages.trySend(err.localizedMessage ?: "تعذر سحب العرض")
            }
        }
    }

    fun submitSellerReview(
        order: Order,
        rating: Long,
        comment: String?,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.submitSellerReview(order, rating, comment)
            _isSubmitting.value = false
            result.onSuccess {
                _messages.trySend("شكراً لتقييمك! تم توثيق تقييم البائع")
                onSuccess()
            }.onFailure { err ->
                _messages.trySend(err.localizedMessage ?: "تعذر إرسال التقييم")
            }
        }
    }

    fun verifyBrokerCode(rawCode: String, onResult: (BrokerProfile?, String?) -> Unit) {
        viewModelScope.launch {
            val result = repository.verifyBrokerCode(rawCode)
            result.onSuccess { broker ->
                onResult(broker, null)
            }.onFailure { err ->
                onResult(null, err.localizedMessage ?: "كود الوسيط غير صالح")
            }
        }
    }

    fun registerOrUpdateBroker(
        existingCode: String?,
        rawDesiredCode: String,
        brokerName: String,
        phone: String,
        zone: String,
        commissionPercent: Long,
        onSuccess: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.registerOrUpdateBroker(
                existingCode = existingCode,
                rawDesiredCode = rawDesiredCode,
                brokerName = brokerName,
                phone = phone,
                zone = zone,
                commissionPercent = commissionPercent
            )
            _isSubmitting.value = false
            result.onSuccess { code ->
                _messages.trySend(
                    if (existingCode == null) "مبروك! تم تفعيل حسابك كوسيط بالعمولة بكود ($code)"
                    else "تم تحديث بيانات الوسيط بالعمولة بنجاح"
                )
                onSuccess(code)
            }.onFailure { err ->
                _messages.trySend(err.localizedMessage ?: "تعذر حفظ بيانات الوسيط")
            }
        }
    }

    fun toggleBrokerActive(code: String, isActive: Boolean) {
        viewModelScope.launch {
            val result = repository.toggleBrokerActive(code, isActive)
            result.onSuccess {
                _messages.trySend(if (isActive) "تم تفعيل كود الوسيط $code" else "تم إيقاف كود الوسيط $code")
            }.onFailure { err ->
                _messages.trySend(err.localizedMessage ?: "تعذر تحديث حالة الوسيط")
            }
        }
    }


    fun updateOrderDisputeStatus(disputeId: String, status: String) {
        if (!isAdminUser) return
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.updateOrderDisputeStatus(disputeId, status)
            _isSubmitting.value = false
            result.onSuccess {
                _messages.trySend("تم تحديث حالة شكوى الطلب")
            }.onFailure { err ->
                _messages.trySend(err.localizedMessage ?: "تعذر تحديث الشكوى")
            }
        }
    }

    fun reviewSellerVerification(sellerId: String, status: String) {
        if (!isAdminUser) return
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.reviewSellerVerification(sellerId, status)
            _isSubmitting.value = false
            result.onSuccess {
                _messages.trySend(if (status == "VERIFIED") "تم توثيق البائعة بنجاح" else "تم رفض طلب التوثيق")
            }.onFailure { err ->
                _messages.trySend(err.localizedMessage ?: "تعذر تحديث طلب التوثيق")
            }
        }
    }

    fun submitOrderDispute(order: Order, reason: String, details: String) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.submitOrderDispute(order, reason, details)
            _isSubmitting.value = false
            result.onSuccess {
                _messages.trySend("تم تسجيل شكوى الطلب وإرسالها للمراجعة")
            }.onFailure { err ->
                _messages.trySend(err.localizedMessage ?: "تعذر تسجيل الشكوى")
            }
        }
    }

    companion object {
        private const val TAG = "MarketplaceVM"
        private const val STOP_TIMEOUT_MILLIS = 5000L
    }

    // New marketplace feature actions
    fun createPriceAlert(listing: Listing, targetPriceEgp: Long, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.createPriceAlert(listing, targetPriceEgp)
            _isSubmitting.value = false
            result.onSuccess { _messages.trySend("هنبعتلك تنبيه لما السعر يوصل للحد اللي حددته."); onSuccess() }
                .onFailure { _messages.trySend(it.localizedMessage ?: "تعذر إنشاء تنبيه السعر") }
        }
    }

    fun submitProductSwap(listing: Listing, offeredListing: Listing, note: String? = null, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.submitProductSwap(listing, offeredListing, note)
            _isSubmitting.value = false
            result.onSuccess { _messages.trySend("تم إرسال طلب التبديل للبائع."); onSuccess() }
                .onFailure { _messages.trySend(it.localizedMessage ?: "تعذر إرسال طلب التبديل") }
        }
    }

    fun respondToProductSwap(swapId: String, accept: Boolean) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.respondToProductSwap(swapId, accept)
            _isSubmitting.value = false
            result.onSuccess { _messages.trySend(if (accept) "تم قبول طلب التبديل." else "تم رفض طلب التبديل.") }
                .onFailure { _messages.trySend(it.localizedMessage ?: "تعذر تحديث طلب التبديل") }
        }
    }

    fun createBuyerRequest(request: BuyerProductRequest, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.createBuyerRequest(request)
            _isSubmitting.value = false
            result.onSuccess { _messages.trySend("تم نشر طلب الشراء."); onSuccess() }
                .onFailure { _messages.trySend(it.localizedMessage ?: "تعذر نشر طلب الشراء") }
        }
    }

    fun createProductAuction(
        listing: Listing,
        startingPriceEgp: Long,
        minimumIncrementEgp: Long,
        startsAt: Timestamp,
        endsAt: Timestamp,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.createProductAuction(listing, startingPriceEgp, minimumIncrementEgp, startsAt, endsAt)
            _isSubmitting.value = false
            result.onSuccess { _messages.trySend("تم إنشاء المزاد وسيظهر في موعد بدايته."); onSuccess() }
                .onFailure { _messages.trySend(it.localizedMessage ?: "تعذر إنشاء المزاد") }
        }
    }

    fun placeAuctionBid(auction: ProductAuction, amountEgp: Long) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.placeAuctionBid(auction, amountEgp, effectiveUserName())
            _isSubmitting.value = false
            result.onSuccess { _messages.trySend("تم تسجيل مزايدتك.") }
                .onFailure { _messages.trySend(it.localizedMessage ?: "تعذر تسجيل المزايدة") }
        }
    }


    fun submitSellerVerification(documentType: String, documentReference: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.submitSellerVerification(documentType, documentReference)
            _isSubmitting.value = false
            result.onSuccess { _messages.trySend("تم استلام طلب توثيق حسابك للمراجعة."); onSuccess() }
                .onFailure { _messages.trySend(it.localizedMessage ?: "تعذر إرسال طلب التوثيق") }
        }
    }

}
