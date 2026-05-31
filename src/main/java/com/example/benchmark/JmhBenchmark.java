package com.example.benchmark;

import com.example.Task;
import com.example.TaskResult;
import com.example.async.AsyncTaskRunner;
import com.example.threaded.ThreadedTaskRunner;
import org.openjdk.jmh.annotations.*;
import org.openjdk.jmh.infra.Blackhole;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * ============================================================
 * JMH MICRO-BENCHMARK – Statistically rigorous comparison
 * ============================================================
 *
 * JMH (Java Microbenchmark Harness) handles:
 * - JVM warm-up iterations so JIT compilation is stable
 * - Dead-code elimination prevention (Blackhole)
 * - Forked JVM processes to eliminate cross-benchmark interference
 * - Statistical aggregation (avg, min, max, stdev)
 *
 * Run via: java -cp target/benchmarks.jar org.openjdk.jmh.Main
 * Or the Main class below which runs a quick embedded version.
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MILLISECONDS)
@State(Scope.Benchmark)
@Warmup(iterations = 3, time = 1, timeUnit = TimeUnit.SECONDS)
@Measurement(iterations = 5, time = 2, timeUnit = TimeUnit.SECONDS)
@Fork(1)
public class JmhBenchmark {

    @Param({ "4", "16", "32" })
    private int taskCount;

    // Pool size intentionally small to highlight blocking bottleneck
    private static final int POOL_SIZE = 4;

    // Short latency keeps benchmark run time reasonable
    private static final long IO_MS = 10;

    private List<Task> tasks;

    @Setup(Level.Invocation)
    public void setUp() {
        tasks = new ArrayList<>(taskCount);
        for (int i = 0; i < taskCount; i++) {
            tasks.add(new Task(i, IO_MS));
        }
    }

    /**
     * Baseline: fixed thread pool where threads block on I/O.
     * Expected degradation: time ≈ ceil(taskCount / POOL_SIZE) * IO_MS.
     */
    @Benchmark
    public void threaded_fixedPool(Blackhole bh) throws InterruptedException, ExecutionException {
        ThreadedTaskRunner runner = new ThreadedTaskRunner(POOL_SIZE);
        List<TaskResult> results = runner.runAll(tasks);
        bh.consume(results);
    }

    /**
     * Enhanced: async pipeline with a cached (unbounded) pool.
     * Threads are not parked; all tasks proceed concurrently.
     * Expected time: ~IO_MS regardless of taskCount.
     */
    @Benchmark
    public void async_cachedPool(Blackhole bh) {
        AsyncTaskRunner runner = new AsyncTaskRunner(Executors.newCachedThreadPool());
        List<TaskResult> results = runner.runAll(tasks);
        runner.shutdown();
        bh.consume(results);
    }

    /**
     * Variant: async with ForkJoin common pool – demonstrates that even a
     * bounded pool wins when it does not block.
     */
    @Benchmark
    public void async_forkJoinPool(Blackhole bh) {
        AsyncTaskRunner runner = AsyncTaskRunner.withCommonPool();
        List<TaskResult> results = runner.runAll(tasks);
        bh.consume(results);
    }
}
