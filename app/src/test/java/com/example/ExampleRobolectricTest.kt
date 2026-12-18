package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [19])
class ExampleRobolectricTest {
    @Test
    fun `app name matches NekoAyu on API 19`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("NekoAyu", context.getString(R.string.app_name))
    }
}
