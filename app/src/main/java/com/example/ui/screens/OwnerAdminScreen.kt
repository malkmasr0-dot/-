package com.example.ui.screens

import com.example.analytics.MarketplaceAnalytics

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.UiState
import com.example.model.BrokerProfile
import com.example.model.Listing
import com.example.model.ListingReport
import com.example.model.Order
import com.example.model.OrderDispute
import com.example.model.OrderStatus
import com.example.model.PlatformConfig
import com.example.model.PromoCode
import com.example.model.ReportStatus
import com.example.ui.components.ErrorBannerCard
import com.example.util.formatEgp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OwnerAdminScreen(
    platformConfig: PlatformConfig,
    ordersState: UiState<List<Order>>,
    listingsState: UiState<List<Listing>>,
    reportsState: UiState<List<ListingReport>>,
    promoCodesState: UiState<List<PromoCode>>,
    brokersState: UiState<List<BrokerProfile>>,
    orderDisputesState: UiState<List<OrderDispute>>,
    isSubmitting: Boolean,
    onBack: () -> Unit,
    onUpdateConfig: (commissionPercent: Long, boostFeeEgp: Long, instapayHandle: String, vodafoneCashNumber: String) -> Unit,
    onCreatePromoCode: (rawCode: String, discountPercent: Long, onSuccess: () -> Unit) -> Unit,
    onTogglePromoCode: (code: String, isActive: Boolean) -> Unit,
    onDeletePromoCode: (code: String) -> Unit,
    onToggleBrokerActive: (code: String, isActive: Boolean) -> Unit,
    onRemoveListing: (listingId: String, reportId: String?) -> Unit,
    onResolveReport: (reportId: String, status: ReportStatus) -> Unit,
    onResolveOrderDispute: (disputeId: String, status: String) -> Unit,
    onConfirmOrderPayment: (orderId: String) -> Unit,
    onMarkSellerPayout: (orderId: String, reference: String) -> Unit,
    onRefundOrder: (orderId: String, reference: String) -> Unit
) {
    BackHandler(onBack = onBack)

    var commissionInput by remember(platformConfig.commissionPercent) {
        mutableStateOf(platformConfig.commissionPercent.toString())
    }
    var boostFeeInput by remember(platformConfig.boostFeeEgp) {
        mutableStateOf(platformConfig.boostFeeEgp.toString())
    }
    var configError by remember { mutableStateOf<String?>(null) }
    var instapayInput by remember(platformConfig.instapayHandle) { mutableStateOf(platformConfig.instapayHandle) }
    var vodafoneInput by remember(platformConfig.vodafoneCashNumber) { mutableStateOf(platformConfig.vodafoneCashNumber) }

    var newPromoCodeInput by remember { mutableStateOf("") }
    var newPromoDiscountInput by remember { mutableStateOf("10") }
    var promoError by remember { mutableStateOf<String?>(null) }

    val orders = (ordersState as? UiState.Success)?.data.orEmpty()
    val listings = (listingsState as? UiState.Success)?.data.orEmpty()
    val reports = (reportsState as? UiState.Success)?.data.orEmpty()
    val promoCodes = (promoCodesState as? UiState.Success)?.data.orEmpty()
    val brokers = (brokersState as? UiState.Success)?.data.orEmpty()
    val orderDisputes = (orderDisputesState as? UiState.Success)?.data.orEmpty()
    var settlementTarget by remember { mutableStateOf<Order?>(null) }
    var settlementAction by remember { mutableStateOf<String?>(null) }
    var settlementReference by remember { mutableStateOf("") }

    val deliveredOrders = orders.filter { it.statusEnum() == OrderStatus.DELIVERED }
    val pendingOrders = orders.filter {
        it.statusEnum() == OrderStatus.PENDING || it.statusEnum() == OrderStatus.CONFIRMED
    }
    val realizedCommission = deliveredOrders.sumOf { it.platformFeeEgp }
    val pendingCommission = pendingOrders.sumOf { it.platformFeeEgp }
    val boostRevenue = listings.sumOf { it.boostFeePaidEgp }
    val totalOwnerProfit = realizedCommission + boostRevenue
    val deliveredGmv = deliveredOrders.sumOf { it.listingPriceEgp }
    val marketAnalytics = MarketplaceAnalytics.from(listings)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.AdminPanelSettings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("لوحة المالك والأرباح", style = MaterialTheme.typography.titleLarge)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("admin_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.AccountBalanceWallet,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "إجمالي العمولات والرسوم المسجلة",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Text(
                                text = formatEgp(totalOwnerProfit),
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "قيمة الطلبات المكتملة: ${formatEgp(deliveredGmv)} • عمولات الطلبات النشطة: ${formatEgp(pendingCommission)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        }
                    }
                }

                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer
                        )
                    ) {
                        Text(
                            text = "تنبيه مالي: الأرقام هنا قيود عمولات ورسوم محسوبة داخل التطبيق، وليست إثباتاً لتحصيل الأموال أو تحويل مستحقات البائعين. تأكيد الدفع والصرف اليدوي غير مفعّل بعد.",
                            modifier = Modifier.padding(14.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }

                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("إدارة المدفوعات والتسويات", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("لا تؤكد الدفع إلا بعد مراجعة وصول المبلغ فعلياً إلى حساب المنصة.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        orders.forEach { order ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                            ) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(order.listingTitle, fontWeight = FontWeight.Bold)
                                    Text("طلب ${order.trackingCode()} • المطلوب من المشتري: ${order.effectiveFinalPriceEgp()} ج.م")
                                    Text("سعر الإعلان: ${order.listingPriceEgp} • الخصم: ${order.discountEgp} • عمولة المنصة: ${order.platformFeeEgp} • مستحق البائع: ${order.sellerNetEgp} ج.م", style = MaterialTheme.typography.bodySmall)
                                    Text("المشتري: ${order.buyerName} (${order.buyerPhone})")
                                    Text("مرجع تحويل المشتري: ${order.buyerPaymentReference ?: "غير مسجل"}")
                                    Text("البائع: ${order.sellerName} • الوسيلة: ${if (order.paymentMethod == "INSTAPAY") "InstaPay" else "فودافون كاش"}")
                                    Text("الدفع: ${order.paymentStatus} • الطلب: ${order.status} • مستحق البائع: ${order.sellerPayoutStatus}")
                                    if (order.paymentStatus == "AWAITING_PAYMENT" && order.status == OrderStatus.PENDING.name) {
                                        Button(onClick = { onConfirmOrderPayment(order.id) }, enabled = !isSubmitting, modifier = Modifier.fillMaxWidth()) {
                                            Text("تأكيد وصول الدفع")
                                        }
                                    }
                                    if (order.paymentStatus == "CONFIRMED" && order.status == OrderStatus.DELIVERED.name && order.sellerPayoutStatus != "PAID") {
                                        Button(onClick = {
                                            settlementTarget = order
                                            settlementAction = "PAYOUT"
                                            settlementReference = ""
                                        }, enabled = !isSubmitting, modifier = Modifier.fillMaxWidth()) {
                                            Text("تسجيل تحويل مستحق البائع (${order.sellerNetEgp} ج.م)")
                                        }
                                    }
                                    if (order.paymentStatus == "CONFIRMED" && order.status in listOf(OrderStatus.PENDING.name, OrderStatus.CONFIRMED.name, OrderStatus.DECLINED.name)) {
                                        OutlinedButton(onClick = {
                                            settlementTarget = order
                                            settlementAction = "REFUND"
                                            settlementReference = ""
                                        }, enabled = !isSubmitting, modifier = Modifier.fillMaxWidth()) {
                                            Text("تسجيل رد المبلغ للمشتري")
                                        }
                                    }
                                    if (order.sellerPayoutStatus == "PAID") Text("مرجع تحويل البائع: ${order.sellerPayoutReference.orEmpty()}", style = MaterialTheme.typography.bodySmall)
                                    if (order.refundStatus == "COMPLETED") Text("مرجع رد المبلغ: ${order.refundReference.orEmpty()}", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }


                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        KpiMetricCard(
                            title = "عمولات المبيعات",
                            value = formatEgp(realizedCommission),
                            subtitle = "${deliveredOrders.size} بيعة موثقة بالكود",
                            modifier = Modifier.weight(1f)
                        )
                        KpiMetricCard(
                            title = "أرباح التمييز",
                            value = formatEgp(boostRevenue),
                            subtitle = "${listings.count { it.isFeatured() }} إعلان مميز",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "مركز ذكاء السوق والبيانات",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "تحليل مبني على الإعلانات الموجودة فعلياً، بدون أرقام مشاهدات أو توقعات غير مقاسة.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                KpiMetricCard(
                                    title = "متوسط الأسعار",
                                    value = formatEgp(marketAnalytics.averagePriceEgp),
                                    subtitle = "الوسيط ${formatEgp(marketAnalytics.medianPriceEgp)}",
                                    modifier = Modifier.weight(1f)
                                )
                                KpiMetricCard(
                                    title = "اكتمال البيانات",
                                    value = "${marketAnalytics.dataCompletenessPercent}٪",
                                    subtitle = "${marketAnalytics.totalListings} إعلان",
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Text(
                                text = "المتاح: ${marketAnalytics.availableListings} • المحجوز: ${marketAnalytics.reservedListings} • المباع: ${marketAnalytics.soldListings}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            val leadingCategory = marketAnalytics.categoryCounts.maxByOrNull { it.value }
                            if (leadingCategory != null) {
                                Text(
                                    text = "أكثر تصنيف في المعروض حالياً: ${leadingCategory.key} (${leadingCategory.value})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            Text(
                                text = "إعلانات مكررة محتملة: ${marketAnalytics.possibleDuplicates.size} • أسعار تحتاج مراجعة: ${marketAnalytics.priceOutliers.size}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "إعدادات تسعير المنصة والعمولة",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = commissionInput,
                                    onValueChange = {
                                        commissionInput = it.filter { ch -> ch.isDigit() }.take(2)
                                        configError = null
                                    },
                                    label = { Text("نسبة العمولة (٪)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = boostFeeInput,
                                    onValueChange = {
                                        boostFeeInput = it.filter { ch -> ch.isDigit() }.take(4)
                                        configError = null
                                    },
                                    label = { Text("سعر التمييز (ج.م)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            OutlinedTextField(
                                value = instapayInput,
                                onValueChange = { instapayInput = it.take(100); configError = null },
                                label = { Text("حساب InstaPay / عنوان الدفع") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = vodafoneInput,
                                onValueChange = { vodafoneInput = it.filter { ch -> ch.isDigit() }.take(20); configError = null },
                                label = { Text("رقم فودافون كاش المستلم") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (configError != null) {
                                Text(
                                    text = configError ?: "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            Button(
                                onClick = {
                                    val pct = commissionInput.toLongOrNull()
                                    val fee = boostFeeInput.toLongOrNull()
                                    when {
                                        pct == null || pct !in 1..25 ->
                                            configError = "نسبة العمولة يجب أن تكون بين ١٪ و٢٥٪"
                                        fee == null || fee !in 10..5000 ->
                                            configError = "رسوم التمييز يجب أن تكون بين ١٠ و٥٠٠٠ ج.م"
                                        instapayInput.trim().length in 1..2 -> configError = "أدخل حساب InstaPay صحيحاً أو اتركه فارغاً"
                                        vodafoneInput.isNotEmpty() && vodafoneInput.length !in 8..20 -> configError = "رقم فودافون كاش يجب أن يكون من ٨ إلى ٢٠ رقماً"
                                        else -> onUpdateConfig(pct, fee, instapayInput.trim(), vodafoneInput)
                                    }
                                },
                                enabled = !isSubmitting,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("save_admin_config_button")
                            ) {
                                if (isSubmitting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("حفظ العمولة ورسوم الإعلان وبيانات الدفع")
                                }
                            }
                        }
                    }
                }

                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.LocalOffer,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "أكواد الخصم والترويج (${promoCodes.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = newPromoCodeInput,
                                    onValueChange = { raw ->
                                        newPromoCodeInput = raw.uppercase().filter { it.isLetterOrDigit() }.take(16)
                                        promoError = null
                                    },
                                    label = { Text("الكود (مثال: ASSIUT10)") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1.4f)
                                        .testTag("admin_promo_code_input")
                                )
                                OutlinedTextField(
                                    value = newPromoDiscountInput,
                                    onValueChange = { raw ->
                                        newPromoDiscountInput = raw.filter { it.isDigit() }.take(2)
                                        promoError = null
                                    },
                                    label = { Text("الخصم ٪") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(0.8f)
                                        .testTag("admin_promo_discount_input")
                                )
                            }
                            if (promoError != null) {
                                Text(
                                    text = promoError ?: "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            Button(
                                onClick = {
                                    val code = newPromoCodeInput.trim().uppercase()
                                    val pct = newPromoDiscountInput.toLongOrNull()
                                    when {
                                        !code.matches(Regex("^[A-Z0-9]{3,16}$")) ->
                                            promoError = "الكود يجب أن يكون حروفاً وأرقاماً إنجليزية فقط (٣-١٦)"
                                        pct == null || pct !in 5L..50L ->
                                            promoError = "نسبة الخصم يجب أن تكون بين ٥٪ و٥٠٪"
                                        else -> onCreatePromoCode(code, pct) {
                                            newPromoCodeInput = ""
                                        }
                                    }
                                },
                                enabled = !isSubmitting,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("create_promo_code_button")
                            ) {
                                Text("إنشاء كود خصم جديد")
                            }

                            if (promoCodes.isNotEmpty()) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                promoCodes.forEach { promo ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                text = "${promo.code}  •  خصم ${promo.discountPercent}٪",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = if (promo.isActive) "نشط حالياً" else "متوقف",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (promo.isActive) {
                                                    MaterialTheme.colorScheme.secondary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Switch(
                                                checked = promo.isActive,
                                                onCheckedChange = { checked ->
                                                    onTogglePromoCode(promo.code, checked)
                                                }
                                            )
                                            IconButton(
                                                onClick = { onDeletePromoCode(promo.code) }
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Delete,
                                                    contentDescription = "حذف كود الخصم",
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.Handshake,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "الوسطاء بالعمولة في أسيوط وديروط وملوي وديرمواس (${brokers.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (brokers.isEmpty()) {
                                Text(
                                    text = "لا يوجد وسطاء مسجلون بعد — يمكن لأي عضو تفعيل وضع الوسيط من شريط التصفح العلوي.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                brokers.forEach { broker ->
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${broker.brokerName} (${broker.code})",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "${broker.zone} • عمولة ${broker.commissionPercent}٪ • ${broker.phone}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Switch(
                                            checked = broker.isActive,
                                            onCheckedChange = { checked ->
                                                onToggleBrokerActive(broker.code, checked)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Flag,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "بلاغات الأمان ومراجعة الإعلانات (${reports.count { it.statusEnum() == ReportStatus.OPEN }})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                when (reportsState) {
                    is UiState.Loading -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(100.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                    is UiState.Error -> {
                        item { ErrorBannerCard(message = reportsState.message) }
                    }
                    is UiState.Success -> {
                        if (reports.isEmpty()) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.CheckCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = "لا توجد بلاغات أمان حالياً — المتجر آمن!",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                }
                            }
                        } else {
                            items(reports, key = { it.id }) { report ->
                                ReportModerationCard(
                                    report = report,
                                    isSubmitting = isSubmitting,
                                    onRemoveListing = { onRemoveListing(report.listingId, report.id) },
                                    onDismissReport = { onResolveReport(report.id, ReportStatus.DISMISSED) }
                                )
                            }
                        }
                    }
                }

                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Flag,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "شكاوى الطلبات (${orderDisputes.count { it.status == "OPEN" || it.status == "UNDER_REVIEW" }})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                when (orderDisputesState) {
                    is UiState.Loading -> item {
                        Box(
                            modifier = Modifier.fillMaxWidth().height(90.dp),
                            contentAlignment = Alignment.Center
                        ) { CircularProgressIndicator() }
                    }
                    is UiState.Error -> item {
                        ErrorBannerCard(message = orderDisputesState.message)
                    }
                    is UiState.Success -> {
                        if (orderDisputes.isEmpty()) {
                            item {
                                Text(
                                    "لا توجد شكاوى طلبات مسجلة حالياً.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            items(orderDisputes, key = { "order-dispute-${it.id}" }) { dispute ->
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            "طلب: ${dispute.orderId} • الحالة: ${when (dispute.status) {
                                                "OPEN" -> "جديدة"
                                                "UNDER_REVIEW" -> "قيد الفحص"
                                                "RESOLVED" -> "تم الحل"
                                                "DISMISSED" -> "مغلقة"
                                                else -> dispute.status
                                            }}",
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text("مقدم الشكوى: ${dispute.reporterId}", style = MaterialTheme.typography.bodySmall)
                                        Text("الطرف الآخر: ${dispute.otherPartyId}", style = MaterialTheme.typography.bodySmall)
                                        Text("السبب: ${dispute.reason}")
                                        Text(dispute.details, style = MaterialTheme.typography.bodyMedium)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = { onResolveOrderDispute(dispute.id, "UNDER_REVIEW") },
                                                enabled = !isSubmitting && dispute.status == "OPEN",
                                                modifier = Modifier.weight(1f)
                                            ) { Text("قيد الفحص") }
                                            Button(
                                                onClick = { onResolveOrderDispute(dispute.id, "RESOLVED") },
                                                enabled = !isSubmitting && dispute.status != "RESOLVED",
                                                modifier = Modifier.weight(1f)
                                            ) { Text("تم الحل") }
                                        }
                                        OutlinedButton(
                                            onClick = { onResolveOrderDispute(dispute.id, "DISMISSED") },
                                            enabled = !isSubmitting && dispute.status != "DISMISSED",
                                            modifier = Modifier.fillMaxWidth()
                                        ) { Text("إغلاق الشكوى") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    val actionTarget = settlementTarget
    if (actionTarget != null && settlementAction != null) {
        AlertDialog(
            onDismissRequest = { settlementTarget = null; settlementAction = null },
            title = { Text(if (settlementAction == "PAYOUT") "تأكيد تحويل مستحق البائع" else "تأكيد رد مبلغ المشتري") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("طلب ${actionTarget.trackingCode()} • ${actionTarget.listingTitle}")
                    OutlinedTextField(
                        value = settlementReference,
                        onValueChange = { settlementReference = it.take(80) },
                        label = { Text("رقم مرجع التحويل الفعلي") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val orderId = actionTarget.id
                        val reference = settlementReference.trim()
                        if (reference.length >= 3) {
                            if (settlementAction == "PAYOUT") onMarkSellerPayout(orderId, reference)
                            else onRefundOrder(orderId, reference)
                            settlementTarget = null
                            settlementAction = null
                        }
                    },
                    enabled = !isSubmitting && settlementReference.trim().length >= 3
                ) { Text("تأكيد التسجيل") }
            },
            dismissButton = {
                TextButton(onClick = { settlementTarget = null; settlementAction = null }) { Text("إلغاء") }
            }
        )
    }

}

@Composable
private fun KpiMetricCard(
    title: String,
    value: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ReportModerationCard(
    report: ListingReport,
    isSubmitting: Boolean,
    onRemoveListing: () -> Unit,
    onDismissReport: () -> Unit
) {
    val status = report.statusEnum()
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = report.listingTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = when (status) {
                        ReportStatus.OPEN -> MaterialTheme.colorScheme.errorContainer
                        ReportStatus.RESOLVED -> MaterialTheme.colorScheme.primaryContainer
                        ReportStatus.DISMISSED -> MaterialTheme.colorScheme.surfaceVariant
                    }
                ) {
                    Text(
                        text = status.labelAr,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Text(
                text = "السبب: ${report.reason}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
            if (!report.details.isNullOrBlank()) {
                Text(
                    text = report.details,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (status == ReportStatus.OPEN) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismissReport,
                        enabled = !isSubmitting,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("تجاهل")
                    }
                    Button(
                        onClick = onRemoveListing,
                        enabled = !isSubmitting,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1.3f)
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("حذف الإعلان")
                    }
                }
            }
        }
    }

}
