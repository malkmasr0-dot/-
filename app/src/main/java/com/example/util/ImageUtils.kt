package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.model.BrokerProfile
import com.example.model.Listing
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

private val decodedImageCache = LruCache<String, ImageBitmap>(40)

fun encodeUriToCompressedBase64(context: Context, uri: Uri): String? {
    return try {
        val resolver = context.contentResolver
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOptions)
        }
        val origW = boundsOptions.outWidth
        val origH = boundsOptions.outHeight
        if (origW <= 0 || origH <= 0) return null

        val maxDim = 480
        var sampleSize = 1
        while (origW / sampleSize > maxDim * 2 || origH / sampleSize > maxDim * 2) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val sampledBitmap = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: return null

        val scale = max(sampledBitmap.width, sampledBitmap.height).let { largest ->
            if (largest > maxDim) maxDim.toFloat() / largest.toFloat() else 1f
        }
        val targetBitmap = if (scale < 1f) {
            val newW = (sampledBitmap.width * scale).roundToInt().coerceAtLeast(1)
            val newH = (sampledBitmap.height * scale).roundToInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(sampledBitmap, newW, newH, true).also {
                if (it != sampledBitmap) sampledBitmap.recycle()
            }
        } else {
            sampledBitmap
        }

        val output = ByteArrayOutputStream()
        var quality = 68
        targetBitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)
        while (output.size() > 130_000 && quality > 30) {
            output.reset()
            quality -= 12
            targetBitmap.compress(Bitmap.CompressFormat.JPEG, quality, output)
        }
        val bytes = output.toByteArray()
        targetBitmap.recycle()

        val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
        if (encoded.length <= 190_000) encoded else null
    } catch (_: Exception) {
        null
    }
}

fun isRemoteImageReference(value: String?): Boolean =
    value?.trim()?.let { it.startsWith("https://", true) || it.startsWith("http://", true) } == true

private fun extractImagePayload(value: String): String {
    val trimmed = value.trim()
    if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
        val json = org.json.JSONObject(trimmed)
        listOf("url", "downloadURL", "downloadUrl", "imageUrl", "src", "dataUrl",
            "data", "imageBase64", "base64").forEach { key ->
            val nested = json.opt(key)
            if (nested is String && nested.isNotBlank()) return extractImagePayload(nested)
        }
    }
    return trimmed
}

fun decodeBase64ToImageBitmap(base64: String?): ImageBitmap? {
    if (base64.isNullOrBlank() || isRemoteImageReference(base64)) return null
    decodedImageCache.get(base64)?.let { return it }
    return try {
        val source = extractImagePayload(base64)
        if (isRemoteImageReference(source)) return null
        // Accept data URLs, MIME-prefixed Base64, URL-safe Base64 and legacy raw Base64.
        val encodedPayload = source.substringAfter("base64,", source)
            .substringAfter("base64:", source.substringAfter("base64,", source))
            .filterNot { it.isWhitespace() }
            .replace('-', '+')
            .replace('_', '/')
        val bytes = Base64.decode(encodedPayload, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()?.also { bitmap ->
            decodedImageCache.put(base64, bitmap)
        }
    } catch (_: Exception) {
        null
    }
}

@Composable
fun rememberResolvedImageReference(reference: String?): String? {
    val state by produceState(initialValue = reference, key1 = reference) {
        val source = reference?.trim().orEmpty()
        value = if (source.startsWith("gs://", ignoreCase = true)) {
            try {
                withContext(Dispatchers.IO) {
                    FirebaseStorage.getInstance().getReferenceFromUrl(source).downloadUrl.await().toString()
                }
            } catch (_: Exception) { null }
        } else source.takeIf { it.isNotBlank() }
    }
    return state
}

@Composable
fun rememberAsyncBase64Image(base64: String?): ImageBitmap? {
    val cached = if (base64.isNullOrBlank()) null else decodedImageCache.get(base64)
    val state by produceState(initialValue = cached, key1 = base64) {
        value = if (base64.isNullOrBlank()) {
            null
        } else {
            decodedImageCache.get(base64) ?: withContext(Dispatchers.Default) {
                decodeBase64ToImageBitmap(base64)
            }
        }
    }
    return state
}

fun formatEgp(amount: Long): String {
    val formatted = "%,d".format(amount)
    return "$formatted ج.م"
}

fun shareListingMarketingPost(context: Context, listing: Listing) {
    val brandLine = listing.brand?.takeIf { it.isNotBlank() }?.let { "🏷️ الماركة: $it\n" } ?: ""
    val areaSuffix = listing.area?.takeIf { it.isNotBlank() }?.let { " - $it" } ?: ""
    val shareText = buildString {
        append("✨ متاح الآن على منصة دولاب أسيوط وديروط\n\n")
        append("🛍️ ${listing.title}\n")
        append("🔖 كود التوثيق: ${listing.verificationCode()}\n")
        append(brandLine)
        append("📂 القسم: ${listing.categoryEnum().labelAr}\n")
        append("📏 المقاس: ${listing.size} • الحالة: ${listing.conditionEnum().labelAr}\n")
        append("💰 السعر: ${formatEgp(listing.priceEgp)}\n")
        append("📍 لأهالي أسيوط وديروط فقط • المنطقة: ${listing.governorate}$areaSuffix\n")
        append("🛡️ الدفع عند الاستلام مع كود حماية ٦ أرقام بعد الفحص\n")
        append("👤 البائع: ${listing.sellerName}")
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, listing.title)
        putExtra(Intent.EXTRA_TEXT, shareText)
    }
    context.startActivity(Intent.createChooser(intent, "تسويق ومشاركة المنتج"))
}

fun shareListingAsBrokerPost(context: Context, listing: Listing, broker: BrokerProfile) {
    val brandLine = listing.brand?.takeIf { it.isNotBlank() }?.let { "🏷️ الماركة: $it\n" } ?: ""
    val areaSuffix = listing.area?.takeIf { it.isNotBlank() }?.let { " - $it" } ?: ""
    val shareText = buildString {
        append("🤝 عرض حصري عبر الوسيط المعتمد (${broker.brokerName}) في دولاب أسيوط وديروط\n\n")
        append("🛍️ ${listing.title}\n")
        append("🔖 كود التوثيق: ${listing.verificationCode()}\n")
        append(brandLine)
        append("📂 القسم: ${listing.categoryEnum().labelAr} • المقاس: ${listing.size}\n")
        append("💰 السعر: ${formatEgp(listing.priceEgp)}\n")
        append("📍 لأهالي أسيوط وديروط فقط • المنطقة: ${listing.governorate}$areaSuffix\n")
        append("⭐ أدخل كود الوسيط عند الطلب: ${broker.code}\n")
        append("📞 للتواصل مع الوسيط: ${broker.phone}\n")
        append("🛡️ الدفع عند الاستلام بكود حماية ٦ أرقام بعد المعاينة")
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, "${listing.title} - كود الوسيط ${broker.code}")
        putExtra(Intent.EXTRA_TEXT, shareText)
    }
    context.startActivity(Intent.createChooser(intent, "تسويق بكود الوسيط بالعمولة"))
}
