package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.ASSIUT_DAIRUT_LOCATIONS
import com.example.model.BAG_SIZES
import com.example.model.ClothingCategory
import com.example.model.ItemCondition
import com.example.model.Listing
import com.example.model.SHOE_SIZES
import com.example.util.encodeUriToCompressedBase64
import com.example.util.formatEgp
import com.example.util.rememberAsyncBase64Image
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SellItemScreen(
    existingListing: Listing? = null,
    defaultGovernorate: String,
    commissionPercent: Long = 5L,
    boostFeeEgp: Long = 35L,
    isSubmitting: Boolean,
    onCancelEdit: (() -> Unit)? = null,
    onSubmit: (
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
        isFeatured: Boolean
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    if (onCancelEdit != null) {
        BackHandler(onBack = onCancelEdit)
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var title by remember(existingListing?.id) { mutableStateOf(existingListing?.title ?: "") }
    var description by remember(existingListing?.id) { mutableStateOf(existingListing?.description ?: "") }
    var category by remember(existingListing?.id) {
        mutableStateOf(existingListing?.categoryEnum() ?: ClothingCategory.SNEAKERS)
    }
    var size by remember(existingListing?.id) {
        mutableStateOf(
            existingListing?.size ?: if (category.isShoeCategory) "42" else "متوسط"
        )
    }
    var condition by remember(existingListing?.id) {
        mutableStateOf(existingListing?.conditionEnum() ?: ItemCondition.LIKE_NEW)
    }
    var brand by remember(existingListing?.id) { mutableStateOf(existingListing?.brand ?: "") }
    var governorate by remember(existingListing?.id) {
        mutableStateOf(
            existingListing?.governorate?.takeIf { it.contains("أسيوط") || it.contains("ديروط") }
                ?: defaultGovernorate.takeIf { it.contains("أسيوط") || it.contains("ديروط") }
                ?: "أسيوط - المدينة"
        )
    }
    var area by remember(existingListing?.id) { mutableStateOf(existingListing?.area ?: "") }
    var priceText by remember(existingListing?.id) {
        mutableStateOf(existingListing?.priceEgp?.takeIf { it > 0 }?.toString() ?: "")
    }
    var originalPriceText by remember(existingListing?.id) {
        mutableStateOf(existingListing?.originalPriceEgp?.takeIf { it > 0 }?.toString() ?: "")
    }
    var imageBase64 by remember(existingListing?.id) {
        mutableStateOf(existingListing?.imageBase64)
    }
    var isFeatured by remember(existingListing?.id) {
        mutableStateOf(existingListing?.isFeatured() ?: false)
    }
    var isProcessingPhoto by remember { mutableStateOf(false) }
    var govExpanded by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val isKuwaitiProduct = category == ClothingCategory.KUWAITI_PRODUCTS

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isProcessingPhoto = true
            scope.launch {
                val encoded = withContext(Dispatchers.IO) {
                    encodeUriToCompressedBase64(context, uri)
                }
                isProcessingPhoto = false
                if (encoded != null) {
                    imageBase64 = encoded
                } else {
                    errorMessage = "تعذر تجهيز الصورة، يرجى اختيار صورة أخرى"
                }
            }
        }
    }

    val content: @Composable (Modifier) -> Unit = { containerModifier ->
        Box(
            modifier = containerModifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (existingListing == null) {
                    Text(
                        text = if (isKuwaitiProduct) "أضف منتجًا كويتيًا" else "نزّل حاجتك المستعملة للبيع",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = if (isKuwaitiProduct) "أدخل اسم المنتج وسعره، ويمكنك إضافة صورة اختيارية" else "الاستخدام والنشر لأهالي أسيوط وديروط فقط — اختار القسم المناسب واعرض منتجك في دولاب مصر",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Zero-Permission Photo Picker Card
                val previewBitmap = rememberAsyncBase64Image(imageBase64)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .border(
                            width = 1.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                            shape = RoundedCornerShape(18.dp)
                        )
                        .clip(RoundedCornerShape(18.dp))
                        .clickable {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                        .testTag("pick_photo_box")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        when {
                            isProcessingPhoto -> {
                                CircularProgressIndicator()
                            }
                            previewBitmap != null -> {
                                Image(
                                    bitmap = previewBitmap,
                                    contentDescription = "صورة القطعة المختارة",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Surface(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(10.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
                                ) {
                                    IconButton(
                                        onClick = { imageBase64 = null },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "إزالة الصورة",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                            else -> {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Filled.AddPhotoAlternate,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(40.dp)
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = "اضغط لاختيار صورة من المعرض (اختياري)",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "بدون صورة سيظهر غلاف أنيق حسب الفئة",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; errorMessage = null },
                    label = {
                        Text(
                            when {
                                isKuwaitiProduct -> "اسم المنتج"
                                category.isShoeCategory -> "اسم الشوز أو الكوتشي"
                                category.isBagCategory -> "اسم الشنطة"
                                category == ClothingCategory.WOMENS_CLOTHING || category == ClothingCategory.MENS_CLOTHING || category == ClothingCategory.KIDS_CLOTHING -> "اسم قطعة الملابس"
                                category == ClothingCategory.WATCHES -> "اسم الساعة"
                                category == ClothingCategory.ACCESSORIES -> "اسم الإكسسوار"
                                category == ClothingCategory.KIDS_TOYS -> "اسم اللعبة"
                                else -> "اسم المنتج"
                            }
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sell_title_input")
                )

                Text(
                    text = "القسم والفئة",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ClothingCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = {
                                category = cat
                                // Reset category-specific size so a value from the previous
                                // category cannot leak into the newly selected listing type.
                                size = when {
                                    cat.isShoeCategory -> "42"
                                    cat.isBagCategory -> BAG_SIZES.first()
                                    cat.isFoodCategory -> "عبوة صغيرة"
                                    cat == ClothingCategory.WATCHES -> "رجالي"
                                    cat == ClothingCategory.ACCESSORIES -> "صغير"
                                    cat == ClothingCategory.KIDS_TOYS -> "صغير"
                                    cat == ClothingCategory.KUWAITI_PRODUCTS -> "غير مطلوب"
                                    else -> "M"
                                }
                            },
                            label = { Text(cat.labelAr) }
                        )
                    }
                }

                if (!isKuwaitiProduct) {
                Text(
                    text = "الحالة",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ItemCondition.entries.forEach { cond ->
                        FilterChip(
                            selected = condition == cond,
                            onClick = { condition = cond },
                            label = { Text(cond.labelAr) }
                        )
                    }
                }

                Text(
                    text = when {
                        category.isShoeCategory -> "مقاس الشوز"
                        category.isBagCategory -> "حجم الشنطة"
                        category.isFoodCategory -> "حجم العبوة"
                        category == ClothingCategory.WATCHES -> "الفئة"
                        category == ClothingCategory.ACCESSORIES -> "المقاس"
                        category == ClothingCategory.KIDS_TOYS -> "حجم اللعبة"
                        else -> "مقاس الملابس"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val availableSizes = when {
                        category.isShoeCategory -> SHOE_SIZES
                        category.isBagCategory -> BAG_SIZES
                        category.isFoodCategory -> listOf("عبوة صغيرة", "عبوة متوسطة", "عبوة كبيرة", "متعدد العبوات")
                        category == ClothingCategory.WATCHES -> listOf("رجالي", "حريمي", "أطفال", "مقاس موحد")
                        category == ClothingCategory.ACCESSORIES -> listOf("صغير", "متوسط", "كبير", "مقاس موحد")
                        category == ClothingCategory.KIDS_TOYS -> listOf("صغير", "متوسط", "كبير")
                        else -> listOf("XS", "S", "M", "L", "XL", "XXL")
                    }
                    availableSizes.forEach { s ->
                        FilterChip(
                            selected = size == s,
                            onClick = { size = s },
                            label = { Text(s) }
                        )
                    }
                }
                }


                if (isKuwaitiProduct) {
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it.filter { ch -> ch.isDigit() }; errorMessage = null },
                        label = { Text("السعر") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("sell_price_input")
                    )
                } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it.filter { ch -> ch.isDigit() }; errorMessage = null },
                        label = { Text("السعر المطلوب (ج.م)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sell_price_input")
                    )
                    OutlinedTextField(
                        value = originalPriceText,
                        onValueChange = { originalPriceText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("السعر الأصلي (اختياري)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                }

                if (!isKuwaitiProduct) {
                OutlinedTextField(
                    value = brand,
                    onValueChange = { brand = it },
                    label = { Text("الماركة (اختياري - مثال: Nike, Adidas, Zara, Aldo)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                }


                if (!isKuwaitiProduct) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ExposedDropdownMenuBox(
                        expanded = govExpanded,
                        onExpandedChange = { govExpanded = !govExpanded },
                        modifier = Modifier.weight(1f)
                    ) {
                        OutlinedTextField(
                            value = governorate,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("المنطقة (أسيوط / ديروط)") },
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

                    OutlinedTextField(
                        value = area,
                        onValueChange = { area = it },
                        label = { Text("الشارع / المعلم (اختياري)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                }


                if (!isKuwaitiProduct) {
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it; errorMessage = null },
                    label = {
                        Text(
                            when {
                                category.isShoeCategory -> "وصف الشوز والخامة والحالة"
                                category.isBagCategory -> "وصف الشنطة والخامة والحالة"
                                category == ClothingCategory.WOMENS_CLOTHING || category == ClothingCategory.MENS_CLOTHING || category == ClothingCategory.KIDS_CLOTHING -> "وصف الملابس والخامة والمقاس"
                                category == ClothingCategory.WATCHES -> "وصف الساعة ومادتها وحالتها"
                                category == ClothingCategory.ACCESSORIES -> "وصف الإكسسوار والخامة"
                                category == ClothingCategory.KIDS_TOYS -> "وصف اللعبة وحالتها"
                                else -> "وصف المنتج"
                            }
                        )
                    },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sell_description_input")
                )
                }


                val previewPrice = priceText.toLongOrNull()
                if (!isKuwaitiProduct && previewPrice != null && previewPrice in 10..500000) {
                    val fee = ((previewPrice * commissionPercent) / 100L)
                        .coerceAtLeast(1L)
                        .coerceAtMost(previewPrice)
                    val net = previewPrice - fee
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "حاسبة صافي ربحك (عند البيع بـ ${formatEgp(previewPrice)})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "عمولة المنصة ($commissionPercent%): ${formatEgp(fee)} • صافيك: ${formatEgp(net)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                if (existingListing == null && !isKuwaitiProduct) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isFeatured) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isFeatured = !isFeatured }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "تمييز الإعلان في المقدمة (${formatEgp(boostFeeEgp)})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "يظهر إعلانك أولاً بإطار ذهبي وشارة مميز لبيع أسرع",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = isFeatured,
                                onCheckedChange = { isFeatured = it },
                                modifier = Modifier.testTag("sell_featured_switch")
                            )
                        }
                    }
                }

                if (errorMessage != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMessage ?: "",
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Button(
                    onClick = {
                        val cleanTitle = title.trim()
                        val cleanDesc = description.trim()
                        val parsedPrice = priceText.toLongOrNull()
                        val parsedOriginal = originalPriceText.toLongOrNull()

                        when {
                            cleanTitle.length !in 3..100 ->
                                errorMessage = "اكتب عنواناً واضحاً بين ٣ و١٠٠ حرف"
                            !isKuwaitiProduct && cleanDesc.length !in 5..600 ->
                                errorMessage = "اكتب وصفاً للقطعة لا يقل عن ٥ أحرف"
                            parsedPrice == null || parsedPrice !in 10..500000 ->
                                errorMessage = if (isKuwaitiProduct) "أدخل سعراً صحيحاً" else "أدخل سعراً صحيحاً بين ١٠ و٥٠٠,٠٠٠ ج.م"
                            !isKuwaitiProduct && parsedOriginal != null && parsedOriginal !in 10..1000000 ->
                                errorMessage = "السعر الأصلي غير صالح"
                            else -> onSubmit(
                                cleanTitle,
                                if (isKuwaitiProduct) "" else cleanDesc,
                                category,
                                if (isKuwaitiProduct) "غير مطلوب" else size,
                                condition,
                                if (isKuwaitiProduct) null else brand.trim().takeIf { it.isNotEmpty() },
                                governorate,
                                if (isKuwaitiProduct) null else area.trim().takeIf { it.isNotEmpty() },
                                parsedPrice,
                                if (isKuwaitiProduct) null else parsedOriginal,
                                imageBase64,
                                isFeatured && !isKuwaitiProduct
                            )
                        }
                    },
                    enabled = !isSubmitting && !isProcessingPhoto,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("publish_listing_button")
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(Icons.Filled.Publish, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (existingListing == null) "نشر المنتج وبدء التسويق" else "حفظ التعديلات",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (onCancelEdit != null) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("تعديل الإعلان") },
                    navigationIcon = {
                        IconButton(onClick = onCancelEdit) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
                        }
                    }
                )
            },
            modifier = modifier
        ) { innerPadding ->
            content(Modifier.padding(innerPadding))
        }
    } else {
        content(modifier)
    }
}
