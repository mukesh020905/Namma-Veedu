package com.nambaveedu.app

import com.nambaveedu.app.data.sync.OpSyncStatus
import com.nambaveedu.app.data.sync.OfflineSyncQueue
import com.nambaveedu.app.data.sync.PendingSyncOp
import org.junit.Assert.*
import org.junit.Test

class Phase9AnalyticsUnitTests {

    @Test
    fun `offlineSyncQueue deduplicates idempotency keys, detects version conflicts, and caps retries`() {
        val queue = OfflineSyncQueue(maxRetries = 2)
        val op1 = PendingSyncOp(
            entityType = "expense",
            entityId = "e1",
            payloadJson = "{}",
            idempotencyKey = "idem-1",
            baseVersion = 1,
            requiresOnlineConfirmation = true
        )
        assertTrue(queue.enqueue(op1))
        assertFalse(queue.enqueue(op1)) // Duplicate rejected

        // Version conflict
        queue.reconcile(op1.id, serverVersion = 2, succeeded = false)
        assertEquals(OpSyncStatus.CONFLICT, queue.allOps().first().status)

        // Retry cap
        val op2 = PendingSyncOp(
            entityType = "grocery",
            entityId = "g1",
            payloadJson = "{}",
            idempotencyKey = "idem-2",
            baseVersion = 1
        )
        queue.enqueue(op2)
        queue.reconcile(op2.id, serverVersion = 1, succeeded = false)
        assertEquals(OpSyncStatus.PENDING, queue.allOps().last().status)
        queue.reconcile(op2.id, serverVersion = 1, succeeded = false)
        assertEquals(OpSyncStatus.FAILED, queue.allOps().last().status)
    }
}
