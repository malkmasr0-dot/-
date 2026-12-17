package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.MarketplaceRepository
import com.example.data.userFacingErrorMessage
import com.example.data.UiState
import com.example.analytics.DiscoveryEngine
import com.example.analytics.RecommendationContext
import com.example.model.BrokerProfile
import com.example.model.ClothingCategory
import com.example.model.FavoriteItem
import com.example.model.ItemCondition
import com.example.model.Listing
import com.example.model.ListingReport
import com.example.model.ListingStatus
import com.example.model.Order
import com.example.model.OrderDispute
import com.example.model.OrderStatus
import com.example.model.PlatformConfig
import com.example.model.PriceOffer
import com.example.model.PromoCode
import com.example.model.ReportStatus
import com.example.model.SellerReview
import com.example.model.SortOption
import com.example.model.UserProfile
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

enum class DepartmentFilter(val labelAr: String) {
    ALL("الكل"),
    SHOES("الشوزات"),
    BAGS("الشنط"),
    CLOTHING_AND_ACCESSORIES("ملابس وإكسسوارات"),
    KIDS("الأطفال"),
    FOOD("منتجات كويتية")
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
            .map { listings -> listings.filter { isAssiutDairutLocation(it.governorate) } }
            .toUiStateFlow("available_listings")

    val myListingsState: StateFlow<UiState<List<Listing>>> =
        repository.observeMyListings(currentUserId).toUiStateFlow("my_listings")

    val favoritesState: StateFlow<UiState<List<FavoriteItem>>> =
        repository.observeFavorites(currentUserId).toUiStateFlow("favorites")

