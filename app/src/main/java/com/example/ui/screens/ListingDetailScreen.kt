package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.model.ASSIUT_DAIRUT_LOCATIONS
import com.example.model.ASSIUT_DAIRUT_MEETING_SPOTS
import com.example.model.BrokerProfile
import com.example.model.Listing
import com.example.model.ListingStatus
import com.example.model.PromoCode
import com.example.model.REPORT_REASONS
import com.example.ui.components.GarmentArtwork
import com.example.util.formatEgp
import com.example.util.shareListingAsBrokerPost
import com.example.util.shareListingMarketingPost

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ListingDetailScreen(
    listing: Listing,
    ownAvailableListings: List<Listing> = emptyList(),
    currentUserId: String,
    defaultBuyerName: String,
    defaultBuyerPhone: String,
    defaultGovernorate: String,
    boostFeeEgp: Long = 35L,
    sellerAverageRating: Double? = null,
    sellerReviewsCount: Int = 0,
    activeBrokerProfile: BrokerProfile? = null,
    isFavorite: Boolean,
    isSubmitting: Boolean,
    onBack: () -> Unit,
    onToggleFavorite: () -> Unit,
    onEditListing: () -> Unit,
    onBoostListing: () -> Unit,
    onMarkSold: () -> Unit,
    onDeleteListing: () -> Unit,
    onVisitSellerStore: (sellerId: String, sellerName: String) -> Unit,
    onMessageSeller: () -> Unit,
    onSubmitReport: (reason: String, details: String?) -> Unit,
    onVerifyPromoCode: (rawCode: String, onResult: (PromoCode?, String?) -> Unit) -> Unit,
    onVerifyBrokerCode: (rawCode: String, onResult: (BrokerProfile?, String?) -> Unit) -> Unit,
    onSubmitOffer: (offeredPriceEgp: Long, note: String?) -> Unit,
    onCreatePriceAlert: (targetPriceEgp: Long) -> Unit = {},
    onSubmitSwap: (offeredListing: Listing, note: String?) -> Unit = { _, _ -> },
    onCreateAuction: (startingPriceEgp: Long, minimumIncrementEgp: Long, durationHours: Long) -> Unit = { _, _, _ -> },
    onPlaceOrder: (
        buyerName: String,
        buyerPhone: String,
        governorate: String,
        address: String,
        note: String?,
        promoCode: PromoCode?,
        brokerProfile: BrokerProfile?
    ) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current
    val isOwner = listing.sellerId == currentUserId
    val status = listing.statusEnum()
    val isKuwaitiProduct = listing.categoryEnum() == com.example.model.ClothingCategory.KUWAITI_PRODUCTS
    var showCheckoutSheet by remember { mutableStateOf(false) }
    var showOfferDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var showPriceAlertDialog by remember { mutableStateOf(false) }
    var showSwapDialog by remember { mutableStateOf(false) }
    var showAuctionDialog by remember { mutableStateOf(false) }
    var selectedSwapListingId by remember(ownAvailableListings) { mutableStateOf(ownAvailableListings.firstOrNull()?.id.orEmpty()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("تفاصيل القطعة", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("detail_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "رجوع"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { shareListingMarketingPost(context, listing) },
                        modifier = Modifier.testTag("detail_share_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = "تسويق ومشاركة المنتج",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (!isOwner) {
                        IconButton(
                            onClick = onMessageSeller,
                            modifier = Modifier.testTag("detail_message_seller_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ChatBubbleOutline,
                                contentDescription = "راسل البائع",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = { showReportDialog = true },
                            modifier = Modifier.testTag("detail_report_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Flag,
                                contentDescription = "إبلاغ عن إعلان",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = onToggleFavorite,
                            modifier = Modifier.testTag("detail_favorite_button")
                        ) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = if (isFavorite) "إزالة من المفضلة" else "إضافة للمفضلة",
                                tint = if (isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 4.dp,
                shadowElevation = 6.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (isOwner && status == ListingStatus.AVAILABLE) {
                        OutlinedButton(
                            onClick = { showAuctionDialog = true },
                            enabled = !isSubmitting,
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) { Text("🔨 حوّلي الإعلان لمزاد") }
                    }

                    if (isOwner) {
                        Row(
                            modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (status != ListingStatus.SOLD) {
                                OutlinedButton(
                                    onClick = onEditListing,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("edit_listing_button")
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("تعديل")
                                }
                                Button(
                                    onClick = onMarkSold,
                                    enabled = !isSubmitting,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(50.dp)
                                        .testTag("mark_sold_button")
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("تم البيع")
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { showDeleteConfirm = true },
                                    colors = ButtonDefaults.outlinedButtonColors(
                                        contentColor = MaterialTheme.colorScheme.error
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().height(50.dp)
                                ) {
                                    Icon(Icons.Filled.Delete, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("حذف الإعلان")
                                }
                            }
                        }
                    } else {
                        if (status == ListingStatus.AVAILABLE) {
                            Row(
                                modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { showOfferDialog = true },
                                    enabled = !isSubmitting && listing.priceEgp > 10L,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(0.95f)
                                        .height(52.dp)
                                        .testTag("make_offer_button")
                                ) {
                                    Icon(Icons.Filled.LocalOffer, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("اعرض سعرك", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                                Button(
                                    onClick = { showCheckoutSheet = true },
                                    enabled = !isSubmitting,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1.35f)
                                        .height(52.dp)
                                        .testTag("order_now_button")
                                ) {
                                    Icon(Icons.Filled.ShoppingBag, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "اطلب • ${formatEgp(listing.priceEgp)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        } else {
                            Button(
                                onClick = {},
                                enabled = false,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .widthIn(max = 600.dp)
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("order_now_button")
                            ) {
                                Icon(Icons.Filled.ShoppingBag, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "غير متاح حالياً (${status.labelAr})",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (!isKuwaitiProduct) {
                // Hero Garment Image
                GarmentArtwork(
                    imageBase64 = listing.imageBase64,
                    category = listing.categoryEnum(),
                    contentDescription = listing.title,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(310.dp)
                        .clip(RoundedCornerShape(22.dp))
                )
                }

                // Title & Price
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!isKuwaitiProduct) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = listing.conditionEnum().labelAr,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = listing.categoryEnum().labelAr,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        if (status != ListingStatus.AVAILABLE) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.errorContainer
                            ) {
                                Text(
                                    text = status.labelAr,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    val code = listing.verificationCode()
                                    clipboardManager.setText(AnnotatedString(code))
                                    Toast.makeText(context, "تم نسخ كود التوثيق $code", Toast.LENGTH_SHORT).show()
                                }
                                .testTag("copy_listing_code_badge")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = "نسخ كود التوثيق",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = listing.verificationCode(),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                    }

                    Text(
                        text = listing.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = formatEgp(listing.priceEgp),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        val orig = listing.originalPriceEgp
                        if (orig != null && orig > listing.priceEgp) {
                            Text(
                                text = formatEgp(orig),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    textDecoration = TextDecoration.LineThrough
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (!isOwner && status == ListingStatus.AVAILABLE) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { showPriceAlertDialog = true }, modifier = Modifier.weight(1f)) {
                                Text("🔔 تنبيه السعر")
                            }
                            OutlinedButton(
                                onClick = { showSwapDialog = true },
                                enabled = ownAvailableListings.isNotEmpty(),
                                modifier = Modifier.weight(1f)
                            ) { Text("🔄 تبديل") }
                        }
                    }
                }

                if (!isKuwaitiProduct) {
                // Key Specs Grid Card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SpecRow(label = "المقاس", value = listing.size)
                        if (!listing.brand.isNullOrBlank()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            SpecRow(label = "الماركة", value = listing.brand)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SpecRow(
                            label = "الموقع",
                            value = buildString {
                                append(listing.governorate)
                                if (!listing.area.isNullOrBlank()) {
                                    append(" - ")
                                    append(listing.area)
                                }
                            }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        SpecRow(label = "طريقة الدفع", value = "الدفع عند الاستلام (كاش)")
                    }
                }

                // Description Card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "وصف القطعة",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = listing.description,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                }

                if (!isKuwaitiProduct) {

                // Protection Guarantee Card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "حماية دولاب أسيوط وديروط: كود استلام آمن",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "يصلك كود حماية سري من ٦ أرقام عند الطلب — لا تسلمه للبائع إلا بعد فحص الشوز أو الشنطة واستلامها.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
                }

                // Seller Storefront Card (Clickable to browse all seller products)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            onVisitSellerStore(
                                listing.sellerId,
                                listing.sellerName.ifBlank { "متجر البائع" }
                            )
                        }
                        .testTag("visit_seller_store_card")
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Storefront,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = listing.sellerName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                                if (sellerReviewsCount > 0 && sellerAverageRating != null) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.tertiaryContainer
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Star,
                                                contentDescription = null,
                                                tint = Color(0xFFE6A100),
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Spacer(Modifier.width(3.dp))
                                            Text(
                                                text = "${"%.1f".format(sellerAverageRating)} ($sellerReviewsCount)",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer
                                            )
                                        }
                                    }
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.LocationOn,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "${listing.governorate} • تصفح كل منتجات المتجر",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = { shareListingMarketingPost(context, listing) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("market_share_listing_button")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("تسويق ومشاركة المنتج على واتساب وفيسبوك")
                }

                if (!isOwner && activeBrokerProfile != null && activeBrokerProfile.isActive && status == ListingStatus.AVAILABLE) {
                    val expectedBrokerEgp = ((listing.priceEgp * activeBrokerProfile.commissionPercent) / 100L)
                        .coerceAtLeast(1L)
                    Button(
                        onClick = { shareListingAsBrokerPost(context, listing, activeBrokerProfile) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("broker_share_listing_button")
                    ) {
                        Icon(Icons.Filled.Handshake, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("سوّق كوسيط بكود ${activeBrokerProfile.code} (عمولتك ${formatEgp(expectedBrokerEgp)})")
                    }
                }

                if (isOwner && status == ListingStatus.AVAILABLE && !listing.isFeatured()) {
                    Button(
                        onClick = onBoostListing,
                        enabled = !isSubmitting,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.tertiary,
                            contentColor = MaterialTheme.colorScheme.onTertiary
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("boost_listing_button")
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("تمييز الإعلان في المقدمة (${formatEgp(boostFeeEgp)})")
                    }
                }

                if (isOwner && status != ListingStatus.SOLD) {
                    TextButton(
                        onClick = { showDeleteConfirm = true },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("حذف هذا الإعلان نهائياً")
                    }
                }
            }
        }
    }

    if (showCheckoutSheet) {
        CheckoutBottomSheet(
            listing = listing,
            defaultBuyerName = defaultBuyerName,
            defaultBuyerPhone = defaultBuyerPhone,
            defaultGovernorate = defaultGovernorate,
            isKuwaitiProduct = isKuwaitiProduct,
            isSubmitting = isSubmitting,
            onVerifyPromoCode = onVerifyPromoCode,
            onVerifyBrokerCode = onVerifyBrokerCode,
            onDismiss = { showCheckoutSheet = false },
            onConfirmOrder = { name, phone, gov, address, note, promoCode, brokerProfile ->
                onPlaceOrder(name, phone, gov, address, note, promoCode, brokerProfile)
                showCheckoutSheet = false
            }
        )
    }


    if (showPriceAlertDialog) {
        var targetPrice by remember(listing.id) {
            mutableStateOf(((listing.priceEgp * 85) / 100).coerceAtLeast(10L).toString())
        }
        var alertError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showPriceAlertDialog = false },
            title = { Text("تنبيه انخفاض السعر") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("هننبهك لما سعر " + listing.title + " يوصل للحد اللي تحدديه.")
                    OutlinedTextField(
                        value = targetPrice,
                        onValueChange = { targetPrice = it.filter(Char::isDigit).take(6); alertError = null },
                        label = { Text("السعر المطلوب بالجنيه") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = alertError != null,
                        supportingText = alertError?.let { { Text(it) } }
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val value = targetPrice.toLongOrNull()
                    if (value == null || value < 10L || value >= listing.priceEgp) {
                        alertError = "اختاري سعراً أقل من السعر الحالي."
                    } else {
                        showPriceAlertDialog = false
                        onCreatePriceAlert(value)
                    }
                }) { Text("تفعيل التنبيه") }
            },
            dismissButton = { TextButton(onClick = { showPriceAlertDialog = false }) { Text("إلغاء") } }
        )
    }

    if (showSwapDialog) {
        var swapNote by remember(listing.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSwapDialog = false },
            title = { Text("اقترحي تبديل منتج") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("اختاري إعلاناً من إعلاناتك تعرضيه مقابل " + listing.title + ".")
                    ownAvailableListings.forEach { own ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable { selectedSwapListingId = own.id },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = selectedSwapListingId == own.id, onClick = { selectedSwapListingId = own.id })
                            Text(own.title, modifier = Modifier.weight(1f))
                            Text(formatEgp(own.priceEgp), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    OutlinedTextField(value = swapNote, onValueChange = { swapNote = it.take(300) }, label = { Text("رسالة للبائع (اختياري)") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    val selected = ownAvailableListings.firstOrNull { it.id == selectedSwapListingId }
                    if (selected == null) {
                        Toast.makeText(context, "اختاري إعلاناً من إعلاناتك", Toast.LENGTH_SHORT).show()
                    } else {
                        showSwapDialog = false
                        onSubmitSwap(selected, swapNote.ifBlank { null })
                    }
                }, enabled = !isSubmitting) { Text("إرسال طلب التبديل") }
            },
            dismissButton = { TextButton(onClick = { showSwapDialog = false }) { Text("إلغاء") } }
        )
    }


    if (showAuctionDialog) {
        var startingPrice by remember(listing.id) { mutableStateOf((listing.priceEgp.coerceAtLeast(10L)).toString()) }
        var minimumIncrement by remember(listing.id) { mutableStateOf("10") }
        var durationHours by remember(listing.id) { mutableStateOf("24") }
        var auctionError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showAuctionDialog = false },
            title = { Text("إنشاء مزاد للمنتج") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("حددي سعر البداية ومدة المزاد. المزايدات هتظهر للمشترين.")
                    OutlinedTextField(
                        value = startingPrice,
                        onValueChange = { startingPrice = it.filter(Char::isDigit).take(6); auctionError = null },
                        label = { Text("سعر البداية بالجنيه") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = minimumIncrement,
                        onValueChange = { minimumIncrement = it.filter(Char::isDigit).take(5); auctionError = null },
                        label = { Text("أقل زيادة للمزايدة") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = durationHours,
                        onValueChange = { durationHours = it.filter(Char::isDigit).take(3); auctionError = null },
                        label = { Text("مدة المزاد بالساعات (1–168)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    auctionError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isSubmitting,
                    onClick = {
                        val start = startingPrice.toLongOrNull()
                        val increment = minimumIncrement.toLongOrNull()
                        val hours = durationHours.toLongOrNull()
                        if (start == null || start !in 10L..500000L) auctionError = "سعر البداية من 10 إلى 500000 جنيه."
                        else if (increment == null || increment !in 1L..50000L) auctionError = "أقل زيادة من 1 إلى 50000 جنيه."
                        else if (hours == null || hours !in 1L..168L) auctionError = "مدة المزاد من ساعة إلى 168 ساعة."
                        else {
                            showAuctionDialog = false
                            onCreateAuction(start, increment, hours)
                        }
                    }
                ) { Text("إنشاء المزاد") }
            },
            dismissButton = { TextButton(onClick = { showAuctionDialog = false }) { Text("إلغاء") } }
        )
    }

    if (showOfferDialog) {
        var offerPriceInput by remember(listing.id) {
            mutableStateOf(((listing.priceEgp * 85) / 100).coerceAtLeast(10L).toString())
        }
        var offerNote by remember { mutableStateOf("") }
        var offerError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showOfferDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Filled.LocalOffer,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text("اعرض سعرك على البائع") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "السعر الحالي: ${formatEgp(listing.priceEgp)}. إذا قبل البائع عرضك سيتم تحديث السعر فوراً.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = offerPriceInput,
                        onValueChange = { raw ->
                            offerPriceInput = raw.filter { it.isDigit() }.take(6)
                            offerError = null
                        },
                        label = { Text("السعر المقترح (ج.م)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        isError = offerError != null,
                        supportingText = offerError?.let { { Text(it) } },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("offer_price_input")
                    )
                    OutlinedTextField(
                        value = offerNote,
                        onValueChange = { offerNote = it.take(200) },
                        label = { Text("رسالة سريعة للبائع (اختياري)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val price = offerPriceInput.toLongOrNull()
                        when {
                            price == null || price < 10L ->
                                offerError = "أدخل سعراً صحيحاً لا يقل عن ١٠ ج.م"
                            price >= listing.priceEgp ->
                                offerError = "السعر المقترح يجب أن يكون أقل من ${listing.priceEgp} ج.م"
                            else -> {
                                showOfferDialog = false
                                onSubmitOffer(price, offerNote.trim().takeIf { it.isNotEmpty() })
                            }
                        }
                    },
                    enabled = !isSubmitting,
                    modifier = Modifier.testTag("submit_offer_button")
                ) {
                    Text("إرسال العرض")
                }
            },
            dismissButton = {
                TextButton(onClick = { showOfferDialog = false }) {
                    Text("إلغاء")
                }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("حذف الإعلان") },
            text = { Text("هل أنت متأكد من حذف \"${listing.title}\"؟ لا يمكن التراجع عن هذا الإجراء.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteListing()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("حذف")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("إلغاء")
                }
            }
        )
    }

    if (showReportDialog) {
        var selectedReason by remember { mutableStateOf(REPORT_REASONS.first()) }
        var reportDetails by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            title = { Text("إبلاغ عن إعلان مشبوه") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "اختر سبب البلاغ لحماية مجتمع أسيوط وديروط:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    REPORT_REASONS.forEach { reason ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedReason = reason },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selectedReason == reason,
                                onClick = { selectedReason = reason }
                            )
                            Text(
                                text = reason,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                    OutlinedTextField(
                        value = reportDetails,
                        onValueChange = { reportDetails = it.take(300) },
                        label = { Text("تفاصيل إضافية (اختياري)") },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showReportDialog = false
                        onSubmitReport(selectedReason, reportDetails.trim().takeIf { it.isNotEmpty() })
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("إرسال البلاغ")
                }
            },
            dismissButton = {
                TextButton(onClick = { showReportDialog = false }) {
                    Text("إلغاء")
                }
            }
        )
    }
}

@Composable
private fun SpecRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CheckoutBottomSheet(
    listing: Listing,
    defaultBuyerName: String,
    defaultBuyerPhone: String,
    defaultGovernorate: String,
    isKuwaitiProduct: Boolean,
    isSubmitting: Boolean,
    onVerifyPromoCode: (rawCode: String, onResult: (PromoCode?, String?) -> Unit) -> Unit,
    onVerifyBrokerCode: (rawCode: String, onResult: (BrokerProfile?, String?) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onConfirmOrder: (
        buyerName: String,
        buyerPhone: String,
        governorate: String,
        address: String,
        note: String?,
        promoCode: PromoCode?,
        brokerProfile: BrokerProfile?
    ) -> Unit
) {
    var buyerName by remember { mutableStateOf(defaultBuyerName) }
    var buyerPhone by remember { mutableStateOf(defaultBuyerPhone) }
    var governorate by remember {
        mutableStateOf(
            defaultGovernorate.takeIf { it.contains("أسيوط") || it.contains("ديروط") }
                ?: "أسيوط - المدينة"
        )
    }
    var address by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var promoInput by remember { mutableStateOf("") }
    var appliedPromo by remember { mutableStateOf<PromoCode?>(null) }
    var promoMessage by remember { mutableStateOf<String?>(null) }
    var isPromoError by remember { mutableStateOf(false) }
    var isCheckingPromo by remember { mutableStateOf(false) }
    var brokerInput by remember { mutableStateOf("") }
    var appliedBroker by remember { mutableStateOf<BrokerProfile?>(null) }
    var brokerMessage by remember { mutableStateOf<String?>(null) }
    var isBrokerError by remember { mutableStateOf(false) }
    var isCheckingBroker by remember { mutableStateOf(false) }
    var govExpanded by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val discountEgp = remember(appliedPromo, listing.priceEgp) {
        val promo = appliedPromo ?: return@remember 0L
        ((listing.priceEgp * promo.discountPercent.coerceIn(5L, 50L)) / 100L)
            .coerceAtMost((listing.priceEgp - 10L).coerceAtLeast(0L))
            .coerceAtLeast(0L)
    }
    val finalPayableEgp = (listing.priceEgp - discountEgp).coerceAtLeast(10L)

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.LocalShipping,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(
                        text = "إتمام الطلب (الدفع عند الاستلام)",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "التوصيل والاستلام متاحان داخل أسيوط وديروط فقط",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = listing.title,
                            style = MaterialTheme.typography.titleSmall
                        )
                        if (!isKuwaitiProduct) {
                            Text(
                                text = "مقاس ${listing.size} • البائع: ${listing.sellerName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        if (discountEgp > 0L) {
                            Text(
                                text = formatEgp(listing.priceEgp),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    textDecoration = TextDecoration.LineThrough
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = formatEgp(finalPayableEgp),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "سيتم إصدار كود حماية من ٦ أرقام لطلبك — لا تعطه للبائع إلا بعد فحص القطعة واستلامها.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            OutlinedTextField(
                value = buyerName,
                onValueChange = { buyerName = it; validationError = null },
                label = { Text("الاسم بالكامل") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = buyerPhone,
                onValueChange = { buyerPhone = it; validationError = null },
                label = { Text("رقم الموبايل للتواصل (مثال: 01012345678)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("checkout_phone_input")
            )

            ExposedDropdownMenuBox(
                expanded = govExpanded,
                onExpandedChange = { govExpanded = !govExpanded }
            ) {
                OutlinedTextField(
                    value = governorate,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("منطقة الاستلام (أسيوط / ديروط)") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = govExpanded) },
                    modifier = Modifier
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = govExpanded,
                    onDismissRequest = { govExpanded = false }
                ) {
                    ASSIUT_DAIRUT_LOCATIONS.forEach { gov ->
                        DropdownMenuItem(
                            text = { Text(gov) },
                            onClick = {
                                governorate = gov
                                govExpanded = false
                            }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "نقاط تلاقي آمنة مقترحة في أسيوط وديروط:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ASSIUT_DAIRUT_MEETING_SPOTS.forEach { spot ->
                        FilterChip(
                            selected = address == spot,
                            onClick = {
                                address = spot
                                validationError = null
                                if (spot.contains("ديروط") && !governorate.contains("ديروط")) {
                                    governorate = "ديروط - المدينة"
                                } else if (!spot.contains("ديروط") && governorate.contains("ديروط")) {
                                    governorate = "أسيوط - المدينة"
                                }
                            },
                            label = { Text(spot, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = address,
                onValueChange = { address = it; validationError = null },
                label = { Text("العنوان بالتفصيل أو نقطة التلاقي في أسيوط / ديروط") },
                minLines = 2,
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("checkout_address_input")
            )

            // Promo Discount Code Verification
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = promoInput,
                        onValueChange = { raw ->
                            promoInput = raw.uppercase().filter { it.isLetterOrDigit() }.take(16)
                            if (appliedPromo != null && promoInput != appliedPromo?.code) {
                                appliedPromo = null
                            }
                            promoMessage = null
                        },
                        label = { Text("كود خصم (اختياري)") },
                        placeholder = { Text("مثال: ASSIUT10") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("promo_code_input")
                    )
                    OutlinedButton(
                        onClick = {
                            if (promoInput.isBlank()) {
                                promoMessage = "أدخل الكود أولاً"
                                isPromoError = true
                            } else {
                                isCheckingPromo = true
                                onVerifyPromoCode(promoInput) { promo, err ->
                                    isCheckingPromo = false
                                    if (promo != null) {
                                        appliedPromo = promo
                                        isPromoError = false
                                        promoMessage = "تم تفعيل خصم ${promo.discountPercent}٪ على الطلب!"
                                    } else {
                                        appliedPromo = null
                                        isPromoError = true
                                        promoMessage = err ?: "كود الخصم غير صالح"
                                    }
                                }
                            }
                        },
                        enabled = !isCheckingPromo && !isSubmitting,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("apply_promo_button")
                    ) {
                        if (isCheckingPromo) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Text("تطبيق")
                        }
                    }
                }
                if (promoMessage != null) {
                    Text(
                        text = promoMessage ?: "",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isPromoError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Broker Referral Code Verification
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = brokerInput,
                        onValueChange = { raw ->
                            brokerInput = raw.uppercase().filter { it.isLetterOrDigit() }.take(16)
                            if (appliedBroker != null && brokerInput != appliedBroker?.code) {
                                appliedBroker = null
                            }
                            brokerMessage = null
                        },
                        label = { Text("كود الوسيط بالعمولة (اختياري)") },
                        placeholder = { Text("مثال: BRK1234") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("checkout_broker_code_input")
                    )
                    OutlinedButton(
                        onClick = {
                            if (brokerInput.isBlank()) {
                                brokerMessage = "أدخل كود الوسيط أولاً"
                                isBrokerError = true
                            } else {
                                isCheckingBroker = true
                                onVerifyBrokerCode(brokerInput) { broker, err ->
                                    isCheckingBroker = false
                                    if (broker != null) {
                                        appliedBroker = broker
                                        isBrokerError = false
                                        brokerMessage = "تم ربط الطلب بالوسيط: ${broker.brokerName} (${broker.commissionPercent}٪)"
                                    } else {
                                        appliedBroker = null
                                        isBrokerError = true
                                        brokerMessage = err ?: "كود الوسيط غير صالح"
                                    }
                                }
                            }
                        },
                        enabled = !isCheckingBroker && !isSubmitting,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("apply_broker_code_button")
                    ) {
                        if (isCheckingBroker) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Text("تأكيد")
                        }
                    }
                }
                if (brokerMessage != null) {
                    Text(
                        text = brokerMessage ?: "",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isBrokerError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("ملاحظات للبائع (اختياري)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (validationError != null) {
                Text(
                    text = validationError ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    val cleanName = buyerName.trim()
                    val cleanPhone = buyerPhone.trim()
                    val cleanAddr = address.trim()
                    when {
                        cleanName.isEmpty() -> validationError = "يرجى إدخال اسمك"
                        cleanPhone.length !in 8..20 -> validationError = "يرجى إدخال رقم موبايل صحيح (٨ أرقام على الأقل)"
                        cleanAddr.length !in 5..250 -> validationError = "يرجى كتابة العنوان بالتفصيل (٥ أحرف على الأقل)"
                        else -> onConfirmOrder(
                            cleanName,
                            cleanPhone,
                            governorate,
                            cleanAddr,
                            note.trim().takeIf { it.isNotEmpty() },
                            appliedPromo,
                            appliedBroker
                        )
                    }
                },
                enabled = !isSubmitting,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("confirm_order_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        text = if (discountEgp > 0L) {
                            "تأكيد الشراء • ${formatEgp(finalPayableEgp)}"
                        } else {
                            "تأكيد طلب الشراء"
                        },
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }
    }
}
