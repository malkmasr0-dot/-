package com.example.data

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

/**
 * Keep Firebase diagnostics in Logcat without exposing account identifiers,
 * provider details, document contents, or raw backend messages to customers.
 */
fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): String {
    val rootError = generateSequence(exception) { it.cause }
        .firstOrNull { it is FirebaseFirestoreException }
        ?: exception

    val code = (rootError as? FirebaseFirestoreException)?.code?.name ?: "NON_FIRESTORE"
    Log.e(
        "FirestoreError",
        "operation=${operationType.value}, code=$code, path=${path ?: "unknown"}"
    )
    return userFacingErrorMessage(rootError, "تعذر تنفيذ العملية حالياً. حاول مرة أخرى.")
}

/** Converts backend failures into short Arabic messages suitable for customer UI. */
fun userFacingErrorMessage(error: Throwable, fallback: String): String {
    val rootError = generateSequence(error) { it.cause }
        .firstOrNull { it is FirebaseFirestoreException }
        ?: error

    if (rootError is IllegalArgumentException || rootError is IllegalStateException) {
        return rootError.message?.trim()?.takeIf { it.isNotEmpty() } ?: fallback
    }

    val firestoreError = rootError as? FirebaseFirestoreException ?: return fallback
    return when (firestoreError.code) {
        FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "تعذر تنفيذ العملية بسبب صلاحيات الحساب أو إعدادات الخدمة. حاول تسجيل الدخول مرة أخرى."
        FirebaseFirestoreException.Code.UNAUTHENTICATED ->
            "انتهت جلسة الدخول. سجّل الدخول مرة أخرى ثم حاول."
        FirebaseFirestoreException.Code.UNAVAILABLE,
        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
            "الاتصال بالخدمة غير مستقر. تحقق من الإنترنت وحاول مرة أخرى."
        FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED ->
            "الخدمة مشغولة حالياً. انتظر قليلاً ثم حاول مرة أخرى."
        FirebaseFirestoreException.Code.ALREADY_EXISTS ->
            "هذا العنصر موجود بالفعل."
        FirebaseFirestoreException.Code.NOT_FOUND ->
            "العنصر المطلوب لم يعد موجوداً. حدّث الصفحة وحاول مرة أخرى."
        FirebaseFirestoreException.Code.INVALID_ARGUMENT,
        FirebaseFirestoreException.Code.FAILED_PRECONDITION ->
            "البيانات غير مكتملة أو لم تعد صالحة. راجع البيانات وحاول مرة أخرى."
        else -> fallback
    }
}
