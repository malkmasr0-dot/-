package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.AuthScreen
import com.example.auth.signOutUser
import com.example.data.MarketplaceRepository
import com.example.data.UiState
import com.example.model.ClothingCategory
import com.example.model.Listing
import com.example.model.ListingStatus
import com.google.firebase.Timestamp
import java.util.Date
import com.example.model.OfferStatus
import com.example.model.OrderStatus
import com.example.model.ReportStatus
import com.example.ui.screens.BrokerScreen
import com.example.ui.screens.BrowseScreen
import com.example.ui.screens.ClosetAndFavoritesScreen
import com.example.ui.screens.ListingDetailScreen
import com.example.ui.screens.MessagesScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.OrdersScreen
import com.example.ui.screens.OwnerAdminScreen
import com.example.ui.screens.ProfileBottomSheet
import com.example.ui.screens.SellItemScreen
import com.example.ui.screens.ServicesCenterScreen
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore

private enum class PlatformSection(
    val label: String,
    val icon: ImageVector,
    val testTag: String
) {
    STOREFRONT("المنصة والتصنيفات", Icons.Filled.Storefront, "nav_browse"),
    CLOSET("متجري والمفضلة", Icons.Filled.Checkroom, "nav_closet"),
    ORDERS("طلباتي", Icons.AutoMirrored.Filled.ReceiptLong, "nav_orders"),
    MESSAGES("المحادثات", Icons.Filled.ChatBubbleOutline, "nav_messages"),
    NOTIFICATIONS("الإشعارات", Icons.Filled.Notifications, "nav_notifications"),
    BROKER("وسيط بالعمولة", Icons.Filled.Handshake, "nav_broker"),
    SELL("اعرض منتجك", Icons.Filled.Add, "nav_sell"),
    SERVICES("الخدمات", Icons.Filled.AutoAwesome, "nav_services")
}

@Composable
fun DolabMasrApp(auth: FirebaseAuth = FirebaseAuth.getInstance()) {
    var currentUser by remember { mutableStateOf(auth.currentUser) }
    var pendingLandingCategory by remember { mutableStateOf<ClothingCategory?>(null) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { chosenCategory ->
                pendingLandingCategory = chosenCategory
                currentUser = auth.currentUser
            }
        )
    } else {
        key(user.uid) {
            AuthenticatedPlatformShell(
                currentUser = user,
                initialCategory = pendingLandingCategory
            )
        }
    }
}

