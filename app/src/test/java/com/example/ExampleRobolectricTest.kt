package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
// Keep Robolectric on API 35; the CI Android SDK is 36.1 and the current
// Robolectric runtime cannot reliably boot API 36.1.
@Config(sdk = [35])
class ExampleRobolectricTest {

  @Test
  fun `read Arabic app name from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("دولاب أسيوط وديروط", appName)
  }
}
