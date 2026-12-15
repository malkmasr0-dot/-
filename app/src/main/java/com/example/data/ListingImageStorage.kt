package com.example.data

import android.util.Base64
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import kotlinx.coroutines.tasks.await

/**
 * Uploads compressed JPEG listing images to the owner's private namespace.
 * Existing Base64 documents remain readable during the migration.
 */
class ListingImageStorage(
    private val storage: FirebaseStorage = FirebaseStorage.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    suspend fun uploadBase64(listingId: String, imageBase64: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("يجب تسجيل الدخول قبل رفع الصورة.")
        require(listingId.matches(Regex("^[A-Za-z0-9_-]{1,128}$"))) {
            "معرف الإعلان غير صالح."
        }
        val encoded = imageBase64.substringAfter("base64,", imageBase64).trim()
        require(encoded.isNotEmpty() && encoded.length <= 2_800_000) {
            "حجم الصورة غير صالح."
        }
        val bytes = try {
            Base64.decode(encoded, Base64.DEFAULT)
        } catch (_: IllegalArgumentException) {
            throw IllegalArgumentException("صيغة الصورة غير صالحة.")
        }
        require(bytes.isNotEmpty() && bytes.size <= 2 * 1024 * 1024) {
            "حجم الصورة يجب ألا يتجاوز ٢ ميجابايت."
        }
        val ref = storage.reference
            .child("users/$uid/listings/$listingId/cover.jpg")
        val metadata = StorageMetadata.Builder()
            .setContentType("image/jpeg")
            .build()
        ref.putBytes(bytes, metadata).await()
        return ref.downloadUrl.await().toString()
    }

    suspend fun deleteListingImage(listingId: String) {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("يجب تسجيل الدخول.")
        require(listingId.matches(Regex("^[A-Za-z0-9_-]{1,128}$")))
        storage.reference.child("users/$uid/listings/$listingId/cover.jpg")
            .delete().await()
    }
}