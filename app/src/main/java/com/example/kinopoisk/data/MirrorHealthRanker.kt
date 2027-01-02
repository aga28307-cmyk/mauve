package com.example.kinopoisk.data

/**
 * Adaptive Mirror Ranker (#8) using EWMA latency + recent-failure decay
 * so the fastest healthy mirror rises to the top and 1-tap switching always picks the next best source.
 */
class MirrorHealthRanker {
    private val stats = linkedMapOf<PlayerMirror, MirrorHealthSnapshot>().apply {
        PlayerMirror.entries.forEach { put(it, MirrorHealthSnapshot(mirror = it)) }
    }

    @Synchronized
    fun recordSuccess(mirror: PlayerMirror, latencyMs: Long): Map<PlayerMirror, MirrorHealthSnapshot> {
        val clamped = latencyMs.coerceIn(15L, 25_000L)
        val cur = stats[mirror] ?: MirrorHealthSnapshot(mirror = mirror)
        val newEwma = if (cur.ewmaLatencyMs <= 0L) {
            clamped
        } else {
            ((cur.ewmaLatencyMs * 0.65) + (clamped * 0.35)).toLong()
        }
        stats[mirror] = cur.copy(
            ewmaLatencyMs = newEwma,
            successCount = cur.successCount + 1
        )
        return snapshotMap()
    }

    @Synchronized
    fun recordFailure(
        mirror: PlayerMirror,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Map<PlayerMirror, MirrorHealthSnapshot> {
        val cur = stats[mirror] ?: MirrorHealthSnapshot(mirror = mirror)
        stats[mirror] = cur.copy(
            failureCount = cur.failureCount + 1,
            lastFailureEpochMs = nowEpochMs
        )
        return snapshotMap()
    }

    @Synchronized
    fun rankedMirrors(nowEpochMs: Long = System.currentTimeMillis()): List<PlayerMirror> {
        return PlayerMirror.entries.sortedByDescending { score(stats[it] ?: MirrorHealthSnapshot(it), nowEpochMs) }
    }

    @Synchronized
    fun nextBestMirror(current: PlayerMirror, nowEpochMs: Long = System.currentTimeMillis()): PlayerMirror {
        val ranked = rankedMirrors(nowEpochMs)
        return ranked.firstOrNull { it != current } ?: current
    }

    @Synchronized
    fun snapshotMap(): Map<PlayerMirror, MirrorHealthSnapshot> = stats.toMap()

    private fun score(snap: MirrorHealthSnapshot, nowEpochMs: Long): Double {
        var score = 100.0
        if (snap.ewmaLatencyMs > 0L) {
            score -= (snap.ewmaLatencyMs.toDouble() / 120.0).coerceAtMost(45.0)
        }
        val total = snap.successCount + snap.failureCount
        if (total > 0) {
            val successRate = snap.successCount.toDouble() / total.toDouble()
            score += (successRate - 0.5) * 40.0
        }
        if (snap.lastFailureEpochMs > 0L && (nowEpochMs - snap.lastFailureEpochMs) < 120_000L) {
            score -= 35.0
        }
        return score
    }
}
