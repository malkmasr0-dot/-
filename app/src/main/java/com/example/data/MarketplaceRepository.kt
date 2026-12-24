package com.example.data

import android.content.Context
import android.util.Base64
import com.example.R
import com.example.model.BrokerProfile
import com.example.model.ClothingCategory
import com.example.model.FavoriteItem
import com.example.model.FeaturedTier
import com.example.model.ItemCondition
import com.example.model.Listing
import com.example.model.ListingReport
import com.example.model.ListingStatus
import com.example.model.MarketplaceConversation
import com.example.model.MarketplaceMessage
import com.example.model.MarketplaceNotification
import com.example.model.OfferStatus
import com.example.model.Order
import com.example.model.OrderDispute
import com.example.model.OrderStatus
import com.example.model.PlatformConfig
import com.example.model.PriceOffer
import com.example.model.PromoCode
import com.example.model.ReportStatus
import com.example.model.SellerReview
import com.example.model.SavedSearch
import com.example.model.UserProfile
import kotlinx.coroutines.flow.combine
import com.example.model.AuctionStatus
import com.example.model.BuyerRequestStatus
import com.example.model.SwapStatus
import com.example.model.ListingPriceAlert
import com.example.model.RewardTransaction
import com.example.model.RewardWallet
import com.example.model.SellerVerification
import com.example.model.SellerVerificationStatus
import com.example.model.AuctionBid
import com.example.model.ProductAuction
import com.example.model.BuyerProductRequest
import com.example.model.ProductSwapOffer
import com.example.model.isAssiutDairutLocation
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom

class MarketplaceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val secureRandom = SecureRandom()

    private suspend fun storeListingImage(uid: String, listingId: String, source: String?): Pair<String, String>? {
        val value = source?.trim()?.takeIf { it.isNotBlank() } ?: return null
        if (value.startsWith("https://", true) || value.startsWith("http://", true)) return value to ""
        if (value.startsWith("gs://", true)) {
            // Backward compatibility for older listings that still contain Firebase Storage paths.
            val reference = FirebaseStorage.getInstance().getReferenceFromUrl(value)
            return reference.downloadUrl.await().toString() to reference.path
        }
        val payload = (if (value.contains("base64:")) value.substringAfter("base64:") else value.substringAfter("base64,", value))
            .filterNot { it.isWhitespace() }
        val bytes = Base64.decode(payload, Base64.DEFAULT)
        val boundary = "----Mosta3mlak${System.currentTimeMillis()}"
        val connection = (java.net.URL("https://api.cloudinary.com/v1_1/agdfqpdi/image/upload").openConnection() as java.net.HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 30000
            readTimeout = 60000
            setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
        }
        try {
            connection.outputStream.use { output ->
                fun field(name: String, fieldValue: String) {
                    output.write("--$boundary\r\n".toByteArray())
                    output.write("Content-Disposition: form-data; name=\"$name\"\r\n\r\n".toByteArray())
                    output.write(fieldValue.toByteArray())
                    output.write("\r\n".toByteArray())
                }
                field("upload_preset", "mosta3mlak_upload")
                field("folder", "mosta3mlak/listings")
                output.write("--$boundary\r\n".toByteArray())
                output.write("Content-Disposition: form-data; name=\"file\"; filename=\"$listingId.jpg\"\r\n".toByteArray())
                output.write("Content-Type: image/jpeg\r\n\r\n".toByteArray())
                output.write(bytes)
                output.write("\r\n--$boundary--\r\n".toByteArray())
            }
            val status = connection.responseCode
            val response = (if (status in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (status !in 200..299) {
                val message = runCatching { org.json.JSONObject(response).optJSONObject("error")?.optString("message") }.getOrNull()
                throw IllegalStateException(message?.takeIf { it.isNotBlank() } ?: "فشل رفع الصورة إلى Cloudinary (HTTP $status)")
            }
            val json = org.json.JSONObject(response)
            val secureUrl = json.optString("secure_url").takeIf { it.startsWith("https://") }
                ?: throw IllegalStateException("Cloudinary لم يُرجع رابط الصورة.")
            val publicId = json.optString("public_id", "mosta3mlak/listings/$listingId")
            return secureUrl to publicId
        } finally {
            connection.disconnect()
        }
    }


    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("يجب تسجيل الدخول بحساب Google أولاً.")

    // --- REALTIME STREAMS ---

    fun observeConversations(userId: String): Flow<List<MarketplaceConversation>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "جلسة المستخدم تغيرت." }
        emitAll(
            db.collection("conversations")
                .whereArrayContains("participants", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MarketplaceConversation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: Timestamp(0, 0) }
                }
        )
    }

    fun observeNotifications(userId: String): Flow<List<MarketplaceNotification>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "جلسة المستخدم تغيرت." }
        emitAll(
            db.collection("users").document(uid).collection("notifications")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MarketplaceNotification::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
        )
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> = try {
        val uid = requireUserId()
        require(notificationId.isNotBlank()) { "الإشعار غير صالح." }
        db.collection("users").document(uid).collection("notifications")
            .document(notificationId).update("read", true).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun observeConversationMessages(conversationId: String): Flow<List<MarketplaceMessage>> = flow {
        requireUserId()
        emitAll(
            db.collection("conversations").document(conversationId)
                .collection("messages")
                .orderBy("createdAt")
                .limit(150)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MarketplaceMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
        )
    }

    suspend fun startConversation(listing: Listing, buyerName: String): Result<String> {
        return try {
            val uid = requireUserId()
            require(listing.id.isNotBlank()) { "الإعلان غير صالح." }
            require(listing.sellerId.isNotBlank() && listing.sellerId != uid) { "لا يمكنك مراسلة نفسك." }
            require(listing.statusEnum() == ListingStatus.AVAILABLE) { "الإعلان لم يعد متاحًا." }
            val participants = listOf(uid, listing.sellerId).sorted()
            val conversationId = (listOf(listing.id) + participants).joinToString("__")
            val ref = db.collection("conversations").document(conversationId)
            val existing = ref.get().await()
            if (!existing.exists()) {
                ref.set(mapOf(
                    "listingId" to listing.id,
                    "listingTitle" to listing.title.take(100),
                    "buyerId" to uid,
                    "buyerName" to buyerName.take(60),
                    "sellerId" to listing.sellerId,
                    "sellerName" to listing.sellerName.take(60),
                    "participants" to participants,
                    "lastMessage" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )).await()
            } else {
                check(uid in (existing.get("participants") as? List<*>)?.filterIsInstance<String>().orEmpty()) {
                    "لا تملك صلاحية الوصول للمحادثة."
                }
            }
            Result.success(conversationId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendConversationMessage(conversationId: String, text: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            val cleanText = text.trim()
            require(cleanText.isNotEmpty() && cleanText.length <= 2000) { "اكتب رسالة من 1 إلى 2000 حرف." }
            val conversationRef = db.collection("conversations").document(conversationId)
            val conversation = conversationRef.get().await()
            check(conversation.exists()) { "المحادثة غير موجودة." }
            val participants = (conversation.get("participants") as? List<*>)?.filterIsInstance<String>().orEmpty()
            check(uid in participants && participants.size == 2) { "لا تملك صلاحية إرسال الرسالة." }
            val recipientId = participants.first { it != uid }
            val batch = db.batch()
            val messageRef = conversationRef.collection("messages").document()
            val notificationRef = db.collection("users").document(recipientId)
                .collection("notifications").document()
            val now = FieldValue.serverTimestamp()
            batch.set(messageRef, mapOf(
                "senderId" to uid,
                "recipientId" to recipientId,
                "text" to cleanText,
                "createdAt" to now
            ))
            batch.update(conversationRef, mapOf(
                "lastMessage" to cleanText,
                "lastMessageAt" to now,
                "updatedAt" to now
            ))
            batch.set(notificationRef, mapOf(
                "senderId" to uid,
                "recipientId" to recipientId,
                "type" to "MESSAGE",
                "title" to "رسالة جديدة على مستعملك",
                "body" to cleanText.take(200),
                "conversationId" to conversationId,
                "read" to false,
                "createdAt" to now
            ))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeAvailableListings(): Flow<List<Listing>> = flow {
        val uid = requireUserId()
        val path = "listings"
        emitAll(
            db.collection(path)
                .whereEqualTo("status", ListingStatus.AVAILABLE.name)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Listing::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<Listing> { it.isFeatured() }
                            .thenByDescending { it.createdAt ?: Timestamp(0, 0) }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMyListings(sellerId: String): Flow<List<Listing>> = flow {
        val uid = requireUserId()
        check(uid == sellerId) { "جلسة المستخدم تغيرت." }
        val path = "listings"
        emitAll(
            db.collection(path)
                .whereEqualTo("sellerId", sellerId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Listing::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeFavorites(userId: String): Flow<List<FavoriteItem>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "جلسة المستخدم تغيرت." }
        val path = "users/$userId/favorites"
        emitAll(
            db.collection("users").document(userId).collection("favorites")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FavoriteItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSavedSearches(userId: String): Flow<List<SavedSearch>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "جلسة المستخدم تغيرت." }
        emitAll(
            db.collection("users").document(uid).collection("saved_searches")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SavedSearch::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
        )
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "جلسة المستخدم تغيرت." }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeMyPurchases(buyerId: String): Flow<List<Order>> = flow {
        val uid = requireUserId()
        check(uid == buyerId) { "جلسة المستخدم تغيرت." }
        val path = "orders"
        emitAll(
            db.collection(path)
                .whereEqualTo("buyerId", buyerId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Order::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMySales(sellerId: String): Flow<List<Order>> = flow {
        val uid = requireUserId()
        check(uid == sellerId) { "جلسة المستخدم تغيرت." }
        val path = "orders"
        emitAll(
            db.collection(path)
                .whereEqualTo("sellerId", sellerId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Order::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observePlatformConfig(): Flow<PlatformConfig> = flow {
        requireUserId()
        emitAll(
            db.collection("platform_config").document("settings")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            PlatformConfig::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: PlatformConfig()
                    } else {
                        PlatformConfig()
                    }
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    emit(PlatformConfig())
                }
        )
    }

    fun observeOrderProtectionPin(orderId: String): Flow<String?> = flow {
        requireUserId()
        emitAll(
            db.collection("orders").document(orderId)
                .collection("protection").document("pin")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) snapshot.getString("pin") else null
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    emit(null)
                }
        )
    }

    fun observeIncomingOffers(sellerId: String): Flow<List<PriceOffer>> = flow {
        val uid = requireUserId()
        check(uid == sellerId) { "جلسة المستخدم تغيرت." }
        val path = "price_offers"
        emitAll(
            db.collection(path)
                .whereEqualTo("sellerId", sellerId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PriceOffer::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMySentOffers(buyerId: String): Flow<List<PriceOffer>> = flow {
        val uid = requireUserId()
        check(uid == buyerId) { "جلسة المستخدم تغيرت." }
        val path = "price_offers"
        emitAll(
            db.collection(path)
                .whereEqualTo("buyerId", buyerId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PriceOffer::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllReviews(): Flow<List<SellerReview>> = flow {
        requireUserId()
        emitAll(
            db.collection("reviews")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SellerReview::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    emit(emptyList())
                }
        )
    }

    fun observePromoCodesForAdmin(): Flow<List<PromoCode>> = flow {
        val uid = requireUserId()
        val path = "promo_codes"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PromoCode::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMyBrokerProfile(brokerId: String): Flow<BrokerProfile?> = flow {
        val uid = requireUserId()
        check(uid == brokerId) { "جلسة المستخدم تغيرت." }
        val path = "broker_codes"
        emitAll(
            db.collection(path)
                .whereEqualTo("brokerId", brokerId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        BrokerProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).firstOrNull()
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMyBrokerOrders(brokerId: String): Flow<List<Order>> = flow {
        val uid = requireUserId()
        check(uid == brokerId) { "جلسة المستخدم تغيرت." }
        val path = "orders"
        emitAll(
            db.collection(path)
                .whereEqualTo("brokerId", brokerId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Order::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllBrokersForAdmin(): Flow<List<BrokerProfile>> = flow {
        val uid = requireUserId()
        val path = "broker_codes"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        BrokerProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    // --- ADMIN STREAMS ---

    fun observeAllOrdersForAdmin(): Flow<List<Order>> = flow {
        val uid = requireUserId()
        val path = "orders"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Order::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllListingsForAdmin(): Flow<List<Listing>> = flow {
        val uid = requireUserId()
        val path = "listings"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Listing::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllReportsForAdmin(): Flow<List<ListingReport>> = flow {
        val uid = requireUserId()
        val path = "reports"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ListingReport::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeOrderDisputesForAdmin(): Flow<List<OrderDispute>> = flow {
        val uid = requireUserId()
        val path = "order_disputes"
        emitAll(
            db.collection(path).snapshots().map { snapshot ->
                snapshot.toObjects(
                    OrderDispute::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }.catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                }
                throw error
            }
        )
    }

    // --- MUTATIONS ---

    suspend fun saveSearch(
        name: String,
        searchTerm: String,
        category: String,
        location: String?,
        minPriceEgp: Long?,
        maxPriceEgp: Long?,
        size: String = "",
        condition: String = "",
        onlyFeatured: Boolean = false
    ): Result<Unit> {
        val path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/saved_searches"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(80)
            val cleanTerm = searchTerm.trim().take(80)
            val cleanLocation = location?.trim().orEmpty()
            val allowedCategories = setOf(
                "ALL", "WOMEN_SHOES", "WOMENS_CLOTHING", "KIDS_CLOTHING", "ACCESSORIES",
                "BAGS", "BEAUTY", "WATCHES"
            )
            require(cleanName.isNotBlank()) { "اكتب اسم البحث." }
            require(cleanTerm.length <= 80) { "كلمة البحث طويلة." }
            require(category in allowedCategories) { "القسم غير صالح." }
            require(size.length <= 20) { "المقاس غير صالح." }
            require(condition.isBlank() || condition in setOf("NEW_WITH_TAGS", "LIKE_NEW", "GOOD", "FAIR")) { "الحالة غير صالحة." }
            require(cleanLocation.isEmpty() || isAssiutDairutLocation(cleanLocation)) {
                "المكان خارج نطاق مستعملك الحالي."
            }
            require(minPriceEgp == null || minPriceEgp in 0..500000) { "الحد الأدنى للسعر غير صالح." }
            require(maxPriceEgp == null || maxPriceEgp in 0..500000) { "الحد الأعلى للسعر غير صالح." }
            require(minPriceEgp == null || maxPriceEgp == null || minPriceEgp <= maxPriceEgp) {
                "الحد الأدنى أكبر من الحد الأعلى."
            }
            val payload = mapOf(
                "userId" to uid,
                "name" to cleanName,
                "searchTerm" to cleanTerm,
                "category" to category,
                "location" to cleanLocation,
                "minPriceEgp" to minPriceEgp,
                "maxPriceEgp" to maxPriceEgp,
                "size" to size.trim(),
                "condition" to condition,
                "onlyFeatured" to onlyFeatured,
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid).collection("saved_searches")
                .add(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSavedSearch(searchId: String): Result<Unit> {
        val path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/saved_searches/$searchId"
        return try {
            val uid = requireUserId()
            require(searchId.isNotBlank()) { "البحث غير صالح." }
            db.collection("users").document(uid).collection("saved_searches")
                .document(searchId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveUserProfile(
        displayName: String,
        governorate: String,
        phone: String?
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val cleanName = displayName.trim()
            val cleanGov = governorate.trim()
            val cleanPhone = phone?.trim()?.takeIf { it.isNotEmpty() }
            require(cleanName.length in 1..60) { "الاسم يجب أن يكون بين ١ و٦٠ حرفاً" }
            require(cleanGov.length in 2..40 && isAssiutDairutLocation(cleanGov)) {
                "الاستخدام مقتصر على أهالي أسيوط وديروط فقط"
            }
            if (cleanPhone != null) {
                require(cleanPhone.length in 8..20) { "رقم الهاتف يجب أن يكون ٨ إلى ٢٠ رقماً" }
            }

            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                val updates = mutableMapOf<String, Any>(
                    "displayName" to cleanName,
                    "governorate" to cleanGov,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanPhone != null) {
                    updates["phone"] = cleanPhone
                } else {
                    updates["phone"] = FieldValue.delete()
                }
                docRef.update(updates).await()
            } else {
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", cleanName)
                    put("governorate", cleanGov)
                    if (cleanPhone != null) put("phone", cleanPhone)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createListing(
        sellerName: String,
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
        isFeatured: Boolean = false,
        boostFeeEgp: Long = 0L
    ): Result<String> {
        var docPath = "listings"
        return try {
            val uid = requireUserId()
            val cleanSellerName = sellerName.trim().ifEmpty { "بائع أسيوط وديروط" }.take(60)
            val cleanTitle = title.trim()
            val cleanDesc = description.trim()
            val cleanSize = size.trim()
            val cleanGov = governorate.trim()
            val cleanBrand = brand?.trim()?.takeIf { it.isNotEmpty() }
            val cleanArea = area?.trim()?.takeIf { it.isNotEmpty() }
            val cleanImage = imageBase64?.takeIf { it.isNotBlank() }

            require(cleanTitle.length in 3..100) { "عنوان القطعة يجب أن يكون بين ٣ و١٠٠ حرف" }
            require(priceEgp in 10..500000) { "السعر يجب أن يكون بين ١٠ و٥٠٠,٠٠٠ ج.م" }
            if (category != ClothingCategory.KUWAITI_PRODUCTS) {
                require(cleanDesc.length in 5..600) { "الوصف يجب أن يكون ٥ أحرف على الأقل" }
                require(cleanSize.length in 1..20) { "يرجى تحديد المقاس" }
                require(cleanGov.length in 2..40 && isAssiutDairutLocation("$cleanGov ${cleanArea.orEmpty()}")) {
                    "النشر متاح في ملوي وأسيوط ومراكزهما"
                }
                if (cleanBrand != null) require(cleanBrand.length <= 50) { "اسم الماركة طويل جداً" }
                if (cleanArea != null) require(cleanArea.length <= 50) { "اسم المنطقة طويل جداً" }
                if (originalPriceEgp != null) require(originalPriceEgp in 10..1000000) { "السعر الأصلي غير صالح" }
                if (cleanImage != null && !cleanImage.startsWith("http", true) && !cleanImage.startsWith("gs://", true)) require(cleanImage.length <= 200000) { "حجم الصورة كبير جداً" }
            }
            val effectiveTier = if (isFeatured && category != ClothingCategory.KUWAITI_PRODUCTS) FeaturedTier.FEATURED else FeaturedTier.STANDARD
            val effectiveBoostFee = if (effectiveTier == FeaturedTier.FEATURED) boostFeeEgp.coerceIn(10L, 10000L) else 0L

            val docRef = db.collection("listings").document()
            docPath = docRef.path
            val storedImage = storeListingImage(uid, docRef.id, cleanImage)
            val payload = buildMap<String, Any> {
                put("sellerId", uid)
                put("sellerName", cleanSellerName)
                put("title", cleanTitle)
                put("category", category.name)
                put("priceEgp", priceEgp)
                if (category != ClothingCategory.KUWAITI_PRODUCTS) {
                    put("description", cleanDesc)
                    put("size", cleanSize)
                    put("condition", condition.name)
                    if (cleanBrand != null) put("brand", cleanBrand)
                    put("governorate", cleanGov)
                    if (cleanArea != null) put("area", cleanArea)
                    if (originalPriceEgp != null) put("originalPriceEgp", originalPriceEgp)
                    if (storedImage != null) {
                        put("imageUrl", storedImage.first)
                        if (storedImage.second.isNotBlank()) put("imagePath", storedImage.second)
                    }
                    put("featuredTier", effectiveTier.name)
                    put("boostFeePaidEgp", effectiveBoostFee)
                }
                put("status", ListingStatus.AVAILABLE.name)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }

            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateListing(
        listingId: String,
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
        imageBase64: String?
    ): Result<Unit> {
        var docPath = "listings/$listingId"
        return try {
            requireUserId()
            require(listingId.isNotBlank()) { "معرف الإعلان غير صالح" }
            val cleanTitle = title.trim()
            val cleanDesc = description.trim()
            val cleanSize = size.trim()
            val cleanGov = governorate.trim()
            val cleanBrand = brand?.trim()?.takeIf { it.isNotEmpty() }
            val cleanArea = area?.trim()?.takeIf { it.isNotEmpty() }
            val cleanImage = imageBase64?.takeIf { it.isNotBlank() }

            require(cleanTitle.length in 3..100) { "عنوان القطعة يجب أن يكون بين ٣ و١٠٠ حرف" }
            require(priceEgp in 10..500000) { "السعر يجب أن يكون بين ١٠ و٥٠٠,٠٠٠ ج.م" }
            if (category != ClothingCategory.KUWAITI_PRODUCTS) {
                require(cleanDesc.length in 5..600) { "الوصف يجب أن يكون ٥ أحرف على الأقل" }
                require(cleanSize.length in 1..20) { "يرجى تحديد المقاس" }
                require(cleanGov.length in 2..40 && isAssiutDairutLocation(cleanGov)) {
                    "التعديل متاح لمناطق أسيوط وديروط فقط"
                }
                if (cleanBrand != null) require(cleanBrand.length <= 50) { "اسم الماركة طويل جداً" }
                if (cleanArea != null) require(cleanArea.length <= 50) { "اسم المنطقة طويل جداً" }
                if (originalPriceEgp != null) require(originalPriceEgp in 10..1000000) { "السعر الأصلي غير صالح" }
                if (cleanImage != null) require(cleanImage.length <= 200000) { "حجم الصورة كبير جداً" }
            }

            val docRef = db.collection("listings").document(listingId)
            docPath = docRef.path
            val storedImage = storeListingImage(requireUserId(), listingId, cleanImage)
            val updates = if (category == ClothingCategory.KUWAITI_PRODUCTS) {
                mutableMapOf<String, Any>(
                    "title" to cleanTitle,
                    "category" to category.name,
                    "priceEgp" to priceEgp,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            } else {
                mutableMapOf<String, Any>(
                    "title" to cleanTitle,
                    "description" to cleanDesc,
                    "category" to category.name,
                    "size" to cleanSize,
                    "condition" to condition.name,
                    "governorate" to cleanGov,
                    "priceEgp" to priceEgp,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).apply {
                    put("brand", cleanBrand ?: FieldValue.delete())
                    put("area", cleanArea ?: FieldValue.delete())
                    put("originalPriceEgp", originalPriceEgp ?: FieldValue.delete())
                    if (storedImage != null) {
                        put("imageUrl", storedImage.first)
                        if (storedImage.second.isNotBlank()) put("imagePath", storedImage.second)
                    } else {
                        put("imageUrl", FieldValue.delete())
                        put("imagePath", FieldValue.delete())
                        put("imageBase64", FieldValue.delete())
                    }
                }
            }

            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun boostListing(listingId: String, boostFeeEgp: Long): Result<Unit> {
        val docPath = "listings/$listingId"
        return try {
            requireUserId()
            require(listingId.isNotBlank()) { "معرف الإعلان غير صالح" }
            val cleanFee = boostFeeEgp.coerceIn(10L, 10000L)
            db.collection("listings").document(listingId).update(
                mapOf(
                    "featuredTier" to FeaturedTier.FEATURED.name,
                    "boostFeePaidEgp" to cleanFee,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateListingStatus(listingId: String, newStatus: ListingStatus): Result<Unit> {
        val docPath = "listings/$listingId"
        return try {
            requireUserId()
            require(listingId.isNotBlank()) { "معرف الإعلان غير صالح" }
            db.collection("listings").document(listingId).update(
                mapOf(
                    "status" to newStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteListing(listingId: String): Result<Unit> {
        val docPath = "listings/$listingId"
        return try {
            requireUserId()
            require(listingId.isNotBlank()) { "معرف الإعلان غير صالح" }
            db.collection("listings").document(listingId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleFavorite(listing: Listing, currentlyFavorite: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/favorites/${listing.id}"
        return try {
            val uid = requireUserId()
            require(listing.id.isNotBlank()) { "معرف القطعة غير صالح" }
            val docRef = db.collection("users").document(uid)
                .collection("favorites").document(listing.id)
            docPath = docRef.path
            if (currentlyFavorite) {
                docRef.delete().await()
            } else {
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("listingId", listing.id)
                    put("title", listing.title.take(100))
                    put("priceEgp", listing.priceEgp)
                    put("size", listing.size.ifBlank { "غير مطلوب" }.take(20))
                    put("governorate", listing.governorate.take(40))
                    put("category", listing.categoryEnum().name)
                    listing.imageBase64?.takeIf { it.isNotBlank() }?.let { put("imageBase64", it) }
                    put("createdAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun removeFavoriteById(listingId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/favorites/$listingId"
        return try {
            val uid = requireUserId()
            require(listingId.isNotBlank()) { "معرف القطعة غير صالح" }
            val docRef = db.collection("users").document(uid)
                .collection("favorites").document(listingId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun placeOrder(
        listing: Listing,
        buyerName: String,
        buyerPhone: String,
        deliveryGovernorate: String,
        deliveryAddress: String,
        buyerNote: String?,
        commissionPercent: Long,
        promoCode: PromoCode? = null,
        brokerProfile: BrokerProfile? = null
    ): Result<String> {
        var docPath = "orders"
        return try {
            val uid = requireUserId()
            require(listing.id.isNotBlank()) { "معرف القطعة غير صالح" }
            require(listing.sellerId != uid) { "لا يمكنك شراء قطعة قمت بعرضها بنفسك" }
            val cleanBuyerName = buyerName.trim().ifEmpty { "مشتري" }.take(60)
            val cleanPhone = buyerPhone.trim()
            val cleanGov = deliveryGovernorate.trim()
            val cleanAddress = deliveryAddress.trim()
            val cleanNote = buyerNote?.trim()?.takeIf { it.isNotEmpty() }

            require(cleanPhone.length in 8..20) { "يرجى إدخال رقم هاتف صحيح للتواصل (٨ أرقام على الأقل)" }
            require(cleanGov.length in 2..40 && isAssiutDairutLocation(cleanGov)) {
                "التوصيل والاستلام متاحان داخل أسيوط وديروط فقط"
            }
            require(cleanAddress.length in 5..250) { "يرجى كتابة عنوان التوصيل أو نقطة التلاقي بالتفصيل" }
            if (cleanNote != null) require(cleanNote.length <= 200) { "الملاحظة طويلة جداً" }

            val activeBroker = brokerProfile?.takeIf {
                it.isActive && it.brokerId != uid && it.code.matches(Regex("^[A-Z0-9]{3,16}$"))
            }
            val appliedPromo = promoCode?.takeIf { it.isActive && it.code.matches(Regex("^[A-Z0-9]{3,16}$")) }
            val discountEgp = if (appliedPromo != null) {
                ((listing.priceEgp * appliedPromo.discountPercent.coerceIn(5L, 50L)) / 100L)
                    .coerceAtMost((listing.priceEgp - 10L).coerceAtLeast(0L))
                    .coerceAtLeast(0L)
            } else {
                0L
            }
            val commissionQuote = com.example.analytics.CommissionCalculator.quote(
                itemPriceEgp = listing.priceEgp,
                commissionPercent = commissionPercent.coerceIn(1L, 25L),
                discountEgp = discountEgp,
                brokerCommissionPercent = activeBroker?.commissionPercent?.coerceIn(2L, 15L) ?: 0L
            )
            val platformFeeEgp = commissionQuote.platformFeeEgp
            val brokerCommissionEgp = commissionQuote.brokerCommissionEgp
            val sellerNetEgp = commissionQuote.sellerNetEgp

            val pinCode = (100000 + secureRandom.nextInt(900000)).toString()

            val orderRef = db.collection("orders").document()
            docPath = orderRef.path
            val pinRef = orderRef.collection("protection").document("pin")

            val orderPayload = buildMap<String, Any> {
                put("listingId", listing.id)
                put("listingTitle", listing.title.take(100))
                put("listingSize", listing.size.ifBlank { "غير مطلوب" }.take(20))
                put("listingPriceEgp", listing.priceEgp)
                put("platformFeeEgp", platformFeeEgp)
                put("sellerNetEgp", sellerNetEgp)
                listing.imageBase64?.takeIf { it.isNotBlank() }?.let { put("listingImageBase64", it) }
                put("buyerId", uid)
                put("buyerName", cleanBuyerName)
                put("buyerPhone", cleanPhone)
                put("deliveryGovernorate", cleanGov)
                put("deliveryAddress", cleanAddress)
                if (cleanNote != null) put("buyerNote", cleanNote)
                put("sellerId", listing.sellerId)
                put("sellerName", listing.sellerName.take(60))
                put("paymentMethod", "CASH_ON_DELIVERY")
                if (appliedPromo != null && discountEgp > 0L) {
                    put("promoCode", appliedPromo.code)
                    put("discountEgp", discountEgp)
                }
                if (activeBroker != null && brokerCommissionEgp > 0L) {
                    put("brokerId", activeBroker.brokerId)
                    put("brokerCode", activeBroker.code)
                    put("brokerName", activeBroker.brokerName.take(60))
                    put("brokerCommissionEgp", brokerCommissionEgp)
                }
                put("status", OrderStatus.PENDING.name)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }

            val pinPayload = mapOf(
                "orderId" to orderRef.id,
                "buyerId" to uid,
                "sellerId" to listing.sellerId,
                "pin" to pinCode,
                "createdAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(orderRef, orderPayload)
            batch.set(pinRef, pinPayload)
            batch.commit().await()
            Result.success(orderRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun cancelOrderByBuyer(orderId: String): Result<Unit> {
        val docPath = "orders/$orderId"
        return try {
            requireUserId()
            require(orderId.isNotBlank()) { "معرف الطلب غير صالح" }
            db.collection("orders").document(orderId).update(
                mapOf(
                    "status" to OrderStatus.CANCELLED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun confirmOrderBySeller(order: Order): Result<Unit> {
        val docPath = "orders/${order.id}"
        return try {
            val uid = requireUserId()
            require(order.id.isNotBlank() && order.listingId.isNotBlank())
            val orderRef = db.collection("orders").document(order.id)
            db.runTransaction { transaction ->
                val orderSnapshot = transaction.get(orderRef)
                check(orderSnapshot.exists()) { "الطلب غير موجود" }
                check(orderSnapshot.getString("sellerId") == uid) {
                    "غير مصرح بتأكيد هذا الطلب"
                }
                check(orderSnapshot.getString("status") == OrderStatus.PENDING.name) {
                    "الطلب لم يعد بانتظار التأكيد"
                }
                val listingId = orderSnapshot.getString("listingId")
                    ?: throw IllegalStateException("القطعة المرتبطة بالطلب غير موجودة")
                check(listingId == order.listingId) { "بيانات الطلب تغيرت، حدّث الشاشة" }
                val listingRef = db.collection("listings").document(listingId)
                val listingSnapshot = transaction.get(listingRef)
                check(listingSnapshot.exists()) { "القطعة لم تعد موجودة" }
                check(listingSnapshot.getString("sellerId") == uid) {
                    "غير مصرح بتأكيد هذا الطلب"
                }
                check(listingSnapshot.getString("status") == ListingStatus.AVAILABLE.name) {
                    "القطعة تم حجزها بالفعل لطلب آخر"
                }

                transaction.update(
                    orderRef,
                    mapOf(
                        "status" to OrderStatus.CONFIRMED.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                transaction.update(
                    listingRef,
                    mapOf(
                        "status" to ListingStatus.RESERVED.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                Unit
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deliverOrderBySeller(order: Order, submittedPin: String): Result<Unit> {
        val docPath = "orders/${order.id}"
        return try {
            val uid = requireUserId()
            require(order.id.isNotBlank() && order.listingId.isNotBlank())
            val cleanPin = submittedPin.trim()
            require(cleanPin.matches(Regex("^[0-9]{6}$"))) {
                "كود الحماية يجب أن يتكون من ٦ أرقام يقدمه المشتري عند الاستلام"
            }

            val orderRef = db.collection("orders").document(order.id)
            db.runTransaction { transaction ->
                val orderSnapshot = transaction.get(orderRef)
                check(orderSnapshot.exists()) { "الطلب غير موجود" }
                check(orderSnapshot.getString("sellerId") == uid) {
                    "غير مصرح بتحديث هذا الطلب"
                }
                check(orderSnapshot.getString("status") == OrderStatus.CONFIRMED.name) {
                    "يجب تأكيد الطلب قبل إتمام التسليم"
                }
                val listingId = orderSnapshot.getString("listingId")
                    ?: throw IllegalStateException("القطعة المرتبطة بالطلب غير موجودة")
                check(listingId == order.listingId) { "بيانات الطلب تغيرت، حدّث الشاشة" }
                val listingRef = db.collection("listings").document(listingId)
                val listingSnapshot = transaction.get(listingRef)
                check(listingSnapshot.exists() &&
                    listingSnapshot.getString("sellerId") == uid &&
                    listingSnapshot.getString("status") == ListingStatus.RESERVED.name
                ) { "حالة حجز القطعة غير صحيحة" }

                transaction.update(
                    orderRef,
                    mapOf(
                        "status" to OrderStatus.DELIVERED.name,
                        "submittedPin" to cleanPin,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                transaction.update(
                    listingRef,
                    mapOf(
                        "status" to ListingStatus.SOLD.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                Unit
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun declineOrderBySeller(order: Order): Result<Unit> {
        val docPath = "orders/${order.id}"
        return try {
            val uid = requireUserId()
            require(order.id.isNotBlank() && order.listingId.isNotBlank())
            val orderRef = db.collection("orders").document(order.id)
            db.runTransaction { transaction ->
                val orderSnapshot = transaction.get(orderRef)
                check(orderSnapshot.exists()) { "الطلب غير موجود" }
                check(orderSnapshot.getString("sellerId") == uid) {
                    "غير مصرح برفض هذا الطلب"
                }
                val currentStatus = orderSnapshot.getString("status")
                check(currentStatus == OrderStatus.PENDING.name ||
                    currentStatus == OrderStatus.CONFIRMED.name
                ) { "لا يمكن رفض الطلب في حالته الحالية" }
                val listingId = orderSnapshot.getString("listingId")
                    ?: throw IllegalStateException("القطعة المرتبطة بالطلب غير موجودة")
                check(listingId == order.listingId) { "بيانات الطلب تغيرت، حدّث الشاشة" }
                val listingRef = db.collection("listings").document(listingId)
                val listingSnapshot = transaction.get(listingRef)
                check(listingSnapshot.exists() &&
                    listingSnapshot.getString("sellerId") == uid
                ) { "القطعة المرتبطة بالطلب غير موجودة" }

                if (currentStatus == OrderStatus.CONFIRMED.name) {
                    check(listingSnapshot.getString("status") == ListingStatus.RESERVED.name) {
                        "حالة حجز القطعة غير صحيحة"
                    }
                    transaction.update(
                        listingRef,
                        mapOf(
                            "status" to ListingStatus.AVAILABLE.name,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                transaction.update(
                    orderRef,
                    mapOf(
                        "status" to OrderStatus.DECLINED.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                Unit
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitReport(
        listing: Listing,
        reason: String,
        details: String?
    ): Result<String> {
        var docPath = "reports"
        return try {
            val uid = requireUserId()
            require(listing.id.isNotBlank() && listing.sellerId.isNotBlank()) { "بيانات الإعلان غير صالحة" }
            val cleanReason = reason.trim()
            val cleanDetails = details?.trim()?.takeIf { it.isNotEmpty() }?.take(300)
            require(cleanReason.length in 3..80) { "يرجى اختيار سبب البلاغ" }

            val docRef = db.collection("reports").document()
            docPath = docRef.path
            val payload = buildMap<String, Any> {
                put("listingId", listing.id)
                put("listingTitle", listing.title.take(100))
                put("sellerId", listing.sellerId)
                put("reporterId", uid)
                put("reason", cleanReason)
                if (cleanDetails != null) put("details", cleanDetails)
                put("status", ReportStatus.OPEN.name)
                put("createdAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- ADMIN MUTATIONS ---

    suspend fun updatePlatformConfig(commissionPercent: Long, boostFeeEgp: Long): Result<Unit> {
        val docPath = "platform_config/settings"
        return try {
            requireUserId()
            require(commissionPercent in 1..25) { "نسبة العمولة يجب أن تكون بين ١٪ و٢٥٪" }
            require(boostFeeEgp in 10..5000) { "رسوم تمييز الإعلان يجب أن تكون بين ١٠ و٥٠٠٠ ج.م" }
            db.collection("platform_config").document("settings").set(
                mapOf(
                    "commissionPercent" to commissionPercent,
                    "boostFeeEgp" to boostFeeEgp,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun resolveReport(reportId: String, status: ReportStatus): Result<Unit> {
        val docPath = "reports/$reportId"
        return try {
            requireUserId()
            require(reportId.isNotBlank()) { "معرف البلاغ غير صالح" }
            db.collection("reports").document(reportId).update("status", status.name).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun adminRemoveListing(listingId: String, reportId: String? = null): Result<Unit> {
        val docPath = "listings/$listingId"
        return try {
            requireUserId()
            require(listingId.isNotBlank()) { "معرف الإعلان غير صالح" }
            val batch = db.batch()
            batch.delete(db.collection("listings").document(listingId))
            if (!reportId.isNullOrBlank()) {
                batch.update(
                    db.collection("reports").document(reportId),
                    "status",
                    ReportStatus.RESOLVED.name
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- PROMO CODES, PRICE OFFERS & VERIFIED REVIEWS ---

    suspend fun verifyPromoCode(rawCode: String): Result<PromoCode> {
        val normalized = rawCode.trim().uppercase()
        val docPath = "promo_codes/$normalized"
        return try {
            requireUserId()
            require(normalized.matches(Regex("^[A-Z0-9]{3,16}$"))) {
                "كود الخصم يجب أن يتكون من ٣ إلى ١٦ حرفاً أو رقماً بالإنجليزية"
            }
            val snapshot = db.collection("promo_codes").document(normalized).get().await()
            if (!snapshot.exists()) {
                return Result.failure(IllegalArgumentException("كود الخصم غير موجود"))
            }
            val promo = snapshot.toObject(PromoCode::class.java)
                ?: return Result.failure(IllegalArgumentException("بيانات الكود غير صالحة"))
            if (!promo.isActive) {
                return Result.failure(IllegalStateException("كود الخصم متوقف حالياً"))
            }
            Result.success(promo)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }

    suspend fun createPromoCode(rawCode: String, discountPercent: Long): Result<Unit> {
        val code = rawCode.trim().uppercase()
        val docPath = "promo_codes/$code"
        return try {
            requireUserId()
            require(code.matches(Regex("^[A-Z0-9]{3,16}$"))) {
                "الكود يجب أن يكون حروفاً وأرقاماً إنجليزية فقط (٣-١٦)"
            }
            require(discountPercent in 5L..50L) { "نسبة الخصم يجب أن تكون بين ٥٪ و٥٠٪" }
            db.collection("promo_codes").document(code).set(
                mapOf(
                    "code" to code,
                    "discountPercent" to discountPercent,
                    "isActive" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun togglePromoCode(code: String, isActive: Boolean): Result<Unit> {
        val docPath = "promo_codes/$code"
        return try {
            requireUserId()
            require(code.matches(Regex("^[A-Z0-9]{3,16}$")))
            db.collection("promo_codes").document(code).update(
                mapOf(
                    "isActive" to isActive,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePromoCode(code: String): Result<Unit> {
        val docPath = "promo_codes/$code"
        return try {
            requireUserId()
            require(code.matches(Regex("^[A-Z0-9]{3,16}$")))
            db.collection("promo_codes").document(code).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitPriceOffer(
        listing: Listing,
        buyerName: String,
        offeredPriceEgp: Long,
        note: String?
    ): Result<String> {
        var docPath = "price_offers"
        return try {
            val uid = requireUserId()
            require(listing.id.isNotBlank()) { "معرف القطعة غير صالح" }
            require(listing.sellerId != uid) { "لا يمكنك تقديم عرض سعر على إعلانك" }
            require(offeredPriceEgp in 10L until listing.priceEgp) {
                "يجب أن يكون السعر المقترح أقل من السعر الحالي (${listing.priceEgp} ج.م) ولا يقل عن ١٠ ج.م"
            }
            val cleanBuyerName = buyerName.trim().ifEmpty { "عضو أسيوط وديروط" }.take(60)
            val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }?.take(200)
            val docRef = db.collection("price_offers").document()
            docPath = docRef.path
            val payload = buildMap<String, Any> {
                put("listingId", listing.id)
                put("listingTitle", listing.title.take(100))
                put("listingPriceEgp", listing.priceEgp)
                put("offeredPriceEgp", offeredPriceEgp)
                listing.imageBase64?.takeIf { it.isNotBlank() }?.let { put("listingImageBase64", it) }
                put("buyerId", uid)
                put("buyerName", cleanBuyerName)
                put("sellerId", listing.sellerId)
                put("sellerName", listing.sellerName.ifBlank { "بائع أسيوط وديروط" }.take(60))
                if (cleanNote != null) put("note", cleanNote)
                put("status", OfferStatus.PENDING.name)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun acceptPriceOffer(offer: PriceOffer): Result<Unit> {
        val docPath = "price_offers/${offer.id}"
        return try {
            val uid = requireUserId()
            require(offer.id.isNotBlank() && offer.listingId.isNotBlank())
            check(offer.sellerId == uid) { "غير مصرح بقبول هذا العرض" }
            val batch = db.batch()
            batch.update(
                db.collection("price_offers").document(offer.id),
                mapOf(
                    "status" to OfferStatus.ACCEPTED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("listings").document(offer.listingId),
                mapOf(
                    "priceEgp" to offer.offeredPriceEgp,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun declinePriceOffer(offer: PriceOffer): Result<Unit> {
        val docPath = "price_offers/${offer.id}"
        return try {
            val uid = requireUserId()
            require(offer.id.isNotBlank())
            check(offer.sellerId == uid) { "غير مصرح برفض هذا العرض" }
            db.collection("price_offers").document(offer.id).update(
                mapOf(
                    "status" to OfferStatus.DECLINED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun cancelPriceOffer(offerId: String): Result<Unit> {
        val docPath = "price_offers/$offerId"
        return try {
            requireUserId()
            require(offerId.isNotBlank())
            db.collection("price_offers").document(offerId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitSellerReview(
        order: Order,
        rating: Long,
        comment: String?
    ): Result<Unit> {
        val docPath = "reviews/${order.id}"
        return try {
            val uid = requireUserId()
            require(order.id.isNotBlank() && order.listingId.isNotBlank()) { "بيانات الطلب غير صالحة" }
            check(order.buyerId == uid) { "غير مصرح بتقييم هذا الطلب" }
            require(order.statusEnum() == OrderStatus.DELIVERED) {
                "التقييم متاح فقط بعد تأكيد الاستلام بكود الحماية"
            }
            require(rating in 1L..5L) { "اختر تقييماً من ١ إلى ٥ نجوم" }
            val cleanComment = comment?.trim()?.takeIf { it.isNotEmpty() }?.take(250)
            val payload = buildMap<String, Any> {
                put("orderId", order.id)
                put("listingId", order.listingId)
                put("listingTitle", order.listingTitle.take(100))
                put("sellerId", order.sellerId)
                put("buyerId", uid)
                put("buyerName", order.buyerName.ifBlank { "مشتري موثق" }.take(60))
                put("rating", rating)
                if (cleanComment != null) put("comment", cleanComment)
                put("createdAt", FieldValue.serverTimestamp())
            }
            db.collection("reviews").document(order.id).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- COMMISSION BROKER SYSTEM ---

    suspend fun verifyBrokerCode(rawCode: String): Result<BrokerProfile> {
        val normalized = rawCode.trim().uppercase()
        val docPath = "broker_codes/$normalized"
        return try {
            val uid = requireUserId()
            require(normalized.matches(Regex("^[A-Z0-9]{3,16}$"))) {
                "كود الوسيط يجب أن يكون ٣ إلى ١٦ حرفاً أو رقماً بالإنجليزية"
            }
            val snapshot = db.collection("broker_codes").document(normalized).get().await()
            if (!snapshot.exists()) {
                return Result.failure(IllegalArgumentException("كود الوسيط غير موجود"))
            }
            val broker = snapshot.toObject(BrokerProfile::class.java)
                ?: return Result.failure(IllegalArgumentException("بيانات الوسيط غير صالحة"))
            if (!broker.isActive) {
                return Result.failure(IllegalStateException("كود الوسيط متوقف حالياً"))
            }
            if (broker.brokerId == uid) {
                return Result.failure(IllegalArgumentException("لا يمكنك استخدام كود الوساطة الخاص بك على طلب شرائك"))
            }
            Result.success(broker)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }

    suspend fun registerOrUpdateBroker(
        existingCode: String?,
        rawDesiredCode: String,
        brokerName: String,
        phone: String,
        zone: String,
        commissionPercent: Long
    ): Result<String> {
        var docPath = "broker_codes"
        return try {
            val uid = requireUserId()
            val cleanName = brokerName.trim().take(60)
            val cleanPhone = phone.trim()
            val cleanZone = zone.trim()
            require(cleanName.length in 2..60) { "يرجى إدخال اسم الوسيط (حرفين على الأقل)" }
            require(cleanPhone.length in 8..20) { "يرجى إدخال رقم موبايل صحيح للتواصل" }
            require(cleanZone.length in 2..40 && isAssiutDairutLocation(cleanZone)) {
                "الوساطة متاحة داخل أسيوط وديروط فقط"
            }
            require(commissionPercent in 2L..15L) { "نسبة عمولة الوسيط يجب أن تكون بين ٢٪ و١٥٪" }

            if (!existingCode.isNullOrBlank()) {
                val docRef = db.collection("broker_codes").document(existingCode)
                docPath = docRef.path
                docRef.update(
                    mapOf(
                        "brokerName" to cleanName,
                        "phone" to cleanPhone,
                        "zone" to cleanZone,
                        "commissionPercent" to commissionPercent,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(existingCode)
            } else {
                val normalizedDesired = rawDesiredCode.trim().uppercase()
                val finalCode = if (normalizedDesired.isNotEmpty()) {
                    require(normalizedDesired.matches(Regex("^[A-Z0-9]{3,16}$"))) {
                        "كود الوسيط يجب أن يكون حروفاً وأرقاماً إنجليزية فقط (٣-١٦)"
                    }
                    normalizedDesired
                } else {
                    val suffix = uid.uppercase().filter { it.isLetterOrDigit() }.takeLast(4).padEnd(4, '7')
                    "BRK$suffix"
                }
                val docRef = db.collection("broker_codes").document(finalCode)
                docPath = docRef.path
                val existingSnap = docRef.get().await()
                if (existingSnap.exists()) {
                    return Result.failure(IllegalArgumentException("كود الوسيط ($finalCode) محجوز بالفعل، اختر كوداً آخر"))
                }
                val payload = mapOf(
                    "code" to finalCode,
                    "brokerId" to uid,
                    "brokerName" to cleanName,
                    "phone" to cleanPhone,
                    "zone" to cleanZone,
                    "commissionPercent" to commissionPercent,
                    "isActive" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                Result.success(finalCode)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleBrokerActive(code: String, isActive: Boolean): Result<Unit> {
        val docPath = "broker_codes/$code"
        return try {
            requireUserId()
            require(code.matches(Regex("^[A-Z0-9]{3,16}$")))
            db.collection("broker_codes").document(code).update(
                mapOf(
                    "isActive" to isActive,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateOrderDisputeStatus(disputeId: String, status: String): Result<Unit> {
        val docPath = "order_disputes/$disputeId"
        return try {
            requireUserId()
            require(disputeId.isNotBlank()) { "معرف الشكوى غير صالح" }
            require(status in setOf("OPEN", "UNDER_REVIEW", "RESOLVED", "DISMISSED")) {
                "حالة الشكوى غير صالحة"
            }
            db.collection("order_disputes").document(disputeId).update("status", status).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitOrderDispute(order: Order, reason: String, details: String): Result<String> {
        var docPath = "order_disputes"
        return try {
            val uid = requireUserId()
            require(order.id.isNotBlank()) { "معرف الطلب غير صالح" }
            check(uid == order.buyerId || uid == order.sellerId) { "البلاغ متاح لطرفي الطلب فقط" }
            require(order.statusEnum() != OrderStatus.CANCELLED && order.statusEnum() != OrderStatus.DECLINED) {
                "لا يمكن فتح نزاع على طلب ملغي أو مرفوض"
            }
            val cleanReason = reason.trim().take(80)
            val cleanDetails = details.trim().take(500)
            require(cleanReason.length >= 3) { "اختر سببًا واضحًا للمشكلة" }
            require(cleanDetails.length >= 10) { "اكتب تفاصيل المشكلة (١٠ أحرف على الأقل)" }
            val otherParty = if (uid == order.buyerId) order.sellerId else order.buyerId
            val ref = db.collection("order_disputes").document()
            docPath = ref.path
            ref.set(mapOf(
                "orderId" to order.id,
                "reporterId" to uid,
                "otherPartyId" to otherParty,
                "reason" to cleanReason,
                "details" to cleanDetails,
                "status" to "OPEN",
                "createdAt" to FieldValue.serverTimestamp()
            )).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- NEW MARKETPLACE FEATURES: SWAPS, BUYER REQUESTS, AUCTIONS, PRICE ALERTS ---

    fun observePriceAlerts(userId: String): Flow<List<ListingPriceAlert>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "جلسة المستخدم تغيرت." }
        emitAll(
            db.collection("price_alerts").whereEqualTo("userId", uid).snapshots().map { snapshot ->
                snapshot.toObjects(ListingPriceAlert::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
        )
    }

    suspend fun createPriceAlert(listing: Listing, targetPriceEgp: Long): Result<String> {
        var docPath = "price_alerts"
        return try {
            val uid = requireUserId()
            require(listing.id.isNotBlank() && listing.priceEgp > 0L)
            require(targetPriceEgp in 10L until listing.priceEgp) { "حدد سعراً أقل من السعر الحالي." }
            val ref = db.collection("price_alerts").document()
            docPath = ref.path
            ref.set(mapOf(
                "userId" to uid,
                "listingId" to listing.id,
                "listingTitle" to listing.title.take(100),
                "targetPriceEgp" to targetPriceEgp,
                "lastKnownPriceEgp" to listing.priceEgp,
                "isActive" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )).await()
            Result.success(ref.id)
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }


    suspend fun markPriceAlertTriggered(alert: ListingPriceAlert, currentPriceEgp: Long): Result<Unit> {
        val docPath = "price_alerts/" + alert.id
        return try {
            val uid = requireUserId()
            require(alert.id.isNotBlank() && alert.userId == uid)
            require(currentPriceEgp in 0L..500000L)
            val alertRef = db.collection("price_alerts").document(alert.id)
            val notificationRef = db.collection("users").document(uid).collection("notifications").document()
            val now = FieldValue.serverTimestamp()
            db.runBatch { batch ->
                batch.update(alertRef, mapOf(
                    "isActive" to false,
                    "lastKnownPriceEgp" to currentPriceEgp,
                    "updatedAt" to now
                ))
                batch.set(notificationRef, mapOf(
                    "senderId" to uid,
                    "recipientId" to uid,
                    "type" to "PRICE_ALERT",
                    "title" to "السعر وصل للحد اللي حددته",
                    "body" to "${alert.listingTitle} أصبح بسعر ${currentPriceEgp} ج.م",
                    "conversationId" to "",
                    "listingId" to alert.listingId,
                    "alertId" to alert.id,
                    "read" to false,
                    "createdAt" to now
                ))
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePriceAlert(alertId: String): Result<Unit> {
        val docPath = "price_alerts/$alertId"
        return try {
            requireUserId()
            require(alertId.isNotBlank())
            db.collection("price_alerts").document(alertId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitProductSwap(listing: Listing, offeredListing: Listing, note: String?): Result<String> {
        var docPath = "product_swaps"
        return try {
            val uid = requireUserId()
            require(listing.id.isNotBlank() && offeredListing.id.isNotBlank())
            require(listing.id != offeredListing.id) { "لا يمكن تبديل المنتج بنفسه." }
            require(listing.sellerId != uid && offeredListing.sellerId == uid) { "اختار إعلاناً تملكه ومنتجاً لبائع آخر." }
            require(listing.status == ListingStatus.AVAILABLE.name && offeredListing.status == ListingStatus.AVAILABLE.name) {
                "لا يمكن التبديل على منتج غير متاح."
            }
            val ref = db.collection("product_swaps").document()
            docPath = ref.path
            ref.set(mapOf(
                "listingId" to listing.id,
                "listingTitle" to listing.title.take(100),
                "listingOwnerId" to listing.sellerId,
                "listingOwnerName" to listing.sellerName.take(60),
                "offeredListingId" to offeredListing.id,
                "offeredListingTitle" to offeredListing.title.take(100),
                "offeredListingOwnerId" to uid,
                "offeredListingImageUrl" to (offeredListing.imageUrl ?: ""),
                "note" to (note?.trim()?.take(300) ?: ""),
                "initiatorId" to uid,
                "recipientId" to listing.sellerId,
                "status" to SwapStatus.PENDING.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )).await()
            Result.success(ref.id)
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun respondToProductSwap(swapId: String, accept: Boolean): Result<Unit> {
        val docPath = "product_swaps/$swapId"
        return try {
            val uid = requireUserId()
            require(swapId.isNotBlank())
            val ref = db.collection("product_swaps").document(swapId)
            val snapshot = ref.get().await()
            val offer = snapshot.toObject(ProductSwapOffer::class.java)
                ?: throw IllegalStateException("طلب التبديل غير موجود.")
            check(offer.recipientId == uid && offer.status == SwapStatus.PENDING.name) {
                "لا يمكنك الرد على طلب التبديل ده."
            }
            ref.update(mapOf(
                "status" to if (accept) SwapStatus.ACCEPTED.name else SwapStatus.DECLINED.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )).await()
            Result.success(Unit)
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeOpenBuyerRequests(): Flow<List<BuyerProductRequest>> = flow {
        requireUserId()
        emitAll(
            db.collection("buyer_requests").whereEqualTo("status", BuyerRequestStatus.OPEN.name)
                .snapshots().map { snapshot ->
                    snapshot.toObjects(BuyerProductRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
        )
    }

    suspend fun createBuyerRequest(request: BuyerProductRequest): Result<String> {
        var docPath = "buyer_requests"
        return try {
            val uid = requireUserId()
            require(request.title.trim().length in 3..100) { "اكتب اسم المنتج المطلوب." }
            require(request.description.length <= 500)
            require(request.minPriceEgp == null || request.minPriceEgp >= 0L)
            require(request.maxPriceEgp == null || request.maxPriceEgp >= 0L)
            require(request.minPriceEgp == null || request.maxPriceEgp == null || request.minPriceEgp <= request.maxPriceEgp) {
                "الحد الأدنى للسعر أكبر من الحد الأقصى."
            }
            require(isAssiutDairutLocation(request.governorate)) { "اختار مركزاً داخل نطاق مستعملك." }
            val ref = db.collection("buyer_requests").document()
            docPath = ref.path
            ref.set(mapOf(
                "buyerId" to uid,
                "buyerName" to request.buyerName.trim().take(60),
                "title" to request.title.trim().take(100),
                "description" to request.description.trim().take(500),
                "category" to request.category,
                "size" to request.size.take(20),
                "condition" to request.condition,
                "governorate" to request.governorate.take(80),
                "minPriceEgp" to request.minPriceEgp,
                "maxPriceEgp" to request.maxPriceEgp,
                "status" to BuyerRequestStatus.OPEN.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )).await()
            Result.success(ref.id)
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createProductAuction(
        listing: Listing,
        startingPriceEgp: Long,
        minimumIncrementEgp: Long,
        startsAt: Timestamp,
        endsAt: Timestamp
    ): Result<String> {
        var docPath = "product_auctions"
        return try {
            val uid = requireUserId()
            require(listing.sellerId == uid && listing.status == ListingStatus.AVAILABLE.name) {
                "يمكنك إنشاء مزاد لإعلان متاح تملكه فقط."
            }
            require(startingPriceEgp in 10L..500000L && minimumIncrementEgp in 1L..50000L)
            require(endsAt > startsAt && endsAt > Timestamp.now()) { "موعد انتهاء المزاد غير صالح." }
            val ref = db.collection("product_auctions").document()
            docPath = ref.path
            ref.set(mapOf(
                "listingId" to listing.id,
                "sellerId" to uid,
                "sellerName" to listing.sellerName.take(60),
                "title" to listing.title.take(100),
                "imageUrl" to (listing.imageUrl ?: ""),
                "startingPriceEgp" to startingPriceEgp,
                "currentPriceEgp" to startingPriceEgp,
                "minimumIncrementEgp" to minimumIncrementEgp,
                "startsAt" to startsAt,
                "endsAt" to endsAt,
                "status" to AuctionStatus.SCHEDULED.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )).await()
            Result.success(ref.id)
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun placeAuctionBid(auction: ProductAuction, amountEgp: Long, bidderName: String): Result<String> {
        val docPath = "product_auctions/${auction.id}"
        return try {
            val uid = requireUserId()
            require(auction.id.isNotBlank() && auction.sellerId != uid)
            require(amountEgp in 10L..500000L)
            val auctionRef = db.collection("product_auctions").document(auction.id)
            val bidRef = db.collection("auction_bids").document()
            val bidId = db.runTransaction { transaction ->
                val snapshot = transaction.get(auctionRef)
                val current = snapshot.toObject(ProductAuction::class.java)
                    ?: throw IllegalStateException("المزاد غير موجود.")
                val now = Timestamp.now()
                check(current.status in listOf(AuctionStatus.SCHEDULED.name, AuctionStatus.LIVE.name) &&
                    current.startsAt != null && current.startsAt <= now &&
                    current.endsAt != null && current.endsAt > now) { "المزاد لم يبدأ أو انتهى." }
                check(current.sellerId != uid) { "لا يمكنك المزايدة على مزادك." }
                check(amountEgp >= current.currentPriceEgp + current.minimumIncrementEgp) { "المزايدة أقل من الحد المطلوب." }
                transaction.set(bidRef, mapOf(
                    "auctionId" to current.id,
                    "bidderId" to uid,
                    "bidderName" to bidderName.trim().take(60),
                    "amountEgp" to amountEgp,
                    "createdAt" to FieldValue.serverTimestamp()
                ))
                transaction.update(auctionRef, mapOf(
                    "currentPriceEgp" to amountEgp,
                    "highestBidderId" to uid,
                    "highestBidderName" to bidderName.trim().take(60),
                    "lastBidId" to bidRef.id,
                    "status" to AuctionStatus.LIVE.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                ))
                bidRef.id
            }.await()
            Result.success(bidId)
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }


    fun observeSellerVerification(userId: String): Flow<SellerVerification?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "جلسة المستخدم تغيرت." }
        emitAll(
            db.collection("seller_verifications").document(uid).snapshots().map { snapshot ->
                snapshot.toObject(SellerVerification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
        )
    }

    fun observePendingSellerVerificationsForAdmin(): Flow<List<SellerVerification>> = flow {
        requireUserId()
        emitAll(
            db.collection("seller_verifications")
                .whereEqualTo("status", SellerVerificationStatus.PENDING.name)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(SellerVerification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.submittedAt ?: Timestamp(0, 0) }
                }
        )
    }

    suspend fun reviewSellerVerification(sellerId: String, status: String): Result<Unit> {
        val docPath = "seller_verifications/$sellerId"
        return try {
            requireUserId()
            require(sellerId.isNotBlank()) { "معرف البائعة غير صالح." }
            require(status in setOf(SellerVerificationStatus.VERIFIED.name, SellerVerificationStatus.REJECTED.name)) {
                "حالة التوثيق غير صالحة."
            }
            db.collection("seller_verifications").document(sellerId).update(
                mapOf(
                    "status" to status,
                    "reviewerId" to auth.currentUser?.uid,
                    "reviewedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun submitSellerVerification(documentType: String, documentReference: String): Result<Unit> {
        val docPath = "seller_verifications/" + (auth.currentUser?.uid.orEmpty())
        return try {
            val uid = requireUserId()
            require(documentType.trim().length in 2..40)
            require(documentReference.trim().length in 5..500)
            val ref = db.collection("seller_verifications").document(uid)
            val existing = ref.get().await()
            if (existing.exists()) {
                check(existing.getString("status") == "REJECTED") { "طلب التوثيق موجود بالفعل أو قيد المراجعة." }
                ref.update(mapOf(
                    "status" to "PENDING",
                    "documentType" to documentType.trim().take(40),
                    "documentReference" to documentReference.trim().take(500),
                    "submittedAt" to FieldValue.serverTimestamp()
                )).await()
            } else {
                ref.set(mapOf(
                    "sellerId" to uid,
                    "sellerName" to (auth.currentUser?.displayName ?: "عضو مستعملك").take(60),
                    "status" to "PENDING",
                    "documentType" to documentType.trim().take(40),
                    "documentReference" to documentReference.trim().take(500),
                    "submittedAt" to FieldValue.serverTimestamp()
                )).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    fun observeRewardWallet(userId: String): Flow<RewardWallet?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "جلسة المستخدم تغيرت." }
        emitAll(
            db.collection("reward_wallets").document(uid).snapshots().map { snapshot ->
                snapshot.toObject(RewardWallet::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
        )
    }

    fun observeRewardTransactions(userId: String): Flow<List<RewardTransaction>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "جلسة المستخدم تغيرت." }
        emitAll(
            db.collection("reward_transactions").whereEqualTo("userId", uid).snapshots().map { snapshot ->
                snapshot.toObjects(RewardTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
        )
    }

    fun observeAuctions(): Flow<List<ProductAuction>> = flow {
        requireUserId()
        emitAll(
            db.collection("product_auctions")
                .whereIn("status", listOf(AuctionStatus.SCHEDULED.name, AuctionStatus.LIVE.name, AuctionStatus.ENDED.name))
                .snapshots().map { snapshot ->
                    snapshot.toObjects(ProductAuction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.startsAt ?: Timestamp(0, 0) }
                }
        )
    }

    fun observeAuctionBids(auctionId: String): Flow<List<AuctionBid>> = flow {
        requireUserId()
        require(auctionId.isNotBlank())
        emitAll(
            db.collection("auction_bids").whereEqualTo("auctionId", auctionId).snapshots().map { snapshot ->
                snapshot.toObjects(AuctionBid::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.amountEgp }
            }
        )
    }

}