@Composable
private fun AuthenticatedPlatformShell(
    currentUser: FirebaseUser,
    initialCategory: ClothingCategory? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManagerLazy = remember(context) { lazy { CredentialManager.create(context) } }

    val isAdminUser = remember(currentUser.email, currentUser.isEmailVerified) {
        currentUser.email == "malkmasr0@gmail.com" && currentUser.isEmailVerified
    }

    val viewModel: MarketplaceViewModel = viewModel(
        key = "${currentUser.uid}_$isAdminUser",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MarketplaceViewModel(
                    repository = MarketplaceRepository(db),
                    currentUserId = currentUser.uid,
                    currentUserDisplayName = currentUser.displayName ?: "عضو مستعملك",
                    isAdminUser = isAdminUser
                )
            }
        }
    )

    val availableListingsState by viewModel.availableListingsState.collectAsStateWithLifecycle()
    val filteredListingsState by viewModel.filteredListingsState.collectAsStateWithLifecycle()
    val myListingsState by viewModel.myListingsState.collectAsStateWithLifecycle()
    val favoritesState by viewModel.favoritesState.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val savedSearchesState by viewModel.savedSearchesState.collectAsStateWithLifecycle()
    val purchasesState by viewModel.myPurchasesState.collectAsStateWithLifecycle()
    val salesState by viewModel.mySalesState.collectAsStateWithLifecycle()
    val buyerOrderPins by viewModel.buyerOrderPins.collectAsStateWithLifecycle()
    val platformConfig by viewModel.platformConfig.collectAsStateWithLifecycle()
    val adminOrdersState by viewModel.adminOrdersState.collectAsStateWithLifecycle()
    val adminListingsState by viewModel.adminListingsState.collectAsStateWithLifecycle()
    val adminReportsState by viewModel.adminReportsState.collectAsStateWithLifecycle()
    val adminPromoCodesState by viewModel.adminPromoCodesState.collectAsStateWithLifecycle()
    val incomingOffersState by viewModel.incomingOffersState.collectAsStateWithLifecycle()
    val mySentOffersState by viewModel.mySentOffersState.collectAsStateWithLifecycle()
    val allReviews by viewModel.allReviewsState.collectAsStateWithLifecycle()
    val myBrokerProfileState by viewModel.myBrokerProfileState.collectAsStateWithLifecycle()
    val myBrokerOrdersState by viewModel.myBrokerOrdersState.collectAsStateWithLifecycle()
    val conversationsState by viewModel.conversationsState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val auctionsState by viewModel.auctionsState.collectAsStateWithLifecycle()
    val openBuyerRequestsState by viewModel.openBuyerRequestsState.collectAsStateWithLifecycle()
    val sellerVerificationState by viewModel.sellerVerificationState.collectAsStateWithLifecycle()
    val rewardWalletState by viewModel.rewardWalletState.collectAsStateWithLifecycle()
    val unreadNotificationsCount by viewModel.unreadNotificationsCount.collectAsStateWithLifecycle()
    val activeConversationId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val activeConversationMessagesState by viewModel.activeConversationMessagesState.collectAsStateWithLifecycle()
    val adminBrokersState by viewModel.adminBrokersState.collectAsStateWithLifecycle()
    val adminOrderDisputesState by viewModel.adminOrderDisputesState.collectAsStateWithLifecycle()
    val pendingSellerVerificationsState by viewModel.pendingSellerVerificationsState.collectAsStateWithLifecycle()
    val filters by viewModel.filters.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(initialCategory) {
        if (initialCategory != null) {
            viewModel.selectCategory(initialCategory)
        }
    }
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    var currentSection by remember { mutableStateOf(PlatformSection.STOREFRONT) }
    var selectedListing by remember { mutableStateOf<Listing?>(null) }
    var editingListing by remember { mutableStateOf<Listing?>(null) }
    var showProfileSheet by remember { mutableStateOf(false) }
    var showAdminDashboard by remember { mutableStateOf(false) }

    val allLiveListings = remember(availableListingsState, myListingsState) {
        val avail = (availableListingsState as? UiState.Success)?.data.orEmpty()
        val mine = (myListingsState as? UiState.Success)?.data.orEmpty()
        (mine + avail).distinctBy { it.id }
    }
    val activeDetailListing = selectedListing?.let { sel ->
        allLiveListings.firstOrNull { it.id == sel.id } ?: sel
    }

    val pendingIncomingOrdersCount = remember(salesState) {
        (salesState as? UiState.Success)?.data?.count {
            it.statusEnum() == OrderStatus.PENDING
        } ?: 0
    }
    val pendingIncomingOffersCount = remember(incomingOffersState) {
        (incomingOffersState as? UiState.Success)?.data?.count {
            it.statusEnum() == OfferStatus.PENDING
        } ?: 0
    }
    val reviewedOrderIds = remember(allReviews, currentUser.uid) {
        allReviews.filter { it.buyerId == currentUser.uid }.map { it.orderId }.toSet()
    }
    val openReportsCount = remember(adminReportsState) {
        (adminReportsState as? UiState.Success)?.data?.count {
            it.statusEnum() == ReportStatus.OPEN
        } ?: 0
    }

    when {
        showAdminDashboard && isAdminUser -> {
            OwnerAdminScreen(
                platformConfig = platformConfig,
                ordersState = adminOrdersState,
                listingsState = adminListingsState,
                reportsState = adminReportsState,
                promoCodesState = adminPromoCodesState,
                brokersState = adminBrokersState,
                orderDisputesState = adminOrderDisputesState,
                sellerVerificationsState = pendingSellerVerificationsState,
                isSubmitting = isSubmitting,
                onBack = { showAdminDashboard = false },
                onUpdateConfig = viewModel::updatePlatformConfig,
                onCreatePromoCode = viewModel::createPromoCode,
                onTogglePromoCode = viewModel::togglePromoCode,
                onDeletePromoCode = viewModel::deletePromoCode,
                onToggleBrokerActive = viewModel::toggleBrokerActive,
                onRemoveListing = viewModel::adminRemoveListing,
                onResolveReport = viewModel::resolveReport,
                onResolveOrderDispute = viewModel::updateOrderDisputeStatus,
                onReviewSellerVerification = viewModel::reviewSellerVerification
            )
            return
        }

        editingListing != null -> {
            val toEdit = editingListing!!
            SellItemScreen(
                existingListing = toEdit,
                defaultGovernorate = viewModel.effectiveGovernorate(),
                commissionPercent = platformConfig.commissionPercent,
                boostFeeEgp = platformConfig.boostFeeEgp,
                availableListings = (availableListingsState as? UiState.Success)?.data.orEmpty(),
                isSubmitting = isSubmitting,
                onCancelEdit = { editingListing = null },
                onSubmit = { title, desc, cat, size, cond, brand, gov, area, price, origPrice, img, _ ->
                    viewModel.updateListing(
                        listingId = toEdit.id,
                        title = title,
                        description = desc,
                        category = cat,
                        size = size,
                        condition = cond,
                        brand = brand,
                        governorate = gov,
                        area = area,
                        priceEgp = price,
                        originalPriceEgp = origPrice,
                        imageBase64 = img,
                        onSuccess = {
                            editingListing = null
                            selectedListing = null
                        }
                    )
                }
            )
            return
        }

        activeDetailListing != null -> {
            val sellerReviews = remember(allReviews, activeDetailListing.sellerId) {
                allReviews.filter { it.sellerId == activeDetailListing.sellerId }
            }
            val sellerAvgRating = remember(sellerReviews) {
                if (sellerReviews.isEmpty()) null else sellerReviews.map { it.rating }.average()
            }
            ListingDetailScreen(
                listing = activeDetailListing,
                ownAvailableListings = (myListingsState as? UiState.Success)?.data.orEmpty().filter { it.statusEnum() == ListingStatus.AVAILABLE },
                currentUserId = currentUser.uid,
                defaultBuyerName = viewModel.effectiveUserName(),
                defaultBuyerPhone = viewModel.effectivePhone(),
                defaultGovernorate = viewModel.effectiveGovernorate(),
                boostFeeEgp = platformConfig.boostFeeEgp,
                sellerAverageRating = sellerAvgRating,
                sellerReviewsCount = sellerReviews.size,
                activeBrokerProfile = (myBrokerProfileState as? UiState.Success)?.data,
                isFavorite = favoriteIds.contains(activeDetailListing.id),
                isSubmitting = isSubmitting,
                onBack = { selectedListing = null },
                onToggleFavorite = { viewModel.toggleFavorite(activeDetailListing) },
                onEditListing = { editingListing = activeDetailListing },
                onBoostListing = { viewModel.boostListing(activeDetailListing.id) },
                onMarkSold = {
                    viewModel.markListingSold(activeDetailListing.id)
                    selectedListing = null
                },
                onDeleteListing = {
                    viewModel.deleteListing(activeDetailListing.id) {
                        selectedListing = null
                    }
                },
                onVisitSellerStore = { sellerId, sellerName ->
                    viewModel.selectSeller(sellerId, sellerName)
                    selectedListing = null
                    currentSection = PlatformSection.STOREFRONT
                },
                onMessageSeller = {
                    viewModel.startConversation(activeDetailListing) {
                        selectedListing = null
                        currentSection = PlatformSection.MESSAGES
                    }
                },
                onSubmitReport = { reason, details ->
                    viewModel.submitReport(activeDetailListing, reason, details)
                },
                onVerifyPromoCode = viewModel::verifyPromoCode,
                onVerifyBrokerCode = viewModel::verifyBrokerCode,
                onSubmitOffer = { offeredPrice, offerNote ->
                    viewModel.submitPriceOffer(activeDetailListing, offeredPrice, offerNote)
                },
                onCreatePriceAlert = { targetPrice -> viewModel.createPriceAlert(activeDetailListing, targetPrice) },
                onSubmitSwap = { offeredListing, note -> viewModel.submitProductSwap(activeDetailListing, offeredListing, note) },
                onCreateAuction = { startingPrice, increment, durationHours ->
                    val startsAt = Timestamp.now()
                    val endsAt = Timestamp(Date(System.currentTimeMillis() + durationHours * 60L * 60L * 1000L))
                    viewModel.createProductAuction(
                        listing = activeDetailListing,
                        startingPriceEgp = startingPrice,
                        minimumIncrementEgp = increment,
                        startsAt = startsAt,
                        endsAt = endsAt
                    )
                },
                onPlaceOrder = { name, phone, gov, address, note, promoCode, brokerProfile ->
                    viewModel.placeOrder(
                        listing = activeDetailListing,
                        buyerName = name,
                        buyerPhone = phone,
                        governorate = gov,
                        address = address,
                        note = note,
                        promoCode = promoCode,
                        brokerProfile = brokerProfile,
                        onSuccess = {
                            selectedListing = null
                            currentSection = PlatformSection.ORDERS
                        }
                    )
                }
            )
            return
        }
    }

    // Return to storefront from sub-sections via hardware back button
    if (currentSection != PlatformSection.STOREFRONT) {
        BackHandler { currentSection = PlatformSection.STOREFRONT }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            PlatformBottomNavigation(
                currentSection = currentSection,
                onSelectSection = { currentSection = it },
                onOpenProfile = { showProfileSheet = true },
                unreadNotificationsCount = unreadNotificationsCount
            )
        },
        topBar = {
            PlatformWebHeader(
                currentSection = currentSection,
                pendingIncomingOrdersCount = pendingIncomingOrdersCount + pendingIncomingOffersCount,
                isAdminUser = isAdminUser,
                openReportsCount = openReportsCount,
                onSelectSection = { currentSection = it },
                onOpenAdmin = { showAdminDashboard = true },
                onOpenProfile = { showProfileSheet = true }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentSection) {
                PlatformSection.STOREFRONT -> BrowseScreen(
                    listingsState = filteredListingsState,
                    allAvailableListings = (availableListingsState as? UiState.Success)?.data.orEmpty(),
                    filters = filters,
                    favoriteIds = favoriteIds,
                    savedSearches = (savedSearchesState as? UiState.Success)?.data.orEmpty(),
                    onSearchChange = viewModel::updateSearchQuery,
                    onSaveSearch = viewModel::saveCurrentSearch,
                    onApplySavedSearch = viewModel::applySavedSearch,
                    onDeleteSavedSearch = viewModel::deleteSavedSearch,
                    onDepartmentSelect = viewModel::selectDepartment,
                    onCategorySelect = viewModel::selectCategory,
                    onSizeSelect = viewModel::selectSize,
                    onGovernorateSelect = viewModel::selectGovernorate,
                    onConditionSelect = viewModel::selectCondition,
                    onSellerSelect = viewModel::selectSeller,
                    onToggleFeatured = viewModel::toggleOnlyFeatured,
                    onToggleUnder1000 = viewModel::toggleUnder1000,
                    onSortSelect = viewModel::selectSortOption,
                    onClearFilters = viewModel::clearFilters,
                    onListingClick = { selectedListing = it },
                    onToggleFavorite = viewModel::toggleFavorite,
                    onSellClick = { currentSection = PlatformSection.SELL }
                )

                PlatformSection.SELL -> SellItemScreen(
                    existingListing = null,
                    defaultGovernorate = viewModel.effectiveGovernorate(),
                    commissionPercent = platformConfig.commissionPercent,
                    boostFeeEgp = platformConfig.boostFeeEgp,
                    availableListings = (availableListingsState as? UiState.Success)?.data.orEmpty(),
                    isSubmitting = isSubmitting,
                    onSubmit = { title, desc, cat, size, cond, brand, gov, area, price, origPrice, img, isFeatured ->
                        viewModel.publishListing(
                            title = title,
                            description = desc,
                            category = cat,
                            size = size,
                            condition = cond,
                            brand = brand,
                            governorate = gov,
                            area = area,
                            priceEgp = price,
                            originalPriceEgp = origPrice,
                            imageBase64 = img,
                            isFeatured = isFeatured,
                            onSuccess = {
                                currentSection = PlatformSection.CLOSET
                            }
                        )
                    }
                )

                PlatformSection.CLOSET -> ClosetAndFavoritesScreen(
                    myListingsState = myListingsState,
                    favoritesState = favoritesState,
                    availableListings = (availableListingsState as? UiState.Success)?.data.orEmpty(),
                    boostFeeEgp = platformConfig.boostFeeEgp,
                    onListingClick = { selectedListing = it },
                    onEditListing = { editingListing = it },
                    onBoostListing = viewModel::boostListing,
                    onMarkSold = viewModel::markListingSold,
                    onReactivateListing = viewModel::reactivateListing,
                    onDeleteListing = { viewModel.deleteListing(it) },
                    onRemoveFavorite = viewModel::removeFavorite,
                    onGoToSell = { currentSection = PlatformSection.SELL },
                    onGoToBrowse = { currentSection = PlatformSection.STOREFRONT }
                )

                PlatformSection.MESSAGES -> MessagesScreen(
                    conversationsState = conversationsState,
                    messagesState = activeConversationMessagesState,
                    activeConversationId = activeConversationId,
                    currentUserId = currentUser.uid,
                    onOpenConversation = viewModel::openConversation,
                    onSendMessage = viewModel::sendConversationMessage
                )

                PlatformSection.NOTIFICATIONS -> NotificationsScreen(
                    notificationsState = notificationsState,
                    onOpenNotification = { notification ->
                        viewModel.markNotificationRead(notification.id)
                        if (notification.conversationId.isNotBlank()) {
                            viewModel.openConversation(notification.conversationId)
                            currentSection = PlatformSection.MESSAGES
                        }
                        else if (!notification.listingId.isNullOrBlank()) {
                            allLiveListings.firstOrNull { it.id == notification.listingId }?.let { listing ->
                                selectedListing = listing
                            }
                        }
                    }
                )

                PlatformSection.ORDERS -> OrdersScreen(
                    purchasesState = purchasesState,
                    salesState = salesState,
                    incomingOffersState = incomingOffersState,
                    sentOffersState = mySentOffersState,
                    reviewedOrderIds = reviewedOrderIds,
                    buyerOrderPins = buyerOrderPins,
                    isSubmitting = isSubmitting,
                    onCancelOrder = viewModel::cancelOrder,
                    onConfirmOrder = viewModel::confirmOrder,
                    onDeliverOrder = viewModel::deliverOrder,
                    onDeclineOrder = viewModel::declineOrder,
                    onAcceptOffer = viewModel::acceptPriceOffer,
                    onDeclineOffer = viewModel::declinePriceOffer,
                    onCancelOffer = viewModel::cancelPriceOffer,
                    onSubmitReview = viewModel::submitSellerReview,
                    onGoToBrowse = { currentSection = PlatformSection.STOREFRONT }
                )

                PlatformSection.SERVICES -> ServicesCenterScreen(
                    allListings = allLiveListings,
                    myListings = (myListingsState as? UiState.Success)?.data.orEmpty(),
                    mySales = (salesState as? UiState.Success)?.data.orEmpty(),
                    myPurchases = (purchasesState as? UiState.Success)?.data.orEmpty(),
                    auctions = (auctionsState as? UiState.Success)?.data.orEmpty(),
                    openBuyerRequests = (openBuyerRequestsState as? UiState.Success)?.data.orEmpty(),
                    defaultBuyerName = viewModel.effectiveUserName(),
                    onCreateBuyerRequest = { request -> viewModel.createBuyerRequest(request) },
                    currentUserId = currentUser.uid,
                    onPlaceAuctionBid = viewModel::placeAuctionBid,
                    onListingClick = { selectedListing = it },
                    onSellClick = { currentSection = PlatformSection.SELL },
                    onSubmitOrderDispute = viewModel::submitOrderDispute
                )

                PlatformSection.BROKER -> BrokerScreen(
                    brokerProfileState = myBrokerProfileState,
                    brokerOrdersState = myBrokerOrdersState,
                    availableListings = (availableListingsState as? UiState.Success)?.data.orEmpty(),
                    currentUserId = currentUser.uid,
                    defaultName = viewModel.effectiveUserName(),
                    defaultPhone = viewModel.effectivePhone(),
                    isSubmitting = isSubmitting,
                    onRegisterOrUpdateBroker = { existingCode, rawDesiredCode, brokerName, phone, zone, commissionPercent ->
                        viewModel.registerOrUpdateBroker(
                            existingCode = existingCode,
                            rawDesiredCode = rawDesiredCode,
                            brokerName = brokerName,
                            phone = phone,
                            zone = zone,
                            commissionPercent = commissionPercent
                        )
                    },
                    onToggleBrokerActive = viewModel::toggleBrokerActive,
                    onListingClick = { selectedListing = it }
                )
            }
        }
    }

    if (showProfileSheet) {
        val profile = (profileState as? UiState.Success)?.data
        val myListingsCount = (myListingsState as? UiState.Success)?.data?.size ?: 0
        val myPurchasesCount = (purchasesState as? UiState.Success)?.data?.size ?: 0

        ProfileBottomSheet(
            userEmail = currentUser.email,
            currentName = profile?.displayName ?: viewModel.effectiveUserName(),
            currentGovernorate = profile?.governorate ?: "ملوي - المدينة",
            currentPhone = profile?.phone ?: "",
            myListingsCount = myListingsCount,
            myPurchasesCount = myPurchasesCount,
            sellerVerification = (sellerVerificationState as? UiState.Success)?.data,
            rewardWallet = (rewardWalletState as? UiState.Success)?.data,
            onSubmitSellerVerification = { type, reference -> viewModel.submitSellerVerification(type, reference) },
            isAdminUser = isAdminUser,
            isSubmitting = isSubmitting,
            onDismiss = { showProfileSheet = false },
            onOpenAdminDashboard = {
                showProfileSheet = false
                showAdminDashboard = true
            },
            onOpenBrokerDashboard = {
                showProfileSheet = false
                currentSection = PlatformSection.BROKER
            },
            onSaveProfile = { name, gov, phone ->
                viewModel.saveUserProfile(name, gov, phone) {
                    showProfileSheet = false
                }
            },
            onSignOut = {
                showProfileSheet = false
                signOutUser(credentialManagerLazy.value, scope)
            }
        )
    }
}

