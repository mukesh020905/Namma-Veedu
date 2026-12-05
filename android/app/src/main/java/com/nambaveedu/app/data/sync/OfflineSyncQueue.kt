package com.nambaveedu.app.data.sync

import java.util.UUID

enum class OpSyncStatus {
    PENDING,
    SYNCING,
    SYNCED,
    CONFLICT,
    FAILED
}

data class PendingSyncOp(
    val id: String = UUID.randomUUID().toString(),
    val entityType: String,
    val entityId: String,
    val payloadJson: String,
    val idempotencyKey: String,
    val baseVersion: Int,
    val requiresOnlineConfirmation: Boolean = false,
    val retryCount: Int = 0,
    val status: OpSyncStatus = OpSyncStatus.PENDING
)

class OfflineSyncQueue(private val maxRetries: Int = 3) {
    private val ops = mutableListOf<PendingSyncOp>()

    fun enqueue(op: PendingSyncOp): Boolean {
        if (ops.any { it.idempotencyKey == op.idempotencyKey }) {
            return false // Deduplicate by idempotency key
        }
        ops.add(op)
        return true
    }

    fun pendingOps(): List<PendingSyncOp> = ops.filter { it.status == OpSyncStatus.PENDING }

    fun reconcile(opId: String, serverVersion: Int?, succeeded: Boolean) {
        val idx = ops.indexOfFirst { it.id == opId }
        if (idx < 0) return
        val cur = ops[idx]
        if (serverVersion != null && serverVersion != cur.baseVersion) {
            ops[idx] = cur.copy(status = OpSyncStatus.CONFLICT)
            return
        }
        if (succeeded) {
            ops[idx] = cur.copy(status = OpSyncStatus.SYNCED)
        } else {
            val nextRetry = cur.retryCount + 1
            ops[idx] = cur.copy(
                retryCount = nextRetry,
                status = if (nextRetry >= maxRetries) OpSyncStatus.FAILED else OpSyncStatus.PENDING
            )
        }
    }

    fun allOps(): List<PendingSyncOp> = ops.toList()
}
