package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.ui.platform.LocalContext
import com.example.model.ProductAuction
import com.example.model.BuyerProductRequest
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.ClothingCategory
import com.example.model.Listing
import com.example.model.ListingStatus
import com.example.model.Order
import com.example.model.OrderStatus
import com.example.util.formatEgp

@Composable
fun ServicesCenterScreen(
    allListings: List<Listing>,
    myListings: List<Listing>,
    mySales: List<Order>,
    myPurchases: List<Order>,
    auctions: List<ProductAuction> = emptyList(),
    openBuyerRequests: List<BuyerProductRequest> = emptyList(),
    defaultBuyerName: String = "عضو مستعملك",
    onCreateBuyerRequest: (BuyerProductRequest) -> Unit = {},
    currentUserId: String = "",
    onPlaceAuctionBid: (ProductAuction, Long) -> Unit = { _, _ -> },
    onListingClick: (Listing) -> Unit,
    onSellClick: () -> Unit,
    onSubmitOrderDispute: (Order, String, String) -> Unit
) {
    val available = allListings.filter { it.statusEnum() == ListingStatus.AVAILABLE }
    val deliveredSales = mySales.filter { it.statusEnum() == OrderStatus.DELIVERED }
    val pendingSales = mySales.count {
        it.statusEnum() == OrderStatus.PENDING || it.statusEnum() == OrderStatus.CONFIRMED
    }
    val sellerRevenue = deliveredSales.sumOf { it.sellerNetEgp }
    val openInventory = myListings.count { it.statusEnum() == ListingStatus.AVAILABLE }
    val scroll = rememberScrollState()
    var disputeOrder by remember { mutableStateOf<Order?>(null) }
    var disputeReason by remember { mutableStateOf("مشكلة في المنتج أو عدم مطابقته") }
    var disputeDetails by remember { mutableStateOf("") }
    var selectedAuction by remember { mutableStateOf<ProductAuction?>(null) }
    var bidAmount by remember { mutableStateOf("") }
    var showBuyerRequestDialog by remember { mutableStateOf(false) }
    var buyerRequestTitle by remember { mutableStateOf("") }
    var buyerRequestDescription by remember { mutableStateOf("") }
    var buyerRequestCategory by remember { mutableStateOf("WOMENS_CLOTHING") }
    var buyerRequestSize by remember { mutableStateOf("") }
    var buyerRequestLocation by remember { mutableStateOf("ملوي") }
    var buyerRequestMinPrice by remember { mutableStateOf("") }
    var buyerRequestMaxPrice by remember { mutableStateOf("") }
    val context = LocalContext.current

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(scroll).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("مركز خدمات دولاب مصر", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
            "أدوات عملية للمشتري والبائع والتاجر، مبنية على بيانات المنتجات والطلبات الموجودة بالفعل.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        ServiceSectionCard(
            title = "للمشتري • قارن قبل ما تشتري",
            description = "شوف نطاق الأسعار الفعلي للمنتجات المتاحة في كل تصنيف، وافتح المنتجات للمقارنة والتواصل مع البائع.",
            icon = { Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
        ) {
            ClothingCategory.entries.forEach { category ->
                val prices = available.filter { it.categoryEnum() == category }.map { it.priceEgp }.sorted()
                if (prices.isNotEmpty()) {
                    val median = prices[prices.size / 2]
                    Text(
                        text = "${category.labelAr}: وسيط السعر ${formatEgp(median)} • ${prices.size} منتج متاح",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    available.filter { it.categoryEnum() == category }.take(2).forEach { listing ->
                        Text(
                            text = "• ${listing.title} — ${formatEgp(listing.priceEgp)}",
                            modifier = Modifier.fillMaxWidth().clickable { onListingClick(listing) }.padding(vertical = 3.dp),
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
            if (available.isEmpty()) {
                Text("لسه مفيش منتجات متاحة للمقارنة.", style = MaterialTheme.typography.bodySmall)
            }
        }

        ServiceSectionCard(
            title = "للبائع • حسّن إعلانك ومبيعاتك",
            description = "راجع مخزونك وقارن سعر كل إعلان بوسيط أسعار المنتجات المتاحة من نفس التصنيف. المقارنة إرشادية وليست تقييماً مضموناً.",
            icon = { Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Metric("إعلانات متاحة", openInventory.toString())
                Metric("إجمالي إعلاناتك", myListings.size.toString())
                Metric("طلبات واردة", pendingSales.toString())
            }
            Text("صافي البائع من الطلبات المسلّمة: ${formatEgp(sellerRevenue)}", fontWeight = FontWeight.SemiBold)
            myListings.take(8).forEach { listing ->
                val peerPrices = available.filter {
                    it.id != listing.id && it.categoryEnum() == listing.categoryEnum()
                }.map { it.priceEgp }.sorted()
                val median = peerPrices.getOrNull(peerPrices.size / 2)
                val advice = when {
                    median == null -> "بيانات مقارنة غير كافية"
                    listing.priceEgp > median -> "أعلى من وسيط السوق بـ ${formatEgp(listing.priceEgp - median)}"
                    listing.priceEgp < median -> "أقل من وسيط السوق بـ ${formatEgp(median - listing.priceEgp)}"
                    else -> "قريب من وسيط السوق"
                }
                Text(
                    text = "${listing.title} • ${formatEgp(listing.priceEgp)}\n$advice",
                    modifier = Modifier.fillMaxWidth().clickable { onListingClick(listing) }.padding(vertical = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth().clickable(onClick = onSellClick)
            ) {
                Text("＋ أضف منتج جديد أو حدّث مخزونك", modifier = Modifier.padding(12.dp), fontWeight = FontWeight.SemiBold)
            }
        }

        ServiceSectionCard(
            title = "للتجار • لوحة تشغيل سريعة",
            description = "ملخص تشغيلي لحسابك: الطلبات والمبيعات والمخزون. استخدم متجري والمفضلة لإدارة الإعلانات وتعديلها.",
            icon = { Icon(Icons.Filled.Storefront, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Metric("طلبات شراء", myPurchases.size.toString())
                Metric("مبيعات مكتملة", deliveredSales.size.toString())
                Metric("مخزون متاح", openInventory.toString())
            }
            Text("مستحقات البائع المسجلة للطلبات المسلّمة: ${formatEgp(sellerRevenue)}")
            Text(
                "ملحوظة: ده ملخص للطلبات المسجلة داخل التطبيق، مش تحويل أموال أو كشف حساب بنكي.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }



        ServiceSectionCard(
            title = "طلبات الشراء",
            description = "اطلبي المنتج اللي بتدوري عليه أو شوفي طلبات المشترين المفتوحة.",
            icon = { Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
        ) {
            Button(onClick = { showBuyerRequestDialog = true }, modifier = Modifier.fillMaxWidth()) {
                Text("＋ إنشاء طلب شراء")
            }
            openBuyerRequests.take(8).forEach { request ->
                Column(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                    Text(request.title, fontWeight = FontWeight.SemiBold)
                    Text("${request.governorate} • ${request.category} • ${request.size}", style = MaterialTheme.typography.bodySmall)
                    Text(
                        listOfNotNull(request.minPriceEgp?.let { "من ${formatEgp(it)}" }, request.maxPriceEgp?.let { "إلى ${formatEgp(it)}" }).joinToString(" "),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            if (openBuyerRequests.isEmpty()) Text("مفيش طلبات شراء مفتوحة حاليًا.", style = MaterialTheme.typography.bodySmall)
        }

        ServiceSectionCard(
            title = "خريطة المنتجات القريبة",
            description = "استكشفي أماكن المنتجات حسب المركز والقرية، وافتحي موقع المنطقة على الخريطة قبل الاتفاق على الاستلام.",
            icon = { Icon(Icons.Filled.Storefront, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
        ) {
            available.take(12).forEach { listing ->
                Row(
                    modifier = Modifier.fillMaxWidth().clickable {
                        val location = listOfNotNull(listing.area?.takeIf { it.isNotBlank() }, listing.governorate?.takeIf { it.isNotBlank() }, "مصر").joinToString(", ")
                        val uri = Uri.parse("https://www.google.com/maps/search/?api=1&query=" + Uri.encode(location))
                        context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                    }.padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(listing.title, fontWeight = FontWeight.SemiBold)
                        Text(listOfNotNull(listing.area?.takeIf { it.isNotBlank() }, listing.governorate?.takeIf { it.isNotBlank() }).joinToString(" • "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text("📍 الخريطة", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                }
            }
            if (available.isEmpty()) Text("لا توجد منتجات متاحة على الخريطة حتى الآن.")
        }

        ServiceSectionCard(
            title = "مزادات مستعملك",
            description = "تابعي المزادات المفتوحة وقدّمي مزايدة أعلى من السعر الحالي بالحد الأدنى المحدد.",
            icon = { Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
        ) {
            if (auctions.isEmpty()) {
                Text("لا توجد مزادات منشورة حاليًا.")
            } else {
                auctions.filter { it.status in listOf("SCHEDULED", "LIVE") }.forEach { auction ->
                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                        Text(auction.title, fontWeight = FontWeight.SemiBold)
                        Text("السعر الحالي: ${formatEgp(auction.currentPriceEgp)} • أقل زيادة: ${formatEgp(auction.minimumIncrementEgp)}", style = MaterialTheme.typography.bodySmall)
                        Text("الحالة: " + if (auction.status == "LIVE") "جاري" else "يبدأ قريبًا", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        OutlinedButton(
                            onClick = { selectedAuction = auction; bidAmount = (auction.currentPriceEgp + auction.minimumIncrementEgp).toString() },
                            enabled = auction.sellerId != currentUserId && auction.status == "LIVE",
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(if (auction.sellerId == currentUserId) "مزادك" else "قدّمي مزايدة") }
                    }
                }
            }
        }

        ServiceSectionCard(
            title = "تسليم آمن وحماية التعامل",
            description = "قبل الدفع عند الاستلام: افحص المنتج، طابق المقاس والحالة والصور، واتفق مع البائع على مكان ووقت التسليم.",
            icon = { Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
        ) {
            SafetyStep("افحص المنتج بنفسك قبل استلامه.")
            SafetyStep("تأكد من المقاس والحالة والوصف.")
            SafetyStep("لا تشارك رمز تأكيد التسليم إلا بعد استلام المنتج.")
            SafetyStep("استخدم البلاغات داخل التطبيق عند وجود مشكلة.")
        }

        ServiceSectionCard(
            title = "التوصيل والاستلام",
            description = "حاليًا التطبيق يعرض بيانات الطلب ومكان التسليم المتفق عليه. خدمة مندوب وتتبع مباشر تحتاج ربط شركة توصيل، لذلك لا نعرضها كخدمة مفعّلة قبل الربط.",
            icon = { Icon(Icons.Filled.LocalShipping, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
        ) {
            Text("طلباتك الحالية: ${myPurchases.size + mySales.size} • الطلبات الواردة قيد المتابعة: $pendingSales")
        }

        ServiceSectionCard(
            title = "الشكاوى والنزاعات",
            description = "لو حصلت مشكلة في طلب قائم أو تم تسليمه، سجّل شكوى مرتبطة برقم الطلب. البلاغ يُحفظ للمراجعة ولا يعني استردادًا تلقائيًا.",
            icon = { Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
        ) {
            val eligibleOrders = (myPurchases + mySales).distinctBy { it.id }.filter {
                it.statusEnum() == OrderStatus.PENDING ||
                    it.statusEnum() == OrderStatus.CONFIRMED ||
                    it.statusEnum() == OrderStatus.DELIVERED
            }
            if (eligibleOrders.isEmpty()) {
                Text("لا توجد طلبات مؤهلة لفتح شكوى حاليًا.", style = MaterialTheme.typography.bodySmall)
            } else {
                eligibleOrders.take(8).forEach { order ->
                    OutlinedButton(
                        onClick = {
                            disputeOrder = order
                            disputeDetails = ""
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("فتح شكوى للطلب ${order.trackingCode()} • ${order.listingTitle}")
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }



    if (showBuyerRequestDialog) {
        AlertDialog(
            onDismissRequest = { showBuyerRequestDialog = false },
            title = { Text("طلب شراء جديد") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    TextField(value = buyerRequestTitle, onValueChange = { buyerRequestTitle = it.take(100) }, label = { Text("اسم المنتج") }, singleLine = true)
                    TextField(value = buyerRequestDescription, onValueChange = { buyerRequestDescription = it.take(500) }, label = { Text("تفاصيل المنتج") }, minLines = 2)
                    TextField(value = buyerRequestCategory, onValueChange = { buyerRequestCategory = it.trim().uppercase().take(30) }, label = { Text("القسم (مثال WOMENS_CLOTHING)") }, singleLine = true)
                    TextField(value = buyerRequestSize, onValueChange = { buyerRequestSize = it.take(20) }, label = { Text("المقاس") }, singleLine = true)
                    TextField(value = buyerRequestLocation, onValueChange = { buyerRequestLocation = it.take(80) }, label = { Text("المركز / القرية") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextField(value = buyerRequestMinPrice, onValueChange = { buyerRequestMinPrice = it.filter(Char::isDigit).take(6) }, label = { Text("أقل سعر") }, modifier = Modifier.weight(1f), singleLine = true)
                        TextField(value = buyerRequestMaxPrice, onValueChange = { buyerRequestMaxPrice = it.filter(Char::isDigit).take(6) }, label = { Text("أعلى سعر") }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = buyerRequestTitle.trim().length >= 3 &&
                        (buyerRequestMinPrice.toLongOrNull() == null || buyerRequestMaxPrice.toLongOrNull() == null ||
                            buyerRequestMinPrice.toLong() <= buyerRequestMaxPrice.toLong()),
                    onClick = {
                        onCreateBuyerRequest(
                            BuyerProductRequest(
                                buyerName = defaultBuyerName,
                                title = buyerRequestTitle.trim(),
                                description = buyerRequestDescription.trim(),
                                category = buyerRequestCategory,
                                size = buyerRequestSize,
                                governorate = buyerRequestLocation,
                                minPriceEgp = buyerRequestMinPrice.toLongOrNull(),
                                maxPriceEgp = buyerRequestMaxPrice.toLongOrNull()
                            )
                        )
                        showBuyerRequestDialog = false
                        buyerRequestTitle = ""
                        buyerRequestDescription = ""
                    }
                ) { Text("نشر الطلب") }
            },
            dismissButton = { TextButton(onClick = { showBuyerRequestDialog = false }) { Text("إلغاء") } }
        )
    }

    selectedAuction?.let { auction ->
        AlertDialog(
            onDismissRequest = { selectedAuction = null },
            title = { Text("المزايدة على " + auction.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("السعر الحالي: ${formatEgp(auction.currentPriceEgp)}")
                    TextField(
                        value = bidAmount,
                        onValueChange = { bidAmount = it.filter(Char::isDigit).take(6) },
                        label = { Text("قيمة المزايدة بالجنيه") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("أقل مزايدة مقبولة: ${formatEgp(auction.currentPriceEgp + auction.minimumIncrementEgp)}", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(
                    enabled = bidAmount.toLongOrNull()?.let { it >= auction.currentPriceEgp + auction.minimumIncrementEgp } == true,
                    onClick = {
                        bidAmount.toLongOrNull()?.let { onPlaceAuctionBid(auction, it) }
                        selectedAuction = null
                    }
                ) { Text("تأكيد المزايدة") }
            },
            dismissButton = { TextButton(onClick = { selectedAuction = null }) { Text("إلغاء") } }
        )
    }

    disputeOrder?.let { order ->
        AlertDialog(
            onDismissRequest = { disputeOrder = null },
            title = { Text("شكوى الطلب ${order.trackingCode()}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("سبب الشكوى")
                    TextField(
                        value = disputeReason,
                        onValueChange = { disputeReason = it.take(80) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("اشرح المشكلة")
                    TextField(
                        value = disputeDetails,
                        onValueChange = { disputeDetails = it.take(500) },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = disputeReason.trim().length >= 3 && disputeDetails.trim().length >= 10,
                    onClick = {
                        onSubmitOrderDispute(order, disputeReason, disputeDetails)
                        disputeOrder = null
                    }
                ) { Text("إرسال الشكوى") }
            },
            dismissButton = {
                TextButton(onClick = { disputeOrder = null }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun ServiceSectionCard(
    title: String,
    description: String,
    icon: @Composable () -> Unit,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                icon()
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            content()
        }
    }
}

@Composable
private fun Metric(title: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SafetyStep(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.bodySmall)
    }
}
