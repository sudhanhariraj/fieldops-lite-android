package com.harid.fieldopslite.feature.sync.data.push

import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.harid.fieldopslite.feature.sync.domain.usecase.HandlePushSyncSignalUseCase
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Non-exported FCM service receiving silent remote task change wakeups and forwarding
 * owner-verified signals to [HandlePushSyncSignalUseCase] (`FR-003`, `FR-004`).
 */
@AndroidEntryPoint
class FieldOpsMessagingService : FirebaseMessagingService() {
    @Inject
    lateinit var payloadParser: PushSyncPayloadParser

    @Inject
    lateinit var handlePushSyncSignal: HandlePushSyncSignalUseCase

    override fun onMessageReceived(message: RemoteMessage) {
        val signal = payloadParser.parse(message.data) ?: return
        handlePushSyncSignal(signal)
    }
}
