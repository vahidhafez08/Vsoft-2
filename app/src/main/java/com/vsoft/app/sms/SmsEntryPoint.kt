package com.vsoft.app.sms

import com.vsoft.app.data.repository.SmsInboxRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Lets the manifest-registered receiver reach the Hilt graph. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface SmsEntryPoint {
    fun smsInboxRepository(): SmsInboxRepository
}
