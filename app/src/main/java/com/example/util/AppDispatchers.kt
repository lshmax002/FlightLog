package com.example.util

import java.util.concurrent.Executor
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Shared coroutine dispatchers and work-partitioning helpers tuned for modern multi-core SoCs.
 *
 * Strictly separates CPU-bound computation ([cpu] = [Dispatchers.Default], thread pool matching
 * CPU core count) from blocking storage/SQLite/audio I/O ([io] = [Dispatchers.IO]), preventing
 * parallel encryption, HKDF derivation, analytics, or PCM synthesis from stalling the main thread
 * or contending on shared locks.
 */
object AppDispatchers {
    val cpu: CoroutineDispatcher = Dispatchers.Default
    val io: CoroutineDispatcher = Dispatchers.IO

    val cpuExecutor: Executor by lazy(LazyThreadSafetyMode.PUBLICATION) { cpu.asExecutor() }
    val ioExecutor: Executor by lazy(LazyThreadSafetyMode.PUBLICATION) { io.asExecutor() }

    /**
     * Dynamic worker concurrency scaled to the host CPU core count (clamped to 2..8 workers).
     */
    val workerParallelism: Int
        get() = Runtime.getRuntime().availableProcessors().coerceIn(2, 8)

    /**
     * Transforms [items] across up to [workerParallelism] contiguous index slices on [dispatcher]
     * when `items.size >= parallelThreshold`, preserving exact input ordering with minimal
     * coroutine dispatch overhead. Falls back to sequential execution on [dispatcher] below threshold.
     */
    suspend fun <T, R> parallelMapChunked(
        items: List<T>,
        parallelThreshold: Int = 8,
        dispatcher: CoroutineDispatcher = cpu,
        transform: (T) -> R
    ): List<R> {
        val size = items.size
        if (size == 0) return emptyList()
        if (size < parallelThreshold) {
            return withContext(dispatcher) {
                ArrayList<R>(size).apply {
                    for (i in 0 until size) {
                        add(transform(items[i]))
                    }
                }
            }
        }
        val workers = minOf(workerParallelism, size / 2).coerceAtLeast(2)
        val chunkSize = (size + workers - 1) / workers
        return withContext(dispatcher) {
            coroutineScope {
                val jobs = ArrayList<Deferred<List<R>>>(workers)
                var start = 0
                while (start < size) {
                    val end = minOf(start + chunkSize, size)
                    val s = start
                    val e = end
                    jobs.add(
                        async(dispatcher) {
                            ArrayList<R>(e - s).apply {
                                for (idx in s until e) {
                                    add(transform(items[idx]))
                                }
                            }
                        }
                    )
                    start = end
                }
                val parts = jobs.awaitAll()
                ArrayList<R>(size).apply {
                    for (part in parts) {
                        addAll(part)
                    }
                }
            }
        }
    }

    /**
     * Partitions [items] across up to [workerParallelism] CPU workers when `items.size >= parallelThreshold`,
     * accumulating a lock-free partial result [A] per worker slice and combining all partials in slice order.
     * Falls back to a single direct pass with zero coroutine fan-out overhead below [parallelThreshold].
     */
    suspend fun <T, A, R> parallelAggregateChunked(
        items: List<T>,
        parallelThreshold: Int = 64,
        dispatcher: CoroutineDispatcher = cpu,
        mapSlice: (items: List<T>, startInclusive: Int, endExclusive: Int) -> A,
        combine: (List<A>) -> R
    ): R {
        val size = items.size
        if (size < parallelThreshold) {
            return withContext(dispatcher) {
                combine(listOf(mapSlice(items, 0, size)))
            }
        }
        val workers = minOf(workerParallelism, size / 8).coerceAtLeast(2)
        val chunkSize = (size + workers - 1) / workers
        return withContext(dispatcher) {
            coroutineScope {
                val jobs = ArrayList<Deferred<A>>(workers)
                var start = 0
                while (start < size) {
                    val end = minOf(start + chunkSize, size)
                    val s = start
                    val e = end
                    jobs.add(
                        async(dispatcher) {
                            mapSlice(items, s, e)
                        }
                    )
                    start = end
                }
                combine(jobs.awaitAll())
            }
        }
    }

    /**
     * Runs independent CPU-bound [tasks] concurrently across the multi-core [dispatcher] pool
     * and suspends until all tasks finish.
     */
    suspend fun runAllParallel(
        dispatcher: CoroutineDispatcher = cpu,
        vararg tasks: () -> Unit
    ) {
        if (tasks.isEmpty()) return
        withContext(dispatcher) {
            coroutineScope {
                for (task in tasks) {
                    launch(dispatcher) { task() }
                }
            }
        }
    }
}
