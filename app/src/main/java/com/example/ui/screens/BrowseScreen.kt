package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URL

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.UiState
import com.example.model.ASSIUT_DAIRUT_LOCATIONS
import com.example.model.ASSIUT_DAIRUT_ZONES
import com.example.model.BAG_SIZES
import com.example.model.ClothingCategory
import com.example.model.DEMO_CATALOG_ITEMS
import com.example.model.ItemCondition
import com.example.model.Listing
import com.example.model.SavedSearch
import com.example.model.SHOE_SIZES
import com.example.model.SortOption
import com.example.ui.BrowseFilters
import com.example.ui.DepartmentFilter
import com.example.ui.components.ActiveMerchantsStrip
import com.example.ui.components.CategoryShowcaseCard
import com.example.ui.components.EmptyMarketplaceState
import com.example.ui.components.DemoCatalogGridCard
import com.example.ui.components.ErrorBannerCard
import com.example.ui.components.ListingGridCard
import com.example.ui.components.MerchantInviteBanner
import com.example.ui.components.PlatformBrandsStrip
import com.example.ui.components.PlatformDepartmentSpotlight
import com.example.ui.components.PlatformFooter
import com.example.ui.components.PlatformHeroShowcase
import com.example.ui.components.PlatformTrustStrip


private fun visualSignature(bitmap: Bitmap): FloatArray {
    val scaled = Bitmap.createScaledBitmap(bitmap, 24, 24, true)
    val pixels = IntArray(24 * 24)
    scaled.getPixels(pixels, 0, 24, 0, 0, 24, 24)
    val bins = FloatArray(64)
    pixels.forEach { color ->
        val r = (android.graphics.Color.red(color) shr 6).coerceIn(0, 3)
        val g = (android.graphics.Color.green(color) shr 6).coerceIn(0, 3)
        val b = (android.graphics.Color.blue(color) shr 6).coerceIn(0, 3)
        bins[r * 16 + g * 4 + b] += 1f
    }
    val total = bins.sum().coerceAtLeast(1f)
    for (i in bins.indices) bins[i] /= total
    if (scaled !== bitmap) scaled.recycle()
    return bins
}
private fun visualSimilarity(first: FloatArray, second: FloatArray): Float =
    first.indices.sumOf { minOf(first[it], second[it]).toDouble() }.toFloat()
private suspend fun listingVisualSignature(listing: Listing): FloatArray? = withContext(Dispatchers.IO) {
    try {
        val source = listing.imageUrl?.takeIf { it.isNotBlank() }
            ?: listing.imageBase64?.takeIf { it.isNotBlank() }
            ?: return@withContext null
        val bitmap = when {
            source.startsWith("https://", true) || source.startsWith("http://", true) ->
                URL(source).openConnection().apply { connectTimeout = 12000; readTimeout = 15000 }
                    .getInputStream().use { BitmapFactory.decodeStream(it) }
            source.startsWith("data:image/", true) ->
                Base64.decode(source.substringAfter("base64,"), Base64.DEFAULT)
                    .let { BitmapFactory.decodeByteArray(it, 0, it.size) }
            else -> {
                val encoded = source.removePrefix("base64:").filterNot { it.isWhitespace() }
                runCatching { Base64.decode(encoded, Base64.DEFAULT) }
                    .getOrNull()?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
            }
        } ?: return@withContext null
        val signature = visualSignature(bitmap)
        bitmap.recycle()
        signature
    } catch (_: Exception) { null }
}

