package com.harid.fieldopslite.feature.sync.domain.comparison

import com.harid.fieldopslite.feature.sync.domain.model.ConflictDeletionPosture
import com.harid.fieldopslite.feature.sync.domain.model.ConflictDiff
import com.harid.fieldopslite.feature.sync.domain.model.ConflictField
import com.harid.fieldopslite.feature.sync.domain.model.ConflictSnapshot
import javax.inject.Inject

/**
 * Pure-Kotlin comparator evaluating all five editable fields (`title`, `description`, `priority`,
 * `status`, `dueDate`) plus deletion state (`deletedAt != null`) without silent auto-merging (`FR-001`).
 */
class ConflictDiffCalculator
@Inject
constructor() {
    fun calculate(snapshot: ConflictSnapshot): ConflictDiff {
        val local = snapshot.localTask
        val remote = snapshot.remoteRecord.task

        val localDeleted = local.deletedAt != null
        val remoteDeleted = remote.deletedAt != null
        val posture = when {
            !localDeleted && !remoteDeleted -> ConflictDeletionPosture.ACTIVE_BOTH
            !localDeleted && remoteDeleted -> ConflictDeletionPosture.REMOTE_DELETED
            localDeleted && !remoteDeleted -> ConflictDeletionPosture.LOCAL_DELETED
            else -> ConflictDeletionPosture.BOTH_DELETED
        }

        val differing = buildSet {
            if (localDeleted != remoteDeleted) add(ConflictField.DELETION_STATE)
            if (local.title != remote.title) add(ConflictField.TITLE)
            if (local.description != remote.description) add(ConflictField.DESCRIPTION)
            if (local.priority != remote.priority) add(ConflictField.PRIORITY)
            if (local.status != remote.status) add(ConflictField.STATUS)
            if (local.dueDate != remote.dueDate) add(ConflictField.DUE_DATE)
        }

        return ConflictDiff(
            posture = posture,
            differingFields = differing,
        )
    }
}