@Composable
private fun PlatformWebHeader(
    currentSection: PlatformSection,
    pendingIncomingOrdersCount: Int,
    isAdminUser: Boolean,
    openReportsCount: Int,
    onSelectSection: (PlatformSection) -> Unit,
    onOpenAdmin: () -> Unit,
    onOpenProfile: () -> Unit
) {
    Surface(
        color = Color(0xFFFFF8FC),
        shadowElevation = 3.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = onOpenProfile, modifier = Modifier.testTag("profile_button")) {
                Icon(Icons.Filled.AccountCircle, contentDescription = "حسابي", tint = MaterialTheme.colorScheme.primary)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "مستعملك",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFFC51C83)
                )
                Text(
                    text = "بيع • اشتري • بكل سهولة",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF76516B)
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isAdminUser) {
                    IconButton(onClick = onOpenAdmin, modifier = Modifier.testTag("admin_dashboard_button")) {
                        BadgedBox(badge = { if (openReportsCount > 0) Badge { Text("$openReportsCount") } }) {
                            Icon(Icons.Filled.AdminPanelSettings, contentDescription = "لوحة المالك", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                } else {
                    IconButton(onClick = { onSelectSection(PlatformSection.BROKER) }) {
                        Icon(Icons.Filled.Handshake, contentDescription = "الوساطة", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@Composable
private fun PlatformBottomNavigation(
    currentSection: PlatformSection,
    onSelectSection: (PlatformSection) -> Unit,
    onOpenProfile: () -> Unit,
    unreadNotificationsCount: Int
) {
    Surface(
        color = Color(0xFFFFFCFE),
        shadowElevation = 12.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            @Composable
            fun NavItem(section: PlatformSection, label: String, icon: ImageVector, badgeCount: Int = 0) {
                val selected = currentSection == section
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectSection(section) }
                        .padding(vertical = 5.dp)
                        .testTag(section.testTag),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    BadgedBox(badge = { if (badgeCount > 0) Badge { Text(if (badgeCount > 9) "9+" else "$badgeCount") } }) {
                        Icon(icon, contentDescription = label, tint = if (selected) Color(0xFFC51C83) else Color(0xFF927B8C), modifier = Modifier.size(21.dp))
                    }
                    Text(label, style = MaterialTheme.typography.labelSmall, color = if (selected) Color(0xFFC51C83) else Color(0xFF806D7B), fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                }
            }
            NavItem(PlatformSection.STOREFRONT, "الرئيسية", Icons.Filled.Storefront)
            NavItem(PlatformSection.CLOSET, "المفضلة", Icons.Filled.Checkroom)
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .clickable { onSelectSection(PlatformSection.SELL) }
                        .testTag("nav_sell"),
                    color = Color(0xFFD91B8B),
                    shadowElevation = 5.dp,
                    shape = CircleShape
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Add, contentDescription = "إضافة إعلان", tint = Color.White, modifier = Modifier.size(30.dp))
                    }
                }
            }
            NavItem(PlatformSection.MESSAGES, "المحادثات", Icons.Filled.ChatBubbleOutline)
            NavItem(PlatformSection.NOTIFICATIONS, "الإشعارات", Icons.Filled.Notifications, unreadNotificationsCount)
            NavItem(PlatformSection.ORDERS, "طلباتي", Icons.AutoMirrored.Filled.ReceiptLong)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenProfile)
                    .padding(vertical = 5.dp)
                    .testTag("nav_profile"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Icon(Icons.Filled.AccountCircle, contentDescription = "حسابي", tint = Color(0xFF927B8C), modifier = Modifier.size(21.dp))
                Text("حسابي", style = MaterialTheme.typography.labelSmall, color = Color(0xFF806D7B))
            }
        }
    }
}
