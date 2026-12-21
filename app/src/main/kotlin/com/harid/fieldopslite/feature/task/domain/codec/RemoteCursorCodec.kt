package com.harid.fieldopslite.feature.task.domain.codec

import com.harid.fieldopslite.core.common.AppOutcome
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskCursor
import com.harid.fieldopslite.feature.task.domain.model.RemoteTaskError
import java.time.Duration
import java.time.Instant
import java.util.Base64
import javax.inject.Inject

/** Decoded composite change-feed cursor `(serverUpdatedAt, taskId)` (`FR-013`). */
data class DecodedRemoteCursor(
    val serverUpdatedAt: Instant,
    val taskId: String,
)

/**
 * Pure Kotlin codec for deterministic `(serverUpdatedAt, taskId)` cursors and optional
 * retention-horizon staleness evaluation (`FR-012`, `FR-013`).
 */
class RemoteCursorCodec
@Inject
constructor() {
    fun encode(serverUpdatedAt: Instant, taskId: String): RemoteTaskCursor {
        val encodedId = Base64.getUrlEncoder().withoutPadding()
            .encodeToString(taskId.toByteArray(Charsets.UTF_8))
        return RemoteTaskCursor("$PREFIX:${serverUpdatedAt.epochSecond}:${serverUpdatedAt.nano}:$encodedId")
    }

    fun decode(cursor: RemoteTaskCursor): AppOutcome<DecodedRemoteCursor, RemoteTaskError> {
        val parts = cursor.value.split(':')
        if (parts.size != 4 || parts[0] != PREFIX) {
            return AppOutcome.Failure(RemoteTaskError.InvalidCursor)
        }
        val seconds = parts[1].toLongOrNull()
            ?: return AppOutcome.Failure(RemoteTaskError.InvalidCursor)
        val nanos = parts[2].toIntOrNull()
            ?: return AppOutcome.Failure(RemoteTaskError.InvalidCursor)
        if (nanos !in 0..MAX_NANOS || parts[3].isEmpty()) {
            return AppOutcome.Failure(RemoteTaskError.InvalidCursor)
        }
        val taskId = try {
            String(Base64.getUrlDecoder().decode(parts[3]), Charsets.UTF_8)
        } catch (_: IllegalArgumentException) {
            return AppOutcome.Failure(RemoteTaskError.InvalidCursor)
        }
        if (taskId.isBlank() || '/' in taskId || taskId == "." || taskId == ".." || taskId.any { it.isISOControl() }) {
            return AppOutcome.Failure(RemoteTaskError.InvalidCursor)
        }
        return try {
            AppOutcome.Success(
                DecodedRemoteCursor(
                    serverUpdatedAt = Instant.ofEpochSecond(seconds, nanos.toLong()),
                    taskId = taskId,
                ),
            )
        } catch (_: RuntimeException) {
            AppOutcome.Failure(RemoteTaskError.InvalidCursor)
        }
    }

    /**
     * Evaluates whether a decoded delta cursor has fallen behind an optional [retentionHorizonDays].
     * When [retentionHorizonDays] is `null` (default permanent tombstone retention), returns `false`.
     */
    fun isStale(
        decoded: DecodedRemoteCursor,
        now: Instant,
        retentionHorizonDays: Int?,
    ): Boolean {
        if (retentionHorizonDays == null) return false
        val cutoff = now.minus(Duration.ofDays(retentionHorizonDays.toLong()))
        return decoded.serverUpdatedAt.isBefore(cutoff)
    }

    companion object {
        private const val PREFIX = "v1"
        private const val MAX_NANOS = 999_999_999
    }
}
