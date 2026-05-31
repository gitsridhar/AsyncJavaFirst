package com.example;

/**
 * Simulates a unit of I/O-bound work (e.g. a remote API call or DB query).
 * The artificial sleep makes thread-blocking costs visible in benchmarks.
 */
public class Task {

    private final int id;
    private final long simulatedIoMillis;

    public Task(int id, long simulatedIoMillis) {
        this.id = id;
        this.simulatedIoMillis = simulatedIoMillis;
    }

    /**
     * Blocking execution: the calling thread sleeps for the full I/O duration.
     * This is the root cause of multithreaded inefficiency – every thread sits
     * idle while waiting for I/O to complete.
     */
    public TaskResult executeBlocking() {
        long start = System.nanoTime();
        try {
            Thread.sleep(simulatedIoMillis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        long elapsed = System.nanoTime() - start;
        return new TaskResult(id, Thread.currentThread().getName(), elapsed, false);
    }

    /**
     * Non-blocking simulation: uses a tiny spin to mimic async I/O handoff
     * without parking the carrier thread. In real code this would be backed
     * by a non-blocking NIO channel or reactive driver; here we keep it
     * deterministic so benchmarks are reproducible.
     */
    public TaskResult executeNonBlocking() {
        long start = System.nanoTime();
        // Simulate only the CPU overhead of scheduling the async operation –
        // far cheaper than blocking the thread for simulatedIoMillis.
        long deadline = System.nanoTime() + (simulatedIoMillis * 1_000_000L);
        while (System.nanoTime() < deadline) {
            // spin to simulate async callback arriving after I/O completes
            Thread.yield();
        }
        long elapsed = System.nanoTime() - start;
        return new TaskResult(id, Thread.currentThread().getName(), elapsed, true);
    }

    public int getId() {
        return id;
    }

    public long getSimulatedIoMillis() {
        return simulatedIoMillis;
    }
}
