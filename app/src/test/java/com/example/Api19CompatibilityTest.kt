package com.example

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [19])
class Api19CompatibilityTest {
    @Test
    fun `API 19 disables backup for credentials and private databases`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val applicationInfo = context.packageManager.getApplicationInfo(context.packageName, 0)

        assertEquals(19, Build.VERSION.SDK_INT)
        assertEquals(
            "Sensitive application data must not be included in an API 19 adb backup",
            0,
            applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP
        )
    }
}
