package com.bikenav.remote

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PairingQrFactoryInstrumentedTest {
    @Test
    fun createsScannableSizedBitmap() {
        val bitmap = PairingQrFactory.qrCode("http://192.168.1.2:8765/#pair=test", 256)
        assertEquals(256, bitmap.width)
        assertEquals(256, bitmap.height)
        assertNotEquals(bitmap.getPixel(0, 0), bitmap.getPixel(128, 128))
    }
}
