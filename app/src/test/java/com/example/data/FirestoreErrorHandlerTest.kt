package com.example.data

import org.junit.Assert.assertEquals
import org.junit.Test

class FirestoreErrorHandlerTest {
    @Test
    fun keepsArabicValidationMessageForCustomer() {
        val message = userFacingErrorMessage(
            IllegalArgumentException("السعر يجب أن يكون بين ١٠ و٥٠٠,٠٠٠ ج.م"),
            "تعذر نشر القطعة"
        )

        assertEquals("السعر يجب أن يكون بين ١٠ و٥٠٠,٠٠٠ ج.م", message)
    }

    @Test
    fun usesSafeFallbackForUnknownBackendFailure() {
        val message = userFacingErrorMessage(
            RuntimeException("PERMISSION_DENIED: private document path and backend details"),
            "تعذر نشر القطعة"
        )

        assertEquals("تعذر نشر القطعة", message)
    }

    @Test
    fun usesFallbackWhenValidationErrorHasNoMessage() {
        val message = userFacingErrorMessage(
            IllegalStateException(),
            "تعذر إتمام الطلب"
        )

        assertEquals("تعذر إتمام الطلب", message)
    }
}