    val profileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).toUiStateFlow("profile")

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
        combine(availableListingsState, _filters, favoritesState) { state, filter, favorites ->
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
                            DepartmentFilter.SHOES -> catEnum.isShoeCategory
                            DepartmentFilter.BAGS -> catEnum.isBagCategory
                            DepartmentFilter.CLOTHING_AND_ACCESSORIES -> catEnum in setOf(ClothingCategory.WOMENS_CLOTHING, ClothingCategory.MENS_CLOTHING, ClothingCategory.ACCESSORIES, ClothingCategory.WATCHES)
                            DepartmentFilter.KIDS -> catEnum == ClothingCategory.KIDS_CLOTHING || catEnum == ClothingCategory.KIDS_TOYS
                            DepartmentFilter.FOOD -> catEnum.isFoodCategory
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
                    val favoriteIds = (favorites as? UiState.Success)?.data
                        ?.map { it.listingId }
                        ?.toSet()
                        .orEmpty()
                    val favoriteListings = state.data.filter { it.id in favoriteIds }
                    fun favoritePreference(selector: (Listing) -> String): String? =
                        favoriteListings.map(selector)
                            .filter { it.isNotBlank() }
                            .groupingBy { it }
                            .eachCount()
                            .maxByOrNull { it.value }
                            ?.key
                    val recommendationContext = RecommendationContext(
                        category = filter.selectedCategory?.name ?: favoritePreference { it.category },
                        size = filter.selectedSize ?: favoritePreference { it.size },
                        governorate = filter.selectedGovernorate ?: favoritePreference { it.governorate },
                        preferredCondition = filter.selectedCondition?.name
                            ?: favoritePreference { it.condition },
                        maxBudgetEgp = filter.maxPriceEgp,
                        nowEpochMillis = System.currentTimeMillis()
                    )
                    val sorted = when (filter.sortOption) {
                        SortOption.RECOMMENDED -> DiscoveryEngine.rank(filtered, recommendationContext)
                            .map { it.listing }
                        SortOption.NEWEST -> filtered.sortedByDescending {
                            it.createdAt?.toDate()?.time ?: 0L
                        }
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

    fun updateSearchQuery(query: String) {
        _filters.value = _filters.value.copy(searchQuery = query)
    }

    fun selectDepartment(department: DepartmentFilter) {
        val currentCat = _filters.value.selectedCategory
        val keepCat = when (department) {
            DepartmentFilter.ALL -> currentCat
            DepartmentFilter.SHOES -> currentCat?.takeIf { it.isShoeCategory }
            DepartmentFilter.BAGS -> currentCat?.takeIf { it.isBagCategory }
            DepartmentFilter.CLOTHING_AND_ACCESSORIES -> currentCat?.takeIf { it in setOf(ClothingCategory.WOMENS_CLOTHING, ClothingCategory.MENS_CLOTHING, ClothingCategory.ACCESSORIES, ClothingCategory.WATCHES) }
            DepartmentFilter.KIDS -> currentCat?.takeIf { it == ClothingCategory.KIDS_CLOTHING || it == ClothingCategory.KIDS_TOYS }
            DepartmentFilter.FOOD -> currentCat?.takeIf { it.isFoodCategory }
        }
        _filters.value = _filters.value.copy(
            selectedDepartment = department,
            selectedCategory = keepCat,
            selectedSize = if (department == DepartmentFilter.FOOD) null else _filters.value.selectedSize,
            selectedCondition = if (department == DepartmentFilter.FOOD) null else _filters.value.selectedCondition
        )
    }

    fun selectCategory(category: ClothingCategory?) {
        val dept = when {
            category == null -> _filters.value.selectedDepartment
            category.isShoeCategory -> DepartmentFilter.SHOES
            category.isBagCategory -> DepartmentFilter.BAGS
            category.isFoodCategory -> DepartmentFilter.FOOD
            category != null && category in setOf(
                ClothingCategory.WOMENS_CLOTHING,
                ClothingCategory.MENS_CLOTHING,
                ClothingCategory.ACCESSORIES,
                ClothingCategory.WATCHES
            ) -> DepartmentFilter.CLOTHING_AND_ACCESSORIES
            else -> DepartmentFilter.KIDS
        }
        _filters.value = _filters.value.copy(
            selectedDepartment = dept,
            selectedCategory = category,
            selectedSize = if (category?.isFoodCategory == true) null else _filters.value.selectedSize,
            selectedCondition = if (category?.isFoodCategory == true) null else _filters.value.selectedCondition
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
            ?: "عضو دولاب مصر وملوي وديرمواس"
    }

    fun effectiveGovernorate(): String {
        val profileGov = (profileState.value as? UiState.Success)?.data?.governorate
        return profileGov?.takeIf { it.isNotBlank() } ?: "أسيوط - المدينة"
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
                _messages.trySend(userFacingErrorMessage(err, "تعذر حفظ الملف الشخصي"))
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
                _messages.trySend(userFacingErrorMessage(err, "تعذر نشر القطعة"))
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
                _messages.trySend(userFacingErrorMessage(err, "تعذر تحديث القطعة"))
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
                _messages.trySend(userFacingErrorMessage(err, "تعذر تمييز الإعلان"))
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
                _messages.trySend(userFacingErrorMessage(err, "تعذر تحديث حالة القطعة"))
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
                _messages.trySend(userFacingErrorMessage(err, "تعذر إعادة إتاحة القطعة"))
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
                _messages.trySend(userFacingErrorMessage(err, "تعذر حذف الإعلان"))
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
                _messages.trySend(userFacingErrorMessage(err, "تعذر تحديث المفضلة"))
            }
        }
    }

    fun removeFavorite(listingId: String) {
        viewModelScope.launch {
            val result = repository.removeFavoriteById(listingId)
            result.onSuccess {
                _messages.trySend("تمت الإزالة من المفضلة")
            }.onFailure { err ->
                _messages.trySend(userFacingErrorMessage(err, "تعذر الإزالة من المفضلة"))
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
        paymentMethod: String,
        buyerPaymentReference: String,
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
                paymentMethod = paymentMethod,
                buyerPaymentReference = buyerPaymentReference,
                commissionPercent = platformConfig.value.commissionPercent,
                promoCode = promoCode,
                brokerProfile = brokerProfile
            )
            _isSubmitting.value = false
            result.onSuccess {
                _messages.trySend("تم إرسال طلبك بكود حماية خاص! راجع تبويب الطلبات")
                onSuccess()
            }.onFailure { err ->
                _messages.trySend(userFacingErrorMessage(err, "تعذر إتمام الطلب"))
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
                _messages.trySend(userFacingErrorMessage(err, "تعذر إلغاء الطلب"))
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
                _messages.trySend(userFacingErrorMessage(err, "تعذر تأكيد الطلب"))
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
                        userFacingErrorMessage(err, "تعذر تأكيد التسليم")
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
                _messages.trySend(userFacingErrorMessage(err, "تعذر رفض الطلب"))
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
                _messages.trySend(userFacingErrorMessage(err, "تعذر إرسال البلاغ"))
            }
        }
    }

    fun updatePlatformConfig(commissionPercent: Long, boostFeeEgp: Long, instapayHandle: String, vodafoneCashNumber: String) {
        if (!isAdminUser) return
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.updatePlatformConfig(commissionPercent, boostFeeEgp, instapayHandle, vodafoneCashNumber)
            _isSubmitting.value = false
            result.onSuccess {
                _messages.trySend("تم تحديث إعدادات الأرباح والعمولة بنجاح")
            }.onFailure { err ->
                _messages.trySend(userFacingErrorMessage(err, "تعذر تحديث الإعدادات"))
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
                _messages.trySend(userFacingErrorMessage(err, "تعذر تحديث البلاغ"))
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
                _messages.trySend(userFacingErrorMessage(err, "تعذر إزالة الإعلان"))
            }
        }
    }

    fun verifyPromoCode(rawCode: String, onResult: (PromoCode?, String?) -> Unit) {
        viewModelScope.launch {
            val result = repository.verifyPromoCode(rawCode)
            result.onSuccess { promo ->
                onResult(promo, null)
            }.onFailure { err ->
                onResult(null, userFacingErrorMessage(err, "كود الخصم غير صالح"))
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
                _messages.trySend(userFacingErrorMessage(err, "تعذر إنشاء كود الخصم"))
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
                _messages.trySend(userFacingErrorMessage(err, "تعذر تحديث الكود"))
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
                _messages.trySend(userFacingErrorMessage(err, "تعذر حذف الكود"))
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
                _messages.trySend(userFacingErrorMessage(err, "تعذر إرسال عرض السعر"))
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
                _messages.trySend(userFacingErrorMessage(err, "تعذر قبول العرض"))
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
                _messages.trySend(userFacingErrorMessage(err, "تعذر رفض العرض"))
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
                _messages.trySend(userFacingErrorMessage(err, "تعذر سحب العرض"))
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
                _messages.trySend(userFacingErrorMessage(err, "تعذر إرسال التقييم"))
            }
        }
    }

    fun verifyBrokerCode(rawCode: String, onResult: (BrokerProfile?, String?) -> Unit) {
        viewModelScope.launch {
            val result = repository.verifyBrokerCode(rawCode)
            result.onSuccess { broker ->
                onResult(broker, null)
            }.onFailure { err ->
                onResult(null, userFacingErrorMessage(err, "كود الوسيط غير صالح"))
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
                _messages.trySend(userFacingErrorMessage(err, "تعذر حفظ بيانات الوسيط"))
            }
        }
    }

    fun toggleBrokerActive(code: String, isActive: Boolean) {
        viewModelScope.launch {
            val result = repository.toggleBrokerActive(code, isActive)
            result.onSuccess {
                _messages.trySend(if (isActive) "تم تفعيل كود الوسيط $code" else "تم إيقاف كود الوسيط $code")
            }.onFailure { err ->
                _messages.trySend(userFacingErrorMessage(err, "تعذر تحديث حالة الوسيط"))
            }
        }
    }


    fun confirmOrderPayment(orderId: String) {
        if (!isAdminUser) return
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.confirmOrderPaymentAsAdmin(orderId)
            _isSubmitting.value = false
            result.onSuccess { _messages.trySend("تم تأكيد وصول المبلغ؛ أصبح الطلب متاحاً للبائع") }
                .onFailure { err -> _messages.trySend(userFacingErrorMessage(err, "تعذر تأكيد الدفع")) }
        }
    }

    fun markSellerPayout(orderId: String, reference: String) {
        if (!isAdminUser) return
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.markSellerPayoutAsAdmin(orderId, reference)
            _isSubmitting.value = false
            result.onSuccess { _messages.trySend("تم تسجيل تحويل مستحقات البائع") }
                .onFailure { err -> _messages.trySend(userFacingErrorMessage(err, "تعذر تسجيل التحويل")) }
        }
    }

    fun refundOrder(orderId: String, reference: String) {
        if (!isAdminUser) return
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.refundOrderAsAdmin(orderId, reference)
            _isSubmitting.value = false
            result.onSuccess { _messages.trySend("تم تسجيل رد المبلغ وإلغاء الطلب") }
                .onFailure { err -> _messages.trySend(userFacingErrorMessage(err, "تعذر تسجيل رد المبلغ")) }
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
                _messages.trySend(userFacingErrorMessage(err, "تعذر تحديث الشكوى"))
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
                _messages.trySend(userFacingErrorMessage(err, "تعذر تسجيل الشكوى"))
            }
        }
    }

    companion object {
        private const val TAG = "MarketplaceVM"
        private const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
