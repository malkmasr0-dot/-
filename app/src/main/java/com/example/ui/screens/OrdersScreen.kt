package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.UiState
import com.example.model.ClothingCategory
import com.example.model.OfferStatus
import com.example.model.Order
import com.example.model.OrderStatus
import com.example.model.PriceOffer
import com.example.ui.components.EmptyMarketplaceState
import com.example.ui.components.ErrorBannerCard
import com.example.ui.components.GarmentArtwork
import com.example.util.formatEgp

@Composable
fun OrdersScreen(
    purchasesState: UiState<List<Order>>,
    salesState: UiState<List<Order>>,
    incomingOffersState: UiState<List<PriceOffer>>,
    sentOffersState: UiState<List<PriceOffer>>,
    reviewedOrderIds: Set<String>,
    buyerOrderPins: Map<String, String>,
    isSubmitting: Boolean,
    onCancelOrder: (String) -> Unit,
    onConfirmOrder: (Order) -> Unit,
    onDeliverOrder: (Order, submittedPin: String) -> Unit,
    onDeclineOrder: (Order) -> Unit,
    onAcceptOffer: (PriceOffer) -> Unit,
    onDeclineOffer: (PriceOffer) -> Unit,
    onCancelOffer: (String) -> Unit,
    onSubmitReview: (Order, rating: Long, comment: String?) -> Unit,
    onGoToBrowse: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var orderPendingPinEntry by remember { mutableStateOf<Order?>(null) }
    var orderPendingReview by remember { mutableStateOf<Order?>(null) }

    val pendingOffersCount = remember(incomingOffersState) {
        (incomingOffersState as? UiState.Success)?.data?.count {
            it.statusEnum() == OfferStatus.PENDING
        } ?: 0
    }

    Column(modifier = modifier.fillMaxSize()) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            SegmentedButton(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 3),
                modifier = Modifier.testTag("tab_purchases")
            ) {
                Text("مشترياتي", maxLines = 1)
            }
            SegmentedButton(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3),
                modifier = Modifier.testTag("tab_sales")
            ) {
                Text("طلبات واردة", maxLines = 1)
            }
            SegmentedButton(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                shape = SegmentedButtonDefaults.itemShape(index = 2, count = 3),
                modifier = Modifier.testTag("tab_offers")
            ) {
                Text(
                    text = if (pendingOffersCount > 0) "العروض ($pendingOffersCount)" else "عروض الأسعار",
                    maxLines = 1
                )
            }
        }

        if (selectedTab == 2) {
            OffersTabContent(
                incomingOffersState = incomingOffersState,
                sentOffersState = sentOffersState,
                isSubmitting = isSubmitting,
                onAcceptOffer = onAcceptOffer,
                onDeclineOffer = onDeclineOffer,
                onCancelOffer = onCancelOffer,
                onGoToBrowse = onGoToBrowse
            )
        } else {
            val activeState = if (selectedTab == 0) purchasesState else salesState
            when (activeState) {
                is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> ErrorBannerCard(message = activeState.message)
                is UiState.Success -> {
                    val orders = activeState.data
                    if (orders.isEmpty()) {
                        EmptyMarketplaceState(
                            title = if (selectedTab == 0) "لم تقم بأي طلبات شراء بعد" else "لا توجد طلبات واردة على إعلاناتك",
                            subtitle = if (selectedTab == 0) {
                                "تصفح الشوزات والشنط المعروضة واطلب ما يعجبك والدفع عند الاستلام"
                            } else {
                                "عندما يطلب أحد المشترين قطعة من دولابك ستظهر تفاصيل التوصيل هنا"
                            },
                            actionLabel = if (selectedTab == 0) "تصفح الشوزات والشنط" else null,
                            onActionClick = if (selectedTab == 0) onGoToBrowse else null,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(orders, key = { it.id }) { order ->
                                OrderCard(
                                    order = order,
                                    buyerPin = buyerOrderPins[order.id],
                                    isSellerView = selectedTab == 1,
                                    isReviewed = reviewedOrderIds.contains(order.id),
                                    isSubmitting = isSubmitting,
                                    onCancelOrder = { onCancelOrder(order.id) },
                                    onConfirmOrder = { onConfirmOrder(order) },
                                    onDeliverClick = { orderPendingPinEntry = order },
                                    onDeclineOrder = { onDeclineOrder(order) },
                                    onReviewClick = { orderPendingReview = order }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val targetOrder = orderPendingPinEntry
    if (targetOrder != null) {
        var pinInput by remember(targetOrder.id) { mutableStateOf("") }
        var pinError by remember(targetOrder.id) { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { orderPendingPinEntry = null },
            icon = {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text("تأكيد التسليم بكود الحماية") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "اطلب من المشتري (${targetOrder.buyerName}) كود الحماية المكون من ٦ أرقام الظاهر في تطبيقه لإتمام التسليم وتحصيل المبلغ.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { raw ->
                            pinInput = raw.filter { it.isDigit() }.take(6)
                            pinError = null
                        },
                        label = { Text("كود الحماية (٦ أرقام)") },
                        placeholder = { Text("مثال: 482910") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        isError = pinError != null,
                        supportingText = pinError?.let { { Text(it) } },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("seller_pin_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (pinInput.length != 6) {
                            pinError = "أدخل ٦ أرقام كاملة"
                        } else {
                            orderPendingPinEntry = null
                            onDeliverOrder(targetOrder, pinInput)
                        }
                    },
                    enabled = !isSubmitting,
                    modifier = Modifier.testTag("confirm_pin_delivery_button")
                ) {
                    Text("تحقق وإتمام البيع")
                }
            },
            dismissButton = {
                TextButton(onClick = { orderPendingPinEntry = null }) {
                    Text("إلغاء")
                }
            }
        )
    }

    val reviewTarget = orderPendingReview
    if (reviewTarget != null) {
        var selectedRating by remember(reviewTarget.id) { mutableLongStateOf(5L) }
        var reviewComment by remember(reviewTarget.id) { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { orderPendingReview = null },
            icon = {
                Icon(
                    imageVector = Icons.Filled.Star,
                    contentDescription = null,
                    tint = Color(0xFFE6A100)
                )
            },
            title = { Text("تقييم البائع: ${reviewTarget.sellerName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "طلب موثق (${reviewTarget.trackingCode()}): ${reviewTarget.listingTitle}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        (1L..5L).forEach { star ->
                            IconButton(
                                onClick = { selectedRating = star },
                                modifier = Modifier.testTag("rating_star_$star")
                            ) {
                                Icon(
                                    imageVector = if (star <= selectedRating) Icons.Filled.Star else Icons.Filled.StarBorder,
                                    contentDescription = "$star نجوم",
                                    tint = if (star <= selectedRating) Color(0xFFE6A100) else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = reviewComment,
                        onValueChange = { reviewComment = it.take(250) },
                        label = { Text("رأيك في جودة القطعة والتعامل (اختياري)") },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        orderPendingReview = null
                        onSubmitReview(
                            reviewTarget,
                            selectedRating,
                            reviewComment.trim().takeIf { it.isNotEmpty() }
                        )
                    },
                    enabled = !isSubmitting,
                    modifier = Modifier.testTag("submit_review_button")
                ) {
                    Text("نشر التقييم")
                }
            },
            dismissButton = {
                TextButton(onClick = { orderPendingReview = null }) {
                    Text("إلغاء")
                }
            }
        )
    }
}

@Composable
private fun OrderCard(
    order: Order,
    buyerPin: String?,
    isSellerView: Boolean,
    isReviewed: Boolean,
    isSubmitting: Boolean,
    onCancelOrder: () -> Unit,
    onConfirmOrder: () -> Unit,
    onDeliverClick: () -> Unit,
    onDeclineOrder: () -> Unit,
    onReviewClick: () -> Unit
) {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current
    val status = order.statusEnum()
    val (badgeBg, badgeFg) = when (status) {
        OrderStatus.PENDING -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        OrderStatus.CONFIRMED -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
        OrderStatus.DELIVERED -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        OrderStatus.CANCELLED, OrderStatus.DECLINED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GarmentArtwork(
                    imageBase64 = order.listingImageBase64,
                    category = ClothingCategory.HANDBAGS,
                    contentDescription = order.listingTitle,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(shape = RoundedCornerShape(8.dp), color = badgeBg) {
                                Text(
                                    text = status.labelAr,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = badgeFg,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh
                            ) {
                                Text(
                                    text = order.trackingCode(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Text(
                            text = formatEgp(order.effectiveFinalPriceEgp()),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (order.discountEgp > 0L && !order.promoCode.isNullOrBlank()) {
                        Text(
                            text = "تم تطبيق كود ${order.promoCode} (خصم ${formatEgp(order.discountEgp)})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = order.listingTitle,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isSellerView) {
                            "المشتري: ${order.buyerName} • مقاس ${order.listingSize}"
                        } else {
                            "البائع: ${order.sellerName} • مقاس ${order.listingSize}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Text(
                text = "الدفع: ${if (order.paymentMethod == "INSTAPAY") "InstaPay" else "فودافون كاش"} • ${if (order.paymentStatus == "CONFIRMED") "مؤكد من الإدارة" else if (order.paymentStatus == "REFUNDED") "تم رد المبلغ" else "بانتظار تأكيد الإدارة"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Buyer 6-Digit Handover Protection PIN Box
            if (!isSellerView && (status == OrderStatus.PENDING || status == OrderStatus.CONFIRMED)) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.Shield,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "كود حماية الاستلام السري",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (!buyerPin.isNullOrBlank()) {
                                TextButton(
                                    onClick = {
                                        clipboardManager.setText(AnnotatedString(buyerPin))
                                        Toast.makeText(context, "تم نسخ كود الحماية", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.testTag("copy_pin_button_${order.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ContentCopy,
                                        contentDescription = "نسخ كود الحماية",
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("نسخ", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                        Text(
                            text = buyerPin?.toCharArray()?.joinToString("  ") ?: "جاري التحميل...",
                            style = MaterialTheme.typography.headlineSmall.copy(letterSpacing = 2.sp),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .testTag("buyer_protection_pin_${order.id}")
                        )
                        Text(
                            text = "لا تعطِ هذا الكود للبائع إلا بعد استلام وفحص القطعة تماماً.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                        )
                    }
                }
            }

            if (status == OrderStatus.DELIVERED && !order.submittedPin.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "تم تأكيد الاستلام بكود الحماية (${order.submittedPin})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            if (isSellerView && (order.platformFeeEgp > 0L || order.brokerCommissionEgp > 0L)) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "عمولة المنصة: ${formatEgp(order.platformFeeEgp)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "صافيك: ${formatEgp(order.sellerNetEgp)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (order.brokerCommissionEgp > 0L && !order.brokerCode.isNullOrBlank()) {
                            Text(
                                text = "عمولة الوسيط (${order.brokerName ?: ""} • ${order.brokerCode}): ${formatEgp(order.brokerCommissionEgp)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "${order.deliveryGovernorate} — ${order.deliveryAddress}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Phone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "هاتف التواصل: ${order.buyerPhone}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(
                        onClick = {
                            val dialIntent = Intent(
                                Intent.ACTION_DIAL,
                                Uri.parse("tel:${order.buyerPhone.trim()}")
                            )
                            runCatching { context.startActivity(dialIntent) }
                        },
                        modifier = Modifier.testTag("call_order_button_${order.id}")
                    ) {
                        Icon(Icons.Filled.Phone, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("اتصال", style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (!order.buyerNote.isNullOrBlank()) {
                    Text(
                        text = "ملاحظة: ${order.buyerNote}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            if (!isSellerView && status == OrderStatus.PENDING && order.paymentStatus == "AWAITING_PAYMENT") {
                OutlinedButton(
                    onClick = onCancelOrder,
                    enabled = !isSubmitting,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("إلغاء الطلب")
                }
            }

            if (isSellerView && status == OrderStatus.PENDING && order.paymentStatus == "CONFIRMED") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDeclineOrder,
                        enabled = !isSubmitting,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) { Text("رفض") }
                    Button(
                        onClick = onConfirmOrder,
                        enabled = !isSubmitting,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1.4f)
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("تأكيد وحجز القطعة")
                    }
                }
            }
            if (isSellerView && status == OrderStatus.PENDING && order.paymentStatus != "CONFIRMED") {
                Text(
                    "لن يظهر لك تأكيد الطلب إلا بعد مراجعة الإدارة وتأكيد وصول المبلغ.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }

            if (isSellerView && status == OrderStatus.CONFIRMED) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDeclineOrder,
                        enabled = !isSubmitting,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("إلغاء البيع")
                    }
                    Button(
                        onClick = onDeliverClick,
                        enabled = !isSubmitting,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1.5f)
                            .testTag("deliver_with_pin_button_${order.id}")
                    ) {
                        Icon(Icons.Filled.LocalShipping, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("تأكيد بكود الحماية")
                    }
                }
            }

            if (!isSellerView && status == OrderStatus.DELIVERED) {
                if (isReviewed) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = null,
                                tint = Color(0xFFE6A100),
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "شكراً لك! تم توثيق تقييمك للبائع بنجاح",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                } else {
                    FilledTonalButton(
                        onClick = onReviewClick,
                        enabled = !isSubmitting,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("rate_seller_button_${order.id}")
                    ) {
                        Icon(Icons.Filled.Star, contentDescription = null, tint = Color(0xFFE6A100), modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("قيّم البائع (تقييم موثق)")
                    }
                }
            }
        }
    }
}

@Composable
private fun OffersTabContent(
    incomingOffersState: UiState<List<PriceOffer>>,
    sentOffersState: UiState<List<PriceOffer>>,
    isSubmitting: Boolean,
    onAcceptOffer: (PriceOffer) -> Unit,
    onDeclineOffer: (PriceOffer) -> Unit,
    onCancelOffer: (String) -> Unit,
    onGoToBrowse: () -> Unit
) {
    val isLoading = incomingOffersState is UiState.Loading || sentOffersState is UiState.Loading
    if (isLoading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }
    val errMsg = (incomingOffersState as? UiState.Error)?.message ?: (sentOffersState as? UiState.Error)?.message
    if (errMsg != null) {
        ErrorBannerCard(message = errMsg)
        return
    }

    val incoming = (incomingOffersState as? UiState.Success)?.data.orEmpty()
    val sent = (sentOffersState as? UiState.Success)?.data.orEmpty()

    if (incoming.isEmpty() && sent.isEmpty()) {
        EmptyMarketplaceState(
            title = "لا توجد عروض أسعار ومفاوضات حالياً",
            subtitle = "يمكنك الضغط على «اعرض سعرك» في أي قطعة معروضة للتفاوض مباشرة مع البائع",
            actionLabel = "تصفح الشوزات والشنط",
            onActionClick = onGoToBrowse,
            modifier = Modifier.fillMaxSize()
        )
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        if (incoming.isNotEmpty()) {
            item {
                Text(
                    text = "عروض واردة على منتجاتك (${incoming.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            items(incoming, key = { "in_${it.id}" }) { offer ->
                PriceOfferCard(
                    offer = offer,
                    isIncoming = true,
                    isSubmitting = isSubmitting,
                    onAccept = { onAcceptOffer(offer) },
                    onDecline = { onDeclineOffer(offer) },
                    onCancel = {}
                )
            }
        }
        if (sent.isNotEmpty()) {
            item {
                Text(
                    text = "عروضك المرسلة للبائعين (${sent.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = if (incoming.isNotEmpty()) 8.dp else 0.dp)
                )
            }
            items(sent, key = { "out_${it.id}" }) { offer ->
                PriceOfferCard(
                    offer = offer,
                    isIncoming = false,
                    isSubmitting = isSubmitting,
                    onAccept = {},
                    onDecline = {},
                    onCancel = { onCancelOffer(offer.id) }
                )
            }
        }
    }
}

@Composable
private fun PriceOfferCard(
    offer: PriceOffer,
    isIncoming: Boolean,
    isSubmitting: Boolean,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onCancel: () -> Unit
) {
    val status = offer.statusEnum()
    val (bg, fg) = when (status) {
        OfferStatus.PENDING -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
        OfferStatus.ACCEPTED -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        OfferStatus.DECLINED -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GarmentArtwork(
                    imageBase64 = offer.listingImageBase64,
                    category = ClothingCategory.SNEAKERS,
                    contentDescription = offer.listingTitle,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(shape = RoundedCornerShape(8.dp), color = bg) {
                            Text(
                                text = status.labelAr,
                                style = MaterialTheme.typography.labelSmall,
                                color = fg,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.LocalOffer,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = formatEgp(offer.offeredPriceEgp),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = offer.listingTitle,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isIncoming) {
                            "من: ${offer.buyerName} • السعر الأصلي: ${formatEgp(offer.listingPriceEgp)}"
                        } else {
                            "البائع: ${offer.sellerName} • السعر الأصلي: ${formatEgp(offer.listingPriceEgp)}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (!offer.note.isNullOrBlank()) {
                Text(
                    text = "رسالة: ${offer.note}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            if (isIncoming && status == OfferStatus.PENDING) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDecline,
                        enabled = !isSubmitting,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("رفض")
                    }
                    Button(
                        onClick = onAccept,
                        enabled = !isSubmitting,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1.5f)
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("قبول وتحديث السعر")
                    }
                }
            }
            if (!isIncoming && status == OfferStatus.PENDING) {
                OutlinedButton(
                    onClick = onCancel,
                    enabled = !isSubmitting,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Cancel, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("سحب العرض")
                }
            }
        }
    }
}
