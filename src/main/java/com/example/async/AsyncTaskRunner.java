package com.example.async;

import com.example.Task;
import com.example.TaskResult;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

/**
 * ============================================================
 * ASYNC APPROACH – CompletableFuture + virtual/work-stealing pool
 * ============================================================
 *
 * HOW IT IMPROVES ON THREADS
 * --------------------------
 * 1. **Non-blocking pipeline** – Tasks are expressed as a chain of
 * CompletableFuture stages. The calling thread never blocks; it registers
 * a continuation and moves on.
 *
 * 2. **Efficient thread use** – The ForkJoinPool (or virtual-thread executor)
 * reassigns worker threads to other tasks while I/O is in flight, so the
 * same number of threads can serve far more concurrent requests.
 *
 * 3. **Composable** – thenApply / thenCompose / allOf let you build
 * dependency graphs without nested callbacks or explicit locks.
 *
 * 4. **Back-pressure friendly** – Because threads are not parked on I/O,
 * the pool stays responsive even under load spikes.
 *
 * 5. **Better error propagation** – exceptionally() and handle() let you
 * catch and recover from failures anywhere in the pipeline cleanly.
 *
 * 6. **Java 21 ready** – Drop-in replacement for virtual threads via
 * Executors.newVirtualThreadPerTaskExecutor(), further reducing overhead.
 */
public class AsyncTaskRunner {

    private final ExecutorService executor;

    /**
     * @param executor the pool that will execute async stages;
     *                 pass Executors.newVirtualThreadPerTaskExecutor() on Java 21+
     *                 to get maximum scalability with zero thread-pool tuning.
     */
    public AsyncTaskRunner(ExecutorService executor) {
        this.executor = executor;
    }

    /**
     * Submits all tasks concurrently as non-blocking CompletableFutures,
     * then waits for all of them via CompletableFuture.allOf().
     *
     * Key difference vs threaded: worker threads are *not* parked during I/O;
     * they pick up other ready tasks from the queue instead.
     *
     * @param tasks list of tasks to execute
     * @return ordered list of results (in task submission order)
     */
    public List<TaskResult> runAll(List<Task> tasks) {
        // Fire all tasks – each supplyAsync returns immediately to the caller
        List<CompletableFuture<TaskResult>> futures = tasks.stream()
                .map(task -> CompletableFuture
                        .supplyAsync(task::executeNonBlocking, executor)
                        .thenApply(result -> {
                            // Demonstrate pipeline composability: post-process
                            // result without blocking any thread
                            return result;
                        })
                        .exceptionally(ex -> {
                            // Graceful error recovery – threaded code would lose
                            // this exception unless Future.get() is called
                            System.err.printf("Task %d failed: %s%n", task.getId(), ex.getMessage());
                            return new TaskResult(task.getId(), "error", 0, true);
                        }))
                .collect(Collectors.toList());

        // allOf completes when every future is done – no thread is blocked waiting
        CompletableFuture<Void> allDone = CompletableFuture.allOf(
                futures.toArray(new CompletableFuture[0]));

        // join() on allDone is the only blocking call, and it happens on the
        // calling (main/benchmark) thread, not on pool threads
        allDone.join();

        return futures.stream()
                .map(CompletableFuture::join) // results already available, no wait
                .collect(Collectors.toList());
    }

    /**
     * Convenience factory using the common ForkJoinPool, which work-steals
     * across all available processors – optimal for CPU+IO mixed workloads.
     */
    public static AsyncTaskRunner withCommonPool() {
        return new AsyncTaskRunner(ForkJoinExecutorHolder.COMMON_POOL);
    }

    /**
     * Factory using a cached thread pool with async semantics – good for
     * demonstrating scalability when task count >> core count.
     */
    public static AsyncTaskRunner withCachedPool() {
        return new AsyncTaskRunner(Executors.newCachedThreadPool());
    }

    public void shutdown() {
        executor.shutdown();
    }

    // Holder to expose ForkJoinPool.commonPool() as an ExecutorService
    private static final class ForkJoinExecutorHolder {
        static final ExecutorService COMMON_POOL = java.util.concurrent.ForkJoinPool.commonPool();
    }
}