@Composable
fun BrowseScreen(
    listingsState: UiState<List<Listing>>,
    allAvailableListings: List<Listing>,
    filters: BrowseFilters,
    favoriteIds: Set<String>,
    savedSearches: List<SavedSearch>,
    onSearchChange: (String) -> Unit,
    onSaveSearch: () -> Unit,
    onApplySavedSearch: (SavedSearch) -> Unit,
    onDeleteSavedSearch: (String) -> Unit,
    onDepartmentSelect: (DepartmentFilter) -> Unit,
    onCategorySelect: (ClothingCategory?) -> Unit,
    onSizeSelect: (String?) -> Unit,
    onGovernorateSelect: (String?) -> Unit,
    onConditionSelect: (ItemCondition?) -> Unit,
    onSellerSelect: (String?, String?) -> Unit,
    onToggleFeatured: () -> Unit,
    onToggleUnder1000: () -> Unit,
    onSortSelect: (SortOption) -> Unit,
    onClearFilters: () -> Unit,
    onListingClick: (Listing) -> Unit,
    onToggleFavorite: (Listing) -> Unit,
    onSellClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showGovMenu by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showCondMenu by remember { mutableStateOf(false) }
    var visualMatchScores by remember { mutableStateOf<Map<String, Float>?>(null) }
    var visualSearchStatus by remember { mutableStateOf("") }
    var visualSearchLoading by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val visualSearchPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            visualSearchLoading = true
            visualSearchStatus = "بنقارن الصورة بصور المنتجات المتاحة…"
            scope.launch {
                try {
                    val matches = withContext(Dispatchers.IO) {
                        val queryBitmap = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                        if (queryBitmap == null) emptyList()
                        else {
                            val querySignature = visualSignature(queryBitmap)
                            queryBitmap.recycle()
                            allAvailableListings.mapNotNull { listing ->
                                val signature = listingVisualSignature(listing) ?: return@mapNotNull null
                                listing.id to visualSimilarity(querySignature, signature)
                            }.filter { it.second >= 0.22f }.sortedByDescending { it.second }.take(12)
                        }
                    }
                    visualMatchScores = matches.toMap()
                    visualSearchStatus = if (matches.isEmpty()) "ملقيناش صور قريبة كفاية. جرّب صورة أوضح."
                        else "لقينا ${matches.size} منتجات مرتبة حسب التشابه البصري التقريبي."
                } catch (error: Exception) {
                    visualMatchScores = null
                    visualSearchStatus = "تعذر قراءة الصورة أو تحميل صور المنتجات."
                } finally {
                    visualSearchLoading = false
                }
            }
        }
    }

    val hasActiveFilters = filters.searchQuery.isNotBlank() ||
        filters.selectedDepartment != DepartmentFilter.ALL ||
        filters.selectedCategory != null ||
        filters.selectedSize != null ||
        filters.selectedGovernorate != null ||
        filters.selectedCondition != null ||
        filters.selectedSellerId != null ||
        filters.onlyFeatured ||
        filters.maxPriceEgp != null

    val quickSizes = remember(filters.selectedDepartment, filters.selectedCategory) {
        when {
            filters.selectedCategory == ClothingCategory.WOMEN_SHOES || filters.selectedDepartment == DepartmentFilter.WOMEN_SHOES ->
                SHOE_SIZES
            filters.selectedCategory == ClothingCategory.BAGS || filters.selectedDepartment == DepartmentFilter.BAGS ->
                BAG_SIZES
            filters.selectedCategory == ClothingCategory.WOMENS_CLOTHING || filters.selectedDepartment == DepartmentFilter.WOMENS_CLOTHING ->
                emptyList()
            else -> listOf("38", "39", "40", "41", "42", "43", "متوسط", "كبير")
        }
    }

    val categoryCounts = remember(allAvailableListings) {
        allAvailableListings.groupingBy { it.categoryEnum() }.eachCount()
    }

    val visibleCategories = remember(filters.selectedDepartment) {
        when (filters.selectedDepartment) {
            DepartmentFilter.ALL -> listOf(
                ClothingCategory.WOMEN_SHOES,
                ClothingCategory.WOMENS_CLOTHING,
                ClothingCategory.KIDS_CLOTHING,
                ClothingCategory.ACCESSORIES,
                ClothingCategory.BAGS,
                ClothingCategory.BEAUTY,
                ClothingCategory.WATCHES
            )
            DepartmentFilter.WOMEN_SHOES -> listOf(ClothingCategory.WOMEN_SHOES)
            DepartmentFilter.WOMENS_CLOTHING -> listOf(ClothingCategory.WOMENS_CLOTHING)
            DepartmentFilter.KIDS_CLOTHING -> listOf(ClothingCategory.KIDS_CLOTHING)
            DepartmentFilter.ACCESSORIES -> listOf(ClothingCategory.ACCESSORIES)
            DepartmentFilter.BAGS -> listOf(ClothingCategory.BAGS)
            DepartmentFilter.BEAUTY -> listOf(ClothingCategory.BEAUTY)
            DepartmentFilter.WATCHES -> listOf(ClothingCategory.WATCHES)
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        // Full-page fashion photo background; content stays readable above it.
        AsyncImage(
            model = "https://images.unsplash.com/photo-1483985988355-763728e1935b?auto=format&fit=crop&w=1400&q=90",
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFFFFEAF2).copy(alpha = 0.28f))
        )

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 156.dp),
            modifier = Modifier
                .widthIn(max = 1120.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            // Website Search + Quick Department Filter Bar
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = filters.searchQuery,
                        onValueChange = { value -> visualMatchScores = null; visualSearchStatus = ""; onSearchChange(value) },
                        placeholder = { Text("دوري على شوز أو قطعة ملابس نسائية...") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = "بحث"
                            )
                        },
                        trailingIcon = {
                            if (filters.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchChange("") }) {
                                    Icon(
                                        imageVector = Icons.Filled.Clear,
                                        contentDescription = "مسح البحث"
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(22.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("browse_search_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { visualSearchPicker.launch("image/*") }, enabled = !visualSearchLoading) {
                            Icon(Icons.Filled.Search, contentDescription = null)
                            Text("بحث بالصورة")
                        }
                        if (visualSearchLoading) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        if (visualSearchStatus.isNotBlank()) Text(visualSearchStatus, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (visualMatchScores != null) TextButton(onClick = { visualMatchScores = null; visualSearchStatus = "" }) { Text("مسح") }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = onSaveSearch) {
                            Text("♡ حفظ البحث الحالي", fontWeight = FontWeight.Bold)
                        }
                        Text(
                            text = if (savedSearches.isEmpty()) "بحثاتي المحفوظة" else "بحثاتي (${savedSearches.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (savedSearches.isNotEmpty()) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(savedSearches, key = { it.id }) { saved ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    FilterChip(
                                        selected = false,
                                        onClick = { onApplySavedSearch(saved) },
                                        label = { Text(saved.name, maxLines = 1) }
                                    )
                                    TextButton(
                                        onClick = { onDeleteSavedSearch(saved.id) },
                                        contentPadding = PaddingValues(horizontal = 4.dp)
                                    ) { Text("×") }
                                }
                            }
                        }
                    }

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(listOf(DepartmentFilter.ALL)) { dept ->
                            FilterChip(
                                selected = filters.selectedDepartment == dept,
                                onClick = { onDepartmentSelect(dept) },
                                shape = RoundedCornerShape(6.dp),
                                label = { Text(dept.labelAr, fontWeight = FontWeight.SemiBold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                        item {
                            FilterChip(
                                selected = filters.onlyFeatured,
                                onClick = onToggleFeatured,
                                shape = RoundedCornerShape(6.dp),
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text("إعلانات مميزة") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            )
                        }
                        item {
                            FilterChip(
                                selected = filters.maxPriceEgp == 1000L,
                                onClick = onToggleUnder1000,
                                shape = RoundedCornerShape(6.dp),
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.LocalOffer,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text("تحت ١٠٠٠ ج.م") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            )
                        }
                        items(ASSIUT_DAIRUT_ZONES) { zone ->
                            val isZoneSelected = filters.selectedGovernorate == zone
                            FilterChip(
                                selected = isZoneSelected,
                                onClick = {
                                    onGovernorateSelect(if (isZoneSelected) null else zone)
                                },
                                shape = RoundedCornerShape(6.dp),
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.LocationOn,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text(zone, fontWeight = FontWeight.SemiBold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            )
                        }
                    }
                }
            }

            if (filters.selectedSellerId != null) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Storefront,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                                Column {
                                    Text(
                                        text = "متجر البائع: ${filters.selectedSellerName ?: "بائع مستعملك"}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Text(
                                        text = "تصفح كل الشوزات والملابس النسائية المعروضة في هذا المتجر",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                            TextButton(onClick = { onSellerSelect(null, null) }) {
                                Text("عرض كل المتاجر")
                            }
                        }
                    }
                }
            }

            // Women's fashion storefront: editorial hero, merchant invite, departments and trust
            if (!hasActiveFilters) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    PlatformHeroShowcase(
                        availableCount = allAvailableListings.size,
                        onShopShoesClick = { onDepartmentSelect(DepartmentFilter.WOMEN_SHOES) },
                        onShopBagsClick = { onDepartmentSelect(DepartmentFilter.BAGS) },
                        onSellClick = onSellClick
                    )
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    MerchantInviteBanner(onStartSellingClick = onSellClick)
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    PlatformDepartmentSpotlight(
                        onShopShoesClick = { onDepartmentSelect(DepartmentFilter.WOMEN_SHOES) },
                        onShopBagsClick = { onDepartmentSelect(DepartmentFilter.BAGS) }
                    )
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    ActiveMerchantsStrip(
                        listings = allAvailableListings,
                        selectedSellerId = filters.selectedSellerId,
                        onSellerClick = { sellerId, sellerName ->
                            if (filters.selectedSellerId == sellerId) {
                                onSellerSelect(null, null)
                            } else {
                                onSellerSelect(sellerId, sellerName)
                            }
                        }
                    )
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    PlatformBrandsStrip(
                        selectedQuery = filters.searchQuery,
                        onBrandClick = onSearchChange
                    )
                }

                item(span = { GridItemSpan(maxLineSpan) }) {
                    PlatformTrustStrip()
                }
            }

            // Category Directory Grid ("تسوقي حسب القسم")
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "التصنيفات المتخصصة",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        if (filters.selectedCategory != null) {
                            TextButton(onClick = { onCategorySelect(null) }) {
                                Text("عرض كل الأقسام")
                            }
                        }
                    }
                    if (!hasActiveFilters) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            visibleCategories.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    pair.forEach { category ->
                                        CategoryShowcaseCard(
                                            category = category,
                                            itemCount = categoryCounts[category] ?: 0,
                                            selected = filters.selectedCategory == category,
                                            onClick = {
                                                onCategorySelect(
                                                    if (filters.selectedCategory == category) null else category
                                                )
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (pair.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    } else {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(visibleCategories, key = { it.name }) { category ->
                                CategoryShowcaseCard(
                                    category = category,
                                    itemCount = categoryCounts[category] ?: 0,
                                    selected = filters.selectedCategory == category,
                                    onClick = {
                                        onCategorySelect(
                                            if (filters.selectedCategory == category) null else category
                                        )
                                    },
                                    modifier = Modifier.width(172.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Catalog Section Header + Filter Bar
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val sectionTitle = when {
                            filters.selectedCategory != null -> filters.selectedCategory.labelAr
                            filters.onlyFeatured -> "إعلانات مميزة ومختارة"
                            filters.maxPriceEgp == 1000L -> "عروض اقتصادية تحت ١٠٠٠ ج.م"
                            filters.selectedDepartment == DepartmentFilter.WOMEN_SHOES -> "كتالوج الشوزات المستعملة"
                            filters.selectedDepartment == DepartmentFilter.WOMENS_CLOTHING -> "كتالوج الملابس النسائية"
                            else -> "كتالوج المنصة"
                        }
                        Text(
                            text = sectionTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        val count = (listingsState as? UiState.Success)?.data?.size
                        if (count != null) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow
                            ) {
                                Text(
                                    text = "$count قطعة",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box {
                            FilterChip(
                                selected = filters.selectedGovernorate != null,
                                onClick = { showGovMenu = true },
                                shape = RoundedCornerShape(6.dp),
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.LocationOn,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text(filters.selectedGovernorate ?: "كل المناطق") }
                            )
                            DropdownMenu(
                                expanded = showGovMenu,
                                onDismissRequest = { showGovMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("كل المناطق") },
                                    onClick = {
                                        onGovernorateSelect(null)
                                        showGovMenu = false
                                    }
                                )
                                ASSIUT_DAIRUT_ZONES.forEach { zone ->
                                    DropdownMenuItem(
                                        text = { Text("كل مناطق $zone", fontWeight = FontWeight.Bold) },
                                        onClick = {
                                            onGovernorateSelect(zone)
                                            showGovMenu = false
                                        }
                                    )
                                }
                                ASSIUT_DAIRUT_LOCATIONS.forEach { gov ->
                                    DropdownMenuItem(
                                        text = { Text(gov) },
                                        onClick = {
                                            onGovernorateSelect(gov)
                                            showGovMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        Box {
                            FilterChip(
                                selected = filters.selectedCondition != null,
                                onClick = { showCondMenu = true },
                                shape = RoundedCornerShape(6.dp),
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.FilterList,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text(filters.selectedCondition?.badgeShortAr ?: "الحالة") }
                            )
                            DropdownMenu(
                                expanded = showCondMenu,
                                onDismissRequest = { showCondMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("كل الحالات") },
                                    onClick = {
                                        onConditionSelect(null)
                                        showCondMenu = false
                                    }
                                )
                                ItemCondition.entries.forEach { cond ->
                                    DropdownMenuItem(
                                        text = { Text(cond.labelAr) },
                                        onClick = {
                                            onConditionSelect(cond)
                                            showCondMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        Box {
                            FilterChip(
                                selected = filters.sortOption != SortOption.NEWEST,
                                onClick = { showSortMenu = true },
                                shape = RoundedCornerShape(6.dp),
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Sort,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text(filters.sortOption.labelAr) }
                            )
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false }
                            ) {
                                SortOption.entries.forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(option.labelAr) },
                                        onClick = {
                                            onSortSelect(option)
                                            showSortMenu = false
                                        }
                                    )
                                }
                            }
                        }

                        if (hasActiveFilters) {
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = onClearFilters) {
                                Icon(
                                    imageVector = Icons.Filled.Clear,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("مسح")
                            }
                        }
                    }

                    if (filters.selectedCategory?.isFoodCategory != true) LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        item {
                            Text(
                                text = "المقاس:",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(end = 4.dp)
                            )
                        }
                        items(quickSizes) { sizeOption ->
                            val isSelected = filters.selectedSize == sizeOption
                            FilterChip(
                                selected = isSelected,
                                onClick = { onSizeSelect(if (isSelected) null else sizeOption) },
                                shape = RoundedCornerShape(6.dp),
                                label = { Text(sizeOption) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.testTag("size_chip_$sizeOption")
                            )
                        }
                    }
                }
            }

            when (listingsState) {
                is UiState.Loading -> {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }

                is UiState.Error -> {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        ErrorBannerCard(message = listingsState.message)
                    }
                }

                is UiState.Success -> {
                    val items = visualMatchScores?.let { ids -> allAvailableListings.filter { it.id in ids.keys }.sortedByDescending { ids[it.id] ?: 0f } } ?: listingsState.data
                    if (items.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            if (hasActiveFilters) {
                                EmptyMarketplaceState(
                                    title = "لا توجد قطع مطابقة لبحثك",
                                    subtitle = "جرب تغيير التصنيف أو المحافظة أو مسح الفلاتر",
                                    actionLabel = "عرض كل التصنيفات",
                                    onActionClick = onClearFilters
                                )
                            } else {
                                EmptyMarketplaceState(
                                    title = "سوق مستعملك بانتظار أول إعلان!",
                                    subtitle = "كن أول من يضيف إعلانك لأهالي ملوي وديروط وأسيوط وديرمواس",
                                    actionLabel = "نزّل حاجتك المستعملة الآن",
                                    onActionClick = onSellClick
                                )
                            }
                        }
                    } else {
                        items(items, key = { it.id }) { listing ->
                            ListingGridCard(
                                listing = listing,
                                isFavorite = favoriteIds.contains(listing.id),
                                onCardClick = { onListingClick(listing) },
                                onToggleFavorite = { onToggleFavorite(listing) }
                            )
                        }
                    }

                    // Preview catalog is deliberately separate from real seller inventory.
                    if (!hasActiveFilters) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "شوف أمثلة لشكل المنتجات",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "نماذج تجريبية لتوضيح شكل السوق — ليست إعلانات حقيقية ولا يمكن طلبها",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        items(DEMO_CATALOG_ITEMS, key = { it.id }) { demoItem ->
                            DemoCatalogGridCard(item = demoItem)
                        }
                    }
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                PlatformFooter(
                    onShopShoes = { onDepartmentSelect(DepartmentFilter.WOMEN_SHOES) },
                    onShopBags = { onDepartmentSelect(DepartmentFilter.WOMENS_CLOTHING) },
                    onSellClick = onSellClick
                )
            }
        }
    }
}
