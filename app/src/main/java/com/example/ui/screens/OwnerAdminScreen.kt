package com.example.ui.screens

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
import com.example.model.OrderStatus
import com.example.model.PlatformConfig
import com.example.model.PromoCode
import com.example.model.ReportStatus
import com.example.ui.components.ErrorBannerCard
import com.example.util.MarketplaceAnalyticsEngine
import com.example.util.PriceAssessment
import com.example.util.PriceBenchmarkEngine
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
    isSubmitting: Boolean,
    onBack: () -> Unit,
    onUpdateConfig: (commissionPercent: Long, boostFeeEgp: Long) -> Unit,
    onCreatePromoCode: (rawCode: String, discountPercent: Long, onSuccess: () -> Unit) -> Unit,
    onTogglePromoCode: (code: String, isActive: Boolean) -> Unit,
    onDeletePromoCode: (code: String) -> Unit,
    onToggleBrokerActive: (code: String, isActive: Boolean) -> Unit,
    onRemoveListing: (listingId: String, reportId: String?) -> Unit,
    onResolveReport: (reportId: String, status: ReportStatus) -> Unit
) {
    BackHandler(onBack = onBack)

    var commissionInput by remember(platformConfig.commissionPercent) {
        mutableStateOf(platformConfig.commissionPercent.toString())
    }
    var boostFeeInput by remember(platformConfig.boostFeeEgp) {
        mutableStateOf(platformConfig.boostFeeEgp.toString())
    }
    var configError by remember { mutableStateOf<String?>(null) }

    var newPromoCodeInput by remember { mutableStateOf("") }
    var newPromoDiscountInput by remember { mutableStateOf("10") }
    var promoError by remember { mutableStateOf<String?>(null) }

    val orders = (ordersState as? UiState.Success)?.data.orEmpty()
    val listings = (listingsState as? UiState.Success)?.data.orEmpty()
    val reports = (reportsState as? UiState.Success)?.data.orEmpty()
    val promoCodes = (promoCodesState as? UiState.Success)?.data.orEmpty()
    val brokers = (brokersState as? UiState.Success)?.data.orEmpty()

    val deliveredOrders = orders.filter { it.statusEnum() == OrderStatus.DELIVERED }
    val pendingOrders = orders.filter {
        it.statusEnum() == OrderStatus.PENDING || it.statusEnum() == OrderStatus.CONFIRMED
    }
    val realizedCommission = deliveredOrders.sumOf { it.platformFeeEgp }
    val pendingCommission = pendingOrders.sumOf { it.platformFeeEgp }
    val boostRevenue = listings.sumOf { it.boostFeePaidEgp }
    val totalOwnerProfit = realizedCommission + boostRevenue
    val deliveredGmv = deliveredOrders.sumOf { it.listingPriceEgp }
    val marketAnalytics = remember(listings, orders) {
        MarketplaceAnalyticsEngine.analyze(listings = listings, favorites = null, orders = orders)
    }
    val priceBenchmarks = remember(listings) {
        listings.filter { it.statusEnum() == com.example.model.ListingStatus.AVAILABLE }
            .map { listing -> listing to PriceBenchmarkEngine.benchmark(listing, listings) }
            .filter { it.second.assessment != PriceAssessment.INSUFFICIENT_DATA }
            .sortedByDescending { kotlin.math.abs(it.second.differencePercent) }
    }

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
                                    text = "إجمالي أرباحك الصافية المحققة",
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
                                text = "إجمالي المبيعات المكتملة: ${formatEgp(deliveredGmv)} • صفقات نشطة بعمولة متوقعة: ${formatEgp(pendingCommission)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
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
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                                Spacer(Modifier.width(8.dp))
                                Text("محرك تحليل السوق", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                KpiMetricCard("المتاح", marketAnalytics.availableListings.toString(), "إعلان", Modifier.weight(1f))
                                KpiMetricCard("المحجوز", marketAnalytics.reservedListings.toString(), "إعلان", Modifier.weight(1f))
                                KpiMetricCard("المباع", marketAnalytics.soldListings.toString(), "إعلان", Modifier.weight(1f))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                KpiMetricCard("متوسط السعر", formatEgp(marketAnalytics.averageAskingPriceEgp), "للمتاح", Modifier.weight(1f))
                                KpiMetricCard("السعر الوسيط", formatEgp(marketAnalytics.medianAskingPriceEgp), "للمتاح", Modifier.weight(1f))
                            }
                            Text(
                                "مؤشر التسعير المقارن: ${priceBenchmarks.size} إعلان لديه 3 منتجات مماثلة على الأقل • " +
                                    "${priceBenchmarks.count { it.second.assessment == PriceAssessment.ABOVE_MARKET || it.second.assessment == PriceAssessment.MUCH_ABOVE_MARKET }} أعلى من الوسيط • " +
                                    "${priceBenchmarks.count { it.second.assessment == PriceAssessment.BELOW_MARKET || it.second.assessment == PriceAssessment.MUCH_BELOW_MARKET }} أقل منه",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (priceBenchmarks.isNotEmpty()) {
                                Text("أبرز فروق التسعير", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                priceBenchmarks.take(5).forEach { (listing, benchmark) ->
                                    val difference = if (benchmark.differencePercent > 0) "+${benchmark.differencePercent}%" else "${benchmark.differencePercent}%"
                                    val assessmentLabel = when (benchmark.assessment) {
                                        PriceAssessment.MUCH_BELOW_MARKET -> "أقل بكثير من المقارن"
                                        PriceAssessment.BELOW_MARKET -> "أقل من المقارن"
                                        PriceAssessment.IN_MARKET_RANGE -> "داخل النطاق"
                                        PriceAssessment.ABOVE_MARKET -> "أعلى من المقارن"
                                        PriceAssessment.MUCH_ABOVE_MARKET -> "أعلى بكثير من المقارن"
                                        PriceAssessment.INSUFFICIENT_DATA -> "بيانات غير كافية"
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(listing.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "${formatEgp(listing.priceEgp)} • ${difference} من وسيط ${formatEgp(benchmark.medianPriceEgp)} • ${assessmentLabel} (${benchmark.sampleCount} مقارنات)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                            Text("مقارنة الأقسام", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            marketAnalytics.categoryMetrics.take(6).forEach { metric ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(metric.category, style = MaterialTheme.typography.bodySmall)
                                    Text("${metric.listingCount} إعلان • ${metric.completedOrders} تسليم", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Text("قراءة المحرك", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            marketAnalytics.insights.forEach { insight ->
                                Text("• $insight", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text("التحليل مبني على الإعلانات والطلبات المسجلة؛ لا يعرض مشاهدات أو نسب تحويل غير مقاسة.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                                        else -> onUpdateConfig(pct, fee)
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
                                    Text("حفظ نسبة العمولة وسعر التمييز")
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
                                    text = "الوسطاء بالعمولة في أسيوط وديروط (${brokers.size})",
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
            }
        }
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
