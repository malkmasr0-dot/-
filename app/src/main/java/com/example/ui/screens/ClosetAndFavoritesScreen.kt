package com.example.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.UiState
import com.example.model.FavoriteItem
import com.example.model.Listing
import com.example.model.ListingStatus
import com.example.ui.components.EmptyMarketplaceState
import com.example.ui.components.ErrorBannerCard
import com.example.ui.components.GarmentArtwork
import com.example.util.formatEgp
import com.example.util.shareListingMarketingPost

@Composable
fun ClosetAndFavoritesScreen(
    myListingsState: UiState<List<Listing>>,
    favoritesState: UiState<List<FavoriteItem>>,
    availableListings: List<Listing>,
    boostFeeEgp: Long = 35L,
    onListingClick: (Listing) -> Unit,
    onEditListing: (Listing) -> Unit,
    onBoostListing: (String) -> Unit,
    onMarkSold: (String) -> Unit,
    onReactivateListing: (String) -> Unit,
    onDeleteListing: (String) -> Unit,
    onRemoveFavorite: (String) -> Unit,
    onGoToSell: () -> Unit,
    onGoToBrowse: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    Column(modifier = modifier.fillMaxSize()) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            SegmentedButton(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                modifier = Modifier.testTag("tab_my_closet")
            ) {
                Text("منتجاتي ومتجري")
            }
            SegmentedButton(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                modifier = Modifier.testTag("tab_my_favorites")
            ) {
                Text("المفضلة")
            }
        }

        if (selectedTab == 0) {
            when (myListingsState) {
                is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> ErrorBannerCard(message = myListingsState.message)
                is UiState.Success -> {
                    val items = myListingsState.data
                    if (items.isEmpty()) {
                        EmptyMarketplaceState(
                            title = "متجرك جاهز لعرض المنتجات",
                            subtitle = "أضف الشوزات والملابس النسائية الخاصة بك وسوّقها لآلاف المشترين عبر المنصة",
                            actionLabel = "أضف أول منتج للبيع",
                            onActionClick = onGoToSell,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        val activeCount = items.count { it.statusEnum() == ListingStatus.AVAILABLE }
                        val featuredCount = items.count { it.isFeatured() }
                        val soldCount = items.count { it.statusEnum() == ListingStatus.SOLD }
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            item {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceEvenly
                                    ) {
                                        StoreStatBadge("معروض الآن", "$activeCount")
                                        StoreStatBadge("إعلان مميز", "$featuredCount")
                                        StoreStatBadge("تم بيعه", "$soldCount")
                                    }
                                }
                            }
                            items(items, key = { it.id }) { listing ->
                                MyListingRowCard(
                                    listing = listing,
                                    boostFeeEgp = boostFeeEgp,
                                    onClick = { onListingClick(listing) },
                                    onEdit = { onEditListing(listing) },
                                    onBoost = { onBoostListing(listing.id) },
                                    onMarkSold = { onMarkSold(listing.id) },
                                    onReactivate = { onReactivateListing(listing.id) },
                                    onDelete = { onDeleteListing(listing.id) }
                                )
                            }
                        }
                    }
                }
            }
        } else {
            when (favoritesState) {
                is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> ErrorBannerCard(message = favoritesState.message)
                is UiState.Success -> {
                    val favs = favoritesState.data
                    if (favs.isEmpty()) {
                        EmptyMarketplaceState(
                            title = "لا توجد قطع في المفضلة",
                            subtitle = "اضغط على أيقونة القلب على أي قطعة تعجبك لحفظها هنا",
                            actionLabel = "تصفح المتجر",
                            onActionClick = onGoToBrowse,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(favs, key = { it.listingId }) { fav ->
                                val liveListing = availableListings.firstOrNull { it.id == fav.listingId }
                                FavoriteRowCard(
                                    favorite = fav,
                                    isAvailable = liveListing != null,
                                    onClick = {
                                        if (liveListing != null) {
                                            onListingClick(liveListing)
                                        }
                                    },
                                    onRemove = { onRemoveFavorite(fav.listingId) }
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
private fun StoreStatBadge(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun MyListingRowCard(
    listing: Listing,
    boostFeeEgp: Long,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onBoost: () -> Unit,
    onMarkSold: () -> Unit,
    onReactivate: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val status = listing.statusEnum()
    val statusContainerColor = when (status) {
        ListingStatus.AVAILABLE -> MaterialTheme.colorScheme.secondaryContainer
        ListingStatus.RESERVED -> MaterialTheme.colorScheme.tertiaryContainer
        ListingStatus.SOLD -> MaterialTheme.colorScheme.surfaceVariant
    }
    val statusContentColor = when (status) {
        ListingStatus.AVAILABLE -> MaterialTheme.colorScheme.onSecondaryContainer
        ListingStatus.RESERVED -> MaterialTheme.colorScheme.onTertiaryContainer
        ListingStatus.SOLD -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GarmentArtwork(
                    imageBase64 = listing.imageBase64,
                    category = listing.categoryEnum(),
                    contentDescription = listing.title,
                    modifier = Modifier
                        .size(84.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = statusContainerColor
                            ) {
                                Text(
                                    text = status.labelAr,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = statusContentColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            if (listing.isFeatured()) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.tertiaryContainer
                                ) {
                                    Text(
                                        text = "مميز",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = "مقاس ${listing.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = listing.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = formatEgp(listing.priceEgp),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (status != ListingStatus.SOLD) {
                    OutlinedButton(
                        onClick = onEdit,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("تعديل", style = MaterialTheme.typography.labelMedium)
                    }
                    if (status == ListingStatus.AVAILABLE && !listing.isFeatured()) {
                        OutlinedButton(
                            onClick = onBoost,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("تمييز ${formatEgp(boostFeeEgp)}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    if (status == ListingStatus.RESERVED) {
                        OutlinedButton(
                            onClick = onReactivate,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("إتاحة", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    OutlinedButton(
                        onClick = onMarkSold,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("مباعة", style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (status == ListingStatus.AVAILABLE) {
                    IconButton(
                        onClick = { shareListingMarketingPost(context, listing) },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = "تسويق ومشاركة المنتج",
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = "حذف الإعلان",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun FavoriteRowCard(
    favorite: FavoriteItem,
    isAvailable: Boolean,
    onClick: () -> Unit,
    onRemove: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = isAvailable, onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GarmentArtwork(
                imageBase64 = favorite.imageBase64,
                category = favorite.categoryEnum(),
                contentDescription = favorite.title,
                modifier = Modifier
                    .size(76.dp)
                    .clip(RoundedCornerShape(14.dp))
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = favorite.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = formatEgp(favorite.priceEgp),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = "${favorite.governorate} • مقاس ${favorite.size}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!isAvailable) {
                    Text(
                        text = "لم تعد متاحة حالياً",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            IconButton(
                onClick = onRemove,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Filled.Favorite,
                    contentDescription = "إزالة من المفضلة",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
