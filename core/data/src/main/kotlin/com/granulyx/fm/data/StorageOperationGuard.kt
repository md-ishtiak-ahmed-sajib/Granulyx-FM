package com.granulyx.fm.data

/** Normal operations may overlap; destructive cleanup must run alone. Leases are idempotent. */
class StorageOperationGuard {
    private var operations = 0
    private var cleaning = false
    @Synchronized fun operation(): Lease {
        check(!cleaning) { "Storage cleanup is running. Try again when it finishes." }
        operations++
        return Lease { synchronized(this) { operations-- } }
    }
    @Synchronized fun cleanup(): Lease {
        check(!cleaning && operations == 0) { "Wait for capture, processing, save or export to finish." }
        cleaning = true
        return Lease { synchronized(this) { cleaning = false } }
    }
    class Lease(private val release: () -> Unit) : AutoCloseable {
        private var closed = false
        @Synchronized override fun close() { if(!closed) { closed = true; release() } }
    }
}
