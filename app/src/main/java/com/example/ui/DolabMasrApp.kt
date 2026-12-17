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
import com.example.model.OfferStatus
import com.example.model.OrderStatus
import com.example.model.ReportStatus
import com.example.ui.screens.BrokerScreen
import com.example.ui.screens.BrowseScreen
import com.example.ui.screens.ClosetAndFavoritesScreen
import com.example.ui.screens.ListingDetailScreen
import com.example.ui.screens.OrdersScreen
import com.example.ui.screens.OwnerAdminScreen
import com.example.ui.screens.ProfileBottomSheet
import com.example.ui.screens.SellItemScreen
import com.example.ui.screens.ServicesCenterScreen
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class PlatformSection(
    val label: String,
    val icon: ImageVector,
    val testTag: String
) {
    STOREFRONT("المنصة والتصنيفات", Icons.Filled.Storefront, "nav_browse"),
    CLOSET("متجري والمفضلة", Icons.Filled.Checkroom, "nav_closet"),
    ORDERS("طلباتي", Icons.AutoMirrored.Filled.ReceiptLong, "nav_orders"),
    BROKER("وسيط بالعمولة", Icons.Filled.Handshake, "nav_broker"),
    SELL("اعرض منتجك", Icons.Filled.Add, "nav_sell"),
    SERVICES("الخدمات", Icons.Filled.AutoAwesome, "nav_services")
}

@Composable
fun DolabMasrApp(auth: FirebaseAuth = Firebase.auth) {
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
                    currentUserDisplayName = currentUser.displayName ?: "عضو دولاب مصر وملوي وديرمواس",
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
    val adminBrokersState by viewModel.adminBrokersState.collectAsStateWithLifecycle()
    val adminOrderDisputesState by viewModel.adminOrderDisputesState.collectAsStateWithLifecycle()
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
                onConfirmOrderPayment = viewModel::confirmOrderPayment,
                onMarkSellerPayout = viewModel::markSellerPayout,
                onRefundOrder = viewModel::refundOrder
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
                currentUserId = currentUser.uid,
                defaultBuyerName = viewModel.effectiveUserName(),
                defaultBuyerPhone = viewModel.effectivePhone(),
                defaultGovernorate = viewModel.effectiveGovernorate(),
                platformConfig = platformConfig,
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
                onSubmitReport = { reason, details ->
                    viewModel.submitReport(activeDetailListing, reason, details)
                },
                onVerifyPromoCode = viewModel::verifyPromoCode,
                onVerifyBrokerCode = viewModel::verifyBrokerCode,
                onSubmitOffer = { offeredPrice, offerNote ->
                    viewModel.submitPriceOffer(activeDetailListing, offeredPrice, offerNote)
                },
                onPlaceOrder = { name, phone, gov, address, note, paymentMethod, paymentReference, promoCode, brokerProfile ->
                    viewModel.placeOrder(
                        listing = activeDetailListing,
                        buyerName = name,
                        buyerPhone = phone,
                        governorate = gov,
                        address = address,
                        note = note,
                        paymentMethod = paymentMethod,
                        buyerPaymentReference = paymentReference,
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
                    onSearchChange = viewModel::updateSearchQuery,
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
            currentGovernorate = profile?.governorate ?: "أسيوط - المدينة",
            currentPhone = profile?.phone ?: "",
            myListingsCount = myListingsCount,
            myPurchasesCount = myPurchasesCount,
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
        color = Color.White,
        shadowElevation = 0.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Top Website Announcement Ribbon
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.primary)
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.VerifiedUser,
                        contentDescription = null,
                        tint = Color(0xFF5CD6B0),
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "دولاب مصر • سوق أسيوط وديروط وملوي وديرمواس الآمن",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
            }

            // Main Website Brand & Action Bar
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 1120.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onSelectSection(PlatformSection.STOREFRONT) }
                            .padding(end = 6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Checkroom,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF111111)
                            )
                            Text(
                                text = "الاستخدام لأهالي أسيوط وديروط وملوي وديرمواس فقط",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Button(
                            onClick = { onSelectSection(PlatformSection.SELL) },
                            shape = RoundedCornerShape(6.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .height(38.dp)
                                .testTag("header_sell_cta")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("اعرض قطعة", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }

                        if (isAdminUser) {
                            IconButton(
                                onClick = onOpenAdmin,
                                modifier = Modifier.testTag("admin_dashboard_button")
                            ) {
                                if (openReportsCount > 0) {
                                    BadgedBox(badge = { Badge { Text("$openReportsCount") } }) {
                                        Icon(
                                            imageVector = Icons.Filled.AdminPanelSettings,
                                            contentDescription = "لوحة المالك والأرباح",
                                            tint = MaterialTheme.colorScheme.tertiary
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.AdminPanelSettings,
                                        contentDescription = "لوحة المالك والأرباح",
                                        tint = MaterialTheme.colorScheme.tertiary
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = onOpenProfile,
                            modifier = Modifier.testTag("profile_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AccountCircle,
                                contentDescription = "حسابي",
                                tint = Color(0xFF111111),
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Website Top Horizontal Underline Navigation Tabs
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 1120.dp)
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PlatformSection.entries.forEach { section ->
                        val selected = currentSection == section
                        Column(
                            modifier = Modifier
                                .clickable { onSelectSection(section) }
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                                .padding(horizontal = 9.dp, vertical = 7.dp)
                                .testTag(section.testTag),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 2.dp, vertical = 0.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                if (section == PlatformSection.ORDERS && pendingIncomingOrdersCount > 0) {
                                    BadgedBox(badge = { Badge { Text("$pendingIncomingOrdersCount") } }) {
                                        Icon(
                                            imageVector = section.icon,
                                            contentDescription = null,
                                            tint = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = section.icon,
                                        contentDescription = null,
                                        tint = if (selected) Color(0xFF111111) else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = section.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                            Spacer(Modifier.height(7.dp))
                            Box(
                                modifier = Modifier
                                    .width(if (selected) 0.dp else 0.dp)
                                    .height(0.dp)
                                    .background(Color.Transparent)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}
