package com.example

import android.test.AndroidTestCase

class ExampleInstrumentedTest : AndroidTestCase() {
    fun testUseAppContext() {
        assertEquals(BuildConfig.APPLICATION_ID, context.packageName)
    }
}
