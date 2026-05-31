package com.example;

/**
 * Immutable result returned by a completed Task.
 */
public class TaskResult {

    private final int taskId;
    private final String threadName;
    private final long elapsedNanos;
    private final boolean async;

    public TaskResult(int taskId, String threadName, long elapsedNanos, boolean async) {
        this.taskId = taskId;
        this.threadName = threadName;
        this.elapsedNanos = elapsedNanos;
        this.async = async;
    }

    public int getTaskId() {
        return taskId;
    }

    public String getThreadName() {
        return threadName;
    }

    public long getElapsedNanos() {
        return elapsedNanos;
    }

    public boolean isAsync() {
        return async;
    }

    @Override
    public String toString() {
        return String.format("Task[id=%d, thread=%s, elapsed=%.2f ms, async=%b]",
                taskId, threadName, elapsedNanos / 1_000_000.0, async);
    }
}
