package com.shravsun.phonecontrol

import org.junit.Test
import org.junit.Assert.*

class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun constants_notEmpty() {
        assertTrue(Constants.NOTIFICATION_CHANNEL_ID.isNotEmpty())
        assertTrue(Constants.CMD_TAP.isNotEmpty())
        assertTrue(Constants.CMD_SWIPE.isNotEmpty())
    }
}
