package com.example.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.UiState
import com.example.model.BrokerProfile
import com.example.model.Listing
import com.example.model.Order
import com.example.model.OrderStatus
import com.example.ui.components.EmptyMarketplaceState
import com.example.ui.components.ErrorBannerCard
import com.example.ui.components.GarmentArtwork
import com.example.util.formatEgp
import com.example.util.shareListingAsBrokerPost

private val BROKER_ZONES = listOf("أسيوط والمنيا", "أسيوط", "ديروط", "منفلوط", "القوصية", "أبنوب", "أبو تيج", "الغنايم", "ساحل سليم", "البداري", "صدفا", "الفتح", "ملوي", "ديرمواس")
private val BROKER_COMMISSION_RATES = listOf(3L, 5L, 7L, 10L, 12L, 15L)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BrokerScreen(
    brokerProfileState: UiState<BrokerProfile?>,
    brokerOrdersState: UiState<List<Order>>,
    availableListings: List<Listing>,
    currentUserId: String,
    defaultName: String,
    defaultPhone: String,
    isSubmitting: Boolean,
    onRegisterOrUpdateBroker: (
        existingCode: String?,
        rawDesiredCode: String,
        brokerName: String,
        phone: String,
        zone: String,
        commissionPercent: Long
    ) -> Unit,
    onToggleBrokerActive: (code: String, isActive: Boolean) -> Unit,
    onListingClick: (Listing) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current

    when (brokerProfileState) {
        is UiState.Loading -> {
            Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            Box(modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.TopCenter) {
                ErrorBannerCard(message = brokerProfileState.message)
            }
        }
        is UiState.Success -> {
            val broker = brokerProfileState.data
            if (broker == null) {
                BrokerOnboardingContent(
                    defaultName = defaultName,
                    defaultPhone = defaultPhone,
                    isSubmitting = isSubmitting,
                    onActivateBroker = { desiredCode, name, phone, zone, pct ->
                        onRegisterOrUpdateBroker(null, desiredCode, name, phone, zone, pct)
                    },
                    modifier = modifier
                )
            } else {
                var selectedSubTab by remember { mutableIntStateOf(0) }
                var showEditDialog by remember { mutableStateOf(false) }

                val brokerOrders = (brokerOrdersState as? UiState.Success)?.data.orEmpty()
                val deliveredDeals = remember(brokerOrders) {
                    brokerOrders.filter { it.statusEnum() == OrderStatus.DELIVERED }
                }
                val activeDeals = remember(brokerOrders) {
                    brokerOrders.filter {
                        it.statusEnum() == OrderStatus.PENDING || it.statusEnum() == OrderStatus.CONFIRMED
                    }
                }
                val realizedEarnings = remember(deliveredDeals) {
                    deliveredDeals.sumOf { it.brokerCommissionEgp }
                }
                val pendingEarnings = remember(activeDeals) {
                    activeDeals.sumOf { it.brokerCommissionEgp }
                }
                val marketableListings = remember(availableListings, currentUserId) {
                    availableListings.filter { it.sellerId != currentUserId }
                }

                Box(
                    modifier = modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .widthIn(max = 760.dp)
                            .fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Broker Identity & Code Card
                        item {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = Color(0xFF111111),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Filled.Handshake,
                                                contentDescription = null,
                                                tint = Color(0xFF5CD6B0),
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Column {
                                                Text(
                                                    text = "وسيط معتمد: ${broker.brokerName}",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "${broker.zone} • عمولتك ${broker.commissionPercent}٪",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color(0xFFD0D5DD)
                                                )
                                            }
                                        }
                                        Switch(
                                            checked = broker.isActive,
                                            onCheckedChange = { onToggleBrokerActive(broker.code, it) },
                                            modifier = Modifier.testTag("broker_active_switch")
                                        )
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color(0xFF1F2422),
                                        border = BorderStroke(1.dp, Color(0xFF5CD6B0).copy(alpha = 0.4f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text(
                                                    text = "كود الوسيط الخاص بك",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color(0xFF5CD6B0)
                                                )
                                                Text(
                                                    text = broker.code,
                                                    style = MaterialTheme.typography.headlineSmall,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.testTag("broker_code_display")
                                                )
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                OutlinedButton(
                                                    onClick = {
                                                        clipboardManager.setText(AnnotatedString(broker.code))
                                                        Toast.makeText(context, "تم نسخ كود الوسيط ${broker.code}", Toast.LENGTH_SHORT).show()
                                                    },
                                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier.testTag("copy_broker_code_button")
                                                ) {
                                                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("نسخ")
                                                }
                                                Button(
                                                    onClick = {
                                                        val text = "🤝 أنا وسيط معتمد في منصة دولاب أسيوط وديروط وملوي وديرمواس وملوي وديرمواس للشوزات والشنط!\n" +
                                                            "⭐ استخدم كود الوسيط (${broker.code}) عند الطلب لضمان المتابعة وأفضل عروض أسيوط وديروط وملوي وديرمواس وملوي وديرمواس.\n" +
                                                            "📞 للتواصل: ${broker.phone}"
                                                        val intent = Intent(Intent.ACTION_SEND).apply {
                                                            type = "text/plain"
                                                            putExtra(Intent.EXTRA_TEXT, text)
                                                        }
                                                        context.startActivity(Intent.createChooser(intent, "مشاركة كود الوسيط"))
                                                    },
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = Color(0xFF5CD6B0),
                                                        contentColor = Color(0xFF0A241C)
                                                    ),
                                                    shape = RoundedCornerShape(10.dp),
                                                    modifier = Modifier.testTag("share_broker_code_button")
                                                ) {
                                                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text("مشاركة", fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = if (broker.isActive) {
                                                "أدخِل هذا الكود في شاشة الشراء لتُسجل العمولة لحسابك تلقائياً"
                                            } else {
                                                "الكود متوقف مؤقتاً — فعّله لاستقبال عمولات جديدة"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFD0D5DD),
                                            modifier = Modifier.weight(1f)
                                        )
                                        TextButton(onClick = { showEditDialog = true }) {
                                            Icon(
                                                Icons.Filled.Edit,
                                                contentDescription = null,
                                                tint = Color(0xFF5CD6B0),
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(Modifier.width(4.dp))
                                            Text("تعديل", color = Color(0xFF5CD6B0))
                                        }
                                    }
                                }
                            }
                        }

                        // Earnings KPIs Row
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                BrokerKpiCard(
                                    title = "أرباحي المحققة",
                                    value = formatEgp(realizedEarnings),
                                    subtitle = "${deliveredDeals.size} بيعة مكتملة",
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                BrokerKpiCard(
                                    title = "عمولات قيد التسليم",
                                    value = formatEgp(pendingEarnings),
                                    subtitle = "${activeDeals.size} صفقة جارية",
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // Sub-tabs: Products to Promote vs My Broker Deals
                        item {
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                SegmentedButton(
                                    selected = selectedSubTab == 0,
                                    onClick = { selectedSubTab = 0 },
                                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                                    modifier = Modifier.testTag("broker_tab_catalog")
                                ) {
                                    Text("سوّق بالعمولة (${marketableListings.size})")
                                }
                                SegmentedButton(
                                    selected = selectedSubTab == 1,
                                    onClick = { selectedSubTab = 1 },
                                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                                    modifier = Modifier.testTag("broker_tab_deals")
                                ) {
                                    Text("صفقاتي (${brokerOrders.size})")
                                }
                            }
                        }

                        if (selectedSubTab == 0) {
                            if (marketableListings.isEmpty()) {
                                item {
                                    EmptyMarketplaceState(
                                        title = "لا توجد منتجات متاحة للتسويق حالياً",
                                        subtitle = "بمجرد نشر أعضاء أسيوط وديروط وملوي وديرمواس وملوي وديرمواس لشوزات أو شنط جديدة ستظهر هنا لحساب عمولتك عليها",
                                        modifier = Modifier.padding(vertical = 24.dp)
                                    )
                                }
                            } else {
                                items(marketableListings, key = { "mkt_${it.id}" }) { listing ->
                                    val expectedCommission = ((listing.priceEgp * broker.commissionPercent) / 100L)
                                        .coerceAtLeast(1L)
                                    Card(
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                                        ),
                                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable { onListingClick(listing) }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            GarmentArtwork(
                                                imageBase64 = listing.imageBase64,
                                                category = listing.categoryEnum(),
                                                contentDescription = listing.title,
                                                modifier = Modifier
                                                    .size(74.dp)
                                                    .clip(RoundedCornerShape(12.dp))
                                            )
                                            Spacer(Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = listing.title,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${listing.governorate} • مقاس ${listing.size} • ${formatEgp(listing.priceEgp)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Spacer(Modifier.height(4.dp))
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = MaterialTheme.colorScheme.secondaryContainer
                                                ) {
                                                    Text(
                                                        text = "عمولتك المتوقعة: ${formatEgp(expectedCommission)} (${broker.commissionPercent}٪)",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            Button(
                                                onClick = { shareListingAsBrokerPost(context, listing, broker) },
                                                shape = RoundedCornerShape(10.dp),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("broker_promote_${listing.id}")
                                            ) {
                                                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("سوّق", style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            if (brokerOrdersState is UiState.Loading) {
                                item {
                                    Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator()
                                    }
                                }
                            } else if (brokerOrdersState is UiState.Error) {
                                item { ErrorBannerCard(message = brokerOrdersState.message) }
                            } else if (brokerOrders.isEmpty()) {
                                item {
                                    EmptyMarketplaceState(
                                        title = "لا توجد صفقات وساطة مسجلة بعد",
                                        subtitle = "سوّق أي قطعة بكودك (${broker.code}) — وعند طلب المشتري وإدخال الكود ستظهر الصفقة وعمولتك هنا فوراً",
                                        modifier = Modifier.padding(vertical = 24.dp)
                                    )
                                }
                            } else {
                                items(brokerOrders, key = { "deal_${it.id}" }) { order ->
                                    val status = order.statusEnum()
                                    Card(
                                        shape = RoundedCornerShape(16.dp),
                                        colors = CardDefaults.cardColors(
                                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                                        ),
                                        modifier = Modifier.fillMaxWidth()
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
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = MaterialTheme.colorScheme.primaryContainer
                                                ) {
                                                    Text(
                                                        text = "${order.trackingCode()} • ${status.labelAr}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                    )
                                                }
                                                Text(
                                                    text = "عمولتك: ${formatEgp(order.brokerCommissionEgp)}",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = MaterialTheme.colorScheme.secondary,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                            Text(
                                                text = order.listingTitle,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "المشتري: ${order.buyerName} • البائع: ${order.sellerName} • السعر: ${formatEgp(order.listingPriceEgp)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = "منطقة الاستلام: ${order.deliveryGovernorate}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (showEditDialog) {
                    var editName by remember(broker) { mutableStateOf(broker.brokerName) }
                    var editPhone by remember(broker) { mutableStateOf(broker.phone) }
                    var editZone by remember(broker) { mutableStateOf(broker.zone) }
                    var editPct by remember(broker) { mutableLongStateOf(broker.commissionPercent) }
                    var editError by remember { mutableStateOf<String?>(null) }

                    AlertDialog(
                        onDismissRequest = { showEditDialog = false },
                        title = { Text("تعديل بيانات الوسيط (${broker.code})") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = editName,
                                    onValueChange = { editName = it.take(60); editError = null },
                                    label = { Text("اسم الوسيط") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = editPhone,
                                    onValueChange = { editPhone = it.take(20); editError = null },
                                    label = { Text("رقم الموبايل") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text("نطاق الوساطة:", style = MaterialTheme.typography.labelMedium)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    BROKER_ZONES.forEach { z ->
                                        FilterChip(
                                            selected = editZone == z,
                                            onClick = { editZone = z },
                                            label = { Text(z) }
                                        )
                                    }
                                }
                                Text("نسبة عمولتك:", style = MaterialTheme.typography.labelMedium)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    BROKER_COMMISSION_RATES.forEach { rate ->
                                        FilterChip(
                                            selected = editPct == rate,
                                            onClick = { editPct = rate },
                                            label = { Text("$rate٪") }
                                        )
                                    }
                                }
                                if (editError != null) {
                                    Text(editError ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    when {
                                        editName.trim().length < 2 -> editError = "أدخل اسم الوسيط"
                                        editPhone.trim().length !in 8..20 -> editError = "أدخل رقم موبايل صحيح"
                                        else -> {
                                            showEditDialog = false
                                            onRegisterOrUpdateBroker(
                                                broker.code,
                                                broker.code,
                                                editName.trim(),
                                                editPhone.trim(),
                                                editZone,
                                                editPct
                                            )
                                        }
                                    }
                                },
                                enabled = !isSubmitting
                            ) {
                                Text("حفظ التعديل")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showEditDialog = false }) { Text("إلغاء") }
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BrokerOnboardingContent(
    defaultName: String,
    defaultPhone: String,
    isSubmitting: Boolean,
    onActivateBroker: (
        desiredCode: String,
        brokerName: String,
        phone: String,
        zone: String,
        commissionPercent: Long
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    var brokerName by remember(defaultName) { mutableStateOf(defaultName) }
    var phone by remember(defaultPhone) { mutableStateOf(defaultPhone) }
    var selectedZone by remember { mutableStateOf(BROKER_ZONES.first()) }
    var commissionPct by remember { mutableLongStateOf(5L) }
    var desiredCode by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFF111111),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Handshake,
                                contentDescription = null,
                                tint = Color(0xFF5CD6B0),
                                modifier = Modifier.size(26.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "برنامج الوسيط بالعمولة — أسيوط وديروط وملوي وديرمواس وملوي وديرمواس",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "اكسب عمولة فورية على كل شوز أو شنطة تبيعها أو تتوسط فيها لأهالي أسيوط وديروط وملوي وديرمواس وملوي وديرمواس بدون رأس مال.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFE4E7EC)
                        )
                        HorizontalDivider(color = Color.White.copy(alpha = 0.15f))
                        BrokerPerkRow("١. تحصل على كود وسيط خاص بك (مثل BRK101)")
                        BrokerPerkRow("٢. تسوّق أي منتج في المنصة بكودك على واتساب وفيسبوك")
                        BrokerPerkRow("٣. تُحسب عمولتك تلقائياً (٢٪ - ١٥٪) مع كل طلب بكود الحماية")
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
                        Text(
                            text = "سجّل بياناتك كوسيط بالعمولة",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedTextField(
                            value = brokerName,
                            onValueChange = { brokerName = it; errorMsg = null },
                            label = { Text("اسمك التجاري كوسيط") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("broker_name_input")
                        )
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it; errorMsg = null },
                            label = { Text("رقم الموبايل / واتساب للتواصل") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("broker_phone_input")
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "نطاق عملك:",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                BROKER_ZONES.forEach { zone ->
                                    FilterChip(
                                        selected = selectedZone == zone,
                                        onClick = { selectedZone = zone },
                                        label = { Text(zone) }
                                    )
                                }
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "نسبة عمولتك لكل صفقة ناجحة:",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                BROKER_COMMISSION_RATES.forEach { rate ->
                                    FilterChip(
                                        selected = commissionPct == rate,
                                        onClick = { commissionPct = rate },
                                        label = { Text("$rate٪") },
                                        modifier = Modifier.testTag("broker_rate_$rate")
                                    )
                                }
                            }
                        }
                        OutlinedTextField(
                            value = desiredCode,
                            onValueChange = { raw ->
                                desiredCode = raw.uppercase().filter { it.isLetterOrDigit() }.take(16)
                                errorMsg = null
                            },
                            label = { Text("كود الوسيط المفضل (اختياري - حروف إنجليزية)") },
                            placeholder = { Text("اتركه فارغاً للتوليد التلقائي مثل BRK...") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("broker_desired_code_input")
                        )
                        if (errorMsg != null) {
                            Text(
                                text = errorMsg ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        Button(
                            onClick = {
                                val cleanName = brokerName.trim()
                                val cleanPhone = phone.trim()
                                when {
                                    cleanName.length < 2 -> errorMsg = "يرجى كتابة اسمك كوسيط"
                                    cleanPhone.length !in 8..20 -> errorMsg = "يرجى إدخال رقم موبايل صحيح (٨ أرقام على الأقل)"
                                    desiredCode.isNotEmpty() && !desiredCode.matches(Regex("^[A-Z0-9]{3,16}$")) ->
                                        errorMsg = "الكود يجب أن يكون ٣-١٦ حرفاً أو رقماً بالإنجليزية"
                                    else -> onActivateBroker(desiredCode, cleanName, cleanPhone, selectedZone, commissionPct)
                                }
                            },
                            enabled = !isSubmitting,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("activate_broker_button")
                        ) {
                            if (isSubmitting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(Icons.Filled.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("تفعيل حساب الوسيط بالعمولة الآن", style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BrokerPerkRow(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = Icons.Filled.Verified,
            contentDescription = null,
            tint = Color(0xFF5CD6B0),
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White
        )
    }
}

@Composable
private fun BrokerKpiCard(
    title: String,
    value: String,
    subtitle: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = containerColor
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.AccountBalanceWallet,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = contentColor
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = contentColor,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.85f)
            )
        }
    }
}
