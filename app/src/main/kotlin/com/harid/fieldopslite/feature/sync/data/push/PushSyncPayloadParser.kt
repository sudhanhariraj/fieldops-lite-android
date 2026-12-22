package com.harid.fieldopslite.feature.sync.data.push

import com.harid.fieldopslite.feature.sync.domain.model.PushSyncSignal
import javax.inject.Inject

/** Extracts validated silent sync signals from incoming FCM data message maps (`FR-003`). */
class PushSyncPayloadParser
@Inject
constructor() {
    fun parse(data: Map<String, String>): PushSyncSignal? {
        val type = data[KEY_TYPE]?.trim()
        if (type != EXPECTED_TYPE) return null

        val ownerId = data[KEY_OWNER_ID]?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val reason = data[KEY_REASON]?.trim()?.takeIf { it.isNotEmpty() }
        return PushSyncSignal(
            targetAccountId = ownerId,
            reason = reason,
        )
    }

    private companion object {
        const val KEY_TYPE = "type"
        const val EXPECTED_TYPE = "sync_tasks"
        const val KEY_OWNER_ID = "ownerId"
        const val KEY_REASON = "reason"
    }
}
