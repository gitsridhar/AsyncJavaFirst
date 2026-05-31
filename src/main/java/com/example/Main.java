package com.example;

import com.example.benchmark.ManualBenchmark;
import com.example.async.AsyncTaskRunner;
import com.example.threaded.ThreadedTaskRunner;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;

/**
 * Entry point for the AsyncJavaFirst demonstration.
 *
 * Modes
 * -----
 * (no args) – runs the manual wall-clock benchmark across multiple task tiers
 * demo – runs a short functional demo showing both approaches on 8 tasks
 * jmh – launches JMH via its programmatic runner (requires fat jar)
 */
public class Main {

    public static void main(String[] args) throws Exception {
        String mode = args.length > 0 ? args[0].toLowerCase() : "benchmark";

        switch (mode) {
            case "demo":
                runDemo();
                break;
            case "jmh":
                runJmh();
                break;
            default:
                runBenchmark();
        }
    }

    // -----------------------------------------------------------------------
    // Functional demo – shows both approaches processing 8 tasks
    // -----------------------------------------------------------------------

    private static void runDemo() throws Exception {
        int taskCount = 8;
        long ioMs = 100;
        int poolSize = 4;

        System.out.println("=================================================");
        System.out.println("  DEMO: " + taskCount + " tasks, " + ioMs + " ms I/O latency each");
        System.out.println("  Thread pool size: " + poolSize);
        System.out.println("=================================================");

        List<Task> tasks = new ArrayList<>();
        for (int i = 0; i < taskCount; i++) {
            tasks.add(new Task(i, ioMs));
        }

        // --- Threaded ---
        System.out.println("\n[THREADED] Starting " + taskCount + " blocking tasks...");
        long tStart = System.nanoTime();
        ThreadedTaskRunner threaded = new ThreadedTaskRunner(poolSize);
        List<TaskResult> tResults = threaded.runAll(tasks);
        long tElapsed = (System.nanoTime() - tStart) / 1_000_000;
        tResults.forEach(r -> System.out.println("  " + r));
        System.out.printf("%n  --> Total wall-clock: %d ms%n", tElapsed);

        // --- Async ---
        System.out.println("\n[ASYNC]    Starting " + taskCount + " non-blocking tasks...");
        long aStart = System.nanoTime();
        AsyncTaskRunner async = new AsyncTaskRunner(Executors.newCachedThreadPool());
        List<TaskResult> aResults = async.runAll(tasks);
        long aElapsed = (System.nanoTime() - aStart) / 1_000_000;
        aResults.forEach(r -> System.out.println("  " + r));
        System.out.printf("%n  --> Total wall-clock: %d ms%n", aElapsed);
        async.shutdown();

        // Summary
        System.out.println("\n=================================================");
        System.out.printf("  Speedup: %.2fx  (%d ms → %d ms)%n",
                (double) tElapsed / aElapsed, tElapsed, aElapsed);
        System.out.println("=================================================");
        explainDisadvantages(poolSize, taskCount, ioMs);
    }

    // -----------------------------------------------------------------------
    // Wall-clock benchmark across multiple task-count tiers
    // -----------------------------------------------------------------------

    private static void runBenchmark() throws Exception {
        new ManualBenchmark().run();
    }

    // -----------------------------------------------------------------------
    // JMH programmatic runner (produces statistically rigorous output)
    // -----------------------------------------------------------------------

    private static void runJmh() throws Exception {
        org.openjdk.jmh.runner.Runner runner = new org.openjdk.jmh.runner.Runner(
                new org.openjdk.jmh.runner.options.OptionsBuilder()
                        .include(com.example.benchmark.JmhBenchmark.class.getSimpleName())
                        .forks(1)
                        .warmupIterations(3)
                        .measurementIterations(5)
                        .build());
        runner.run();
    }

    // -----------------------------------------------------------------------
    // Inline explanation of threading disadvantages
    // -----------------------------------------------------------------------

    private static void explainDisadvantages(int poolSize, int taskCount, long ioMs) {
        System.out.println();
        System.out.println("MULTITHREADING DISADVANTAGES (observed in this run)");
        System.out.println("-----------------------------------------------------");
        System.out.printf(
                "1. BLOCKING WASTE    – Each of the %d pool threads slept for %d ms doing nothing.%n",
                poolSize, ioMs);
        System.out.printf(
                "2. QUEUE BUILD-UP    – %d tasks needed %d waves to drain a pool of %d.%n",
                taskCount, (int) Math.ceil((double) taskCount / poolSize), poolSize);
        System.out.println(
                "3. MEMORY OVERHEAD   – Each blocked thread holds ~0.5 MB of stack.");
        System.out.printf(
                "                       %d threads = ~%.1f MB reserved, mostly idle.%n",
                poolSize, poolSize * 0.5);
        System.out.println(
                "4. CONTEXT SWITCHES  – OS scheduler cycles through parked threads.");
        System.out.println(
                "5. POOL STARVATION   – All threads blocked = no capacity for new work.");
        System.out.println(
                "6. COMPOSITION PAIN  – Chaining tasks requires nested Future.get() calls");
        System.out.println(
                "                       that re-introduce blocking.");
        System.out.println();
        System.out.println("ASYNC SOLUTION");
        System.out.println("--------------");
        System.out.println("CompletableFuture.supplyAsync() registers a non-blocking stage;");
        System.out.println("the worker thread returns to the pool immediately after I/O is");
        System.out.println("scheduled.  CompletableFuture.allOf() coalesces all results");
        System.out.println("without parking a single thread.");
    }
}
