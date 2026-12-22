package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

/**
 * Shared Firestore models for the eight requested marketplace capabilities.
 * These are deliberately additive: existing Listing/Order documents remain unchanged.
 */
enum class SwapStatus(val labelAr: String) {
    PENDING("بانتظار الرد"), ACCEPTED("تمت الموافقة"), DECLINED("مرفوض"), CANCELLED("ملغي")
}

enum class BuyerRequestStatus(val labelAr: String) {
    OPEN("مفتوح"), MATCHED("تم العثور على منتج"), CLOSED("مغلق")
}

enum class AuctionStatus(val labelAr: String) {
    SCHEDULED("قريباً"), LIVE("جاري"), ENDED("انتهى"), CANCELLED("ملغي")
}

enum class SellerVerificationStatus(val labelAr: String) {
    NOT_SUBMITTED("غير موثق"), PENDING("قيد المراجعة"), VERIFIED("موثق"), REJECTED("مرفوض")
}

@Keep
@IgnoreExtraProperties
data class ProductSwapOffer(
    @DocumentId val id: String = "",
    val listingId: String = "",
    val listingTitle: String = "",
    val listingOwnerId: String = "",
    val listingOwnerName: String = "",
    val offeredListingId: String = "",
    val offeredListingTitle: String = "",
    val offeredListingOwnerId: String = "",
    val offeredListingImageUrl: String? = null,
    val note: String = "",
    val initiatorId: String = "",
    val recipientId: String = "",
    val status: String = SwapStatus.PENDING.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BuyerProductRequest(
    @DocumentId val id: String = "",
    val buyerId: String = "",
    val buyerName: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = "",
    val size: String = "",
    val condition: String = "",
    val governorate: String = "",
    val minPriceEgp: Long? = null,
    val maxPriceEgp: Long? = null,
    val status: String = BuyerRequestStatus.OPEN.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ProductAuction(
    @DocumentId val id: String = "",
    val listingId: String = "",
    val sellerId: String = "",
    val sellerName: String = "",
    val title: String = "",
    val imageUrl: String? = null,
    val startingPriceEgp: Long = 0L,
    val currentPriceEgp: Long = 0L,
    val minimumIncrementEgp: Long = 10L,
    val highestBidderId: String? = null,
    val highestBidderName: String? = null,
    val lastBidId: String? = null,
    val startsAt: Timestamp? = null,
    val endsAt: Timestamp? = null,
    val status: String = AuctionStatus.SCHEDULED.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuctionBid(
    @DocumentId val id: String = "",
    val auctionId: String = "",
    val bidderId: String = "",
    val bidderName: String = "",
    val amountEgp: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SellerVerification(
    @DocumentId val id: String = "",
    val sellerId: String = "",
    val sellerName: String = "",
    val status: String = SellerVerificationStatus.NOT_SUBMITTED.name,
    val documentType: String = "",
    val documentReference: String = "",
    val reviewerId: String? = null,
    val reviewNote: String? = null,
    @ServerTimestamp val submittedAt: Timestamp? = null,
    @ServerTimestamp val reviewedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RewardWallet(
    @DocumentId val id: String = "",
    val userId: String = "",
    val pointsBalance: Long = 0L,
    val lifetimePoints: Long = 0L,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RewardTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val points: Long = 0L,
    val reason: String = "",
    val referenceId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ListingPriceAlert(
    @DocumentId val id: String = "",
    val userId: String = "",
    val listingId: String = "",
    val listingTitle: String = "",
    val targetPriceEgp: Long = 0L,
    val lastKnownPriceEgp: Long = 0L,
    val isActive: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
