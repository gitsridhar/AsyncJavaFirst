package com.example.threaded;

import com.example.Task;
import com.example.TaskResult;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * ============================================================
 * MULTITHREADED APPROACH – Classic Thread-Per-Task model
 * ============================================================
 *
 * HOW IT WORKS
 * ------------
 * Each task is submitted to a fixed-size thread pool. The OS assigns one
 * platform thread per slot. When a task performs I/O (simulated here with
 * Thread.sleep), the OS parks that thread and it consumes memory but does
 * no useful CPU work until the I/O completes.
 *
 * DISADVANTAGES
 * -------------
 * 1. **Thread-per-task overhead** – Each platform thread costs ~0.5–1 MB of
 * stack memory. With thousands of concurrent tasks the JVM OOMs.
 *
 * 2. **Blocking wastes threads** – A thread blocked on I/O holds a slot in
 * the pool even though it is doing nothing. Other ready tasks queue up.
 *
 * 3. **Context-switch tax** – The OS scheduler pays CPU cycles switching
 * between hundreds of parked threads; time that could execute real work.
 *
 * 4. **Pool starvation** – If all pool threads are blocked waiting for slow
 * downstream services, the application stops accepting new work entirely.
 *
 * 5. **Hard to compose** – Chaining dependent tasks requires hand-rolled
 * callbacks or nested Future.get() calls that block again, defeating the
 * purpose of concurrency.
 *
 * 6. **Poor scalability** – Throughput is capped by the number of threads,
 * not by available CPU cores, making vertical scaling expensive.
 *
 * 7. **Error propagation** – Exceptions thrown inside a Runnable are swallowed
 * unless explicitly re-thrown through Future.get(), making debugging hard.
 */
public class ThreadedTaskRunner {

    private final int poolSize;

    public ThreadedTaskRunner(int poolSize) {
        this.poolSize = poolSize;
    }

    /**
     * Runs all tasks using a fixed thread pool and collects results.
     * Blocking: this method returns only after every task has finished.
     *
     * @param tasks list of tasks to execute
     * @return ordered list of results
     */
    public List<TaskResult> runAll(List<Task> tasks) throws InterruptedException, ExecutionException {
        ExecutorService executor = Executors.newFixedThreadPool(poolSize);
        List<Future<TaskResult>> futures = new ArrayList<>(tasks.size());

        // Submit all tasks – threads start blocking on I/O immediately
        for (Task task : tasks) {
            futures.add(executor.submit(task::executeBlocking));
        }

        // Harvest results – each get() will block the calling thread until
        // the task's thread wakes up from its I/O sleep
        List<TaskResult> results = new ArrayList<>(tasks.size());
        for (Future<TaskResult> f : futures) {
            results.add(f.get()); // <-- blocking wait
        }

        executor.shutdown();
        return results;
    }

    /**
     * Convenience overload with sensible defaults: pool size = available CPUs * 2.
     * Note: for I/O-bound work even this heuristic quickly becomes a bottleneck
     * because threads block rather than yielding their slot to other work.
     */
    public static ThreadedTaskRunner withDefaultPool() {
        int cores = Runtime.getRuntime().availableProcessors();
        return new ThreadedTaskRunner(cores * 2);
    }
}
