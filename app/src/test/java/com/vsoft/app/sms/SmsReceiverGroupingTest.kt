package com.vsoft.app.sms

import org.junit.Assert.assertEquals
import org.junit.Test

class SmsReceiverGroupingTest {
    @Test fun twoShortMessagesFromSameSenderStaySeparate() {
        val result = groupSmsParts(listOf(
            SmsPartInput("Bank", "first", 100L),
            SmsPartInput("Bank", "second", 100L)
        ))
        assertEquals(2, result.size)
    }

    @Test fun fullFirstSegmentIsJoinedToItsContinuation() {
        val result = groupSmsParts(listOf(
            SmsPartInput("Bank", "A".repeat(67), 100L),
            SmsPartInput("Bank", "tail", 100L)
        ))
        assertEquals(1, result.size)
        assertEquals(71, result.single().body.length)
    }

    @Test fun differentSendersStaySeparate() {
        val result = groupSmsParts(listOf(
            SmsPartInput("Bank A", "first", 100L),
            SmsPartInput("Bank B", "second", 100L)
        ))
        assertEquals(2, result.size)
    }
}
