package com.gtnewhorizon.gtnhlib.util;

import java.util.Queue;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.FutureTask;

import net.minecraft.server.MinecraftServer;

import org.apache.commons.lang3.Validate;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import com.google.common.collect.Queues;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.common.util.concurrent.ListenableFutureTask;

@SuppressWarnings("UnstableApiUsage")
public class ServerThreadUtil {

    @NotNull
    private static final Logger logger = LogManager.getLogger();

    @NotNull
    private static final Queue<FutureTask<?>> futureTaskQueue = Queues.newArrayDeque();

    // Written by setup() on the server thread startup path, read from arbitrary threads by callFromMainThread():
    // without volatile, other threads could observe the stale nulls forever and reject every call.
    @Nullable
    private static volatile MinecraftServer server;

    @Nullable
    private static volatile Thread serverThread;

    @ApiStatus.Internal
    public static void runJobs() {
        // Only the poll is synchronized. Holding the queue monitor while tasks run would block every
        // callFromMainThread() from other threads for the whole drain, and deadlock against a task that waits
        // for another thread which is itself trying to enqueue.
        FutureTask<?> task;
        while (true) {
            synchronized (futureTaskQueue) {
                task = futureTaskQueue.poll();
            }
            if (task == null) return;
            try {
                task.run();
                task.get(); // result is ignored
            } catch (ExecutionException | InterruptedException e) {
                logger.error("Error executing task", e);
            }
        }
    }

    @ApiStatus.Internal
    public static void setup(MinecraftServer server, Thread serverThread) {
        ServerThreadUtil.server = server;
        ServerThreadUtil.serverThread = serverThread;
    }

    @ApiStatus.Internal
    public static void clear() {
        // The queue is only ever touched under its own monitor elsewhere; clearing it bare raced with producers.
        synchronized (futureTaskQueue) {
            futureTaskQueue.clear();
        }
        ServerThreadUtil.server = null;
        ServerThreadUtil.serverThread = null;
    }

    /**
     * @return {@code true} if current thread is server thread. {@code false} if either current thread is not server
     *         thread or the server thread has not been captured yet.
     */
    public static boolean isCallingFromMinecraftThread() {
        return Thread.currentThread() == serverThread;
    }

    /**
     * Run a {@link Callable} in server thread.
     * <p>
     * If the current thread is server thread, it will be invoked immediately. Otherwise, it will be invoked in the next
     * server loop.
     *
     * @throws IllegalStateException if the server is {@code null} or the server is stopped.
     */
    public static <V> ListenableFuture<V> callFromMainThread(Callable<V> callable) {
        Validate.notNull(callable);

        if (server == null || server.isServerStopped()) {
            throw new IllegalStateException("Server is not set or not running");
        }

        if (!isCallingFromMinecraftThread()) {
            ListenableFutureTask<V> listenableFutureTask = ListenableFutureTask.create(callable);

            synchronized (futureTaskQueue) {
                futureTaskQueue.add(listenableFutureTask);
                return listenableFutureTask;
            }
        } else {
            try {
                return Futures.immediateFuture(callable.call());
            } catch (Exception e) {
                return Futures.immediateFailedCheckedFuture(e);
            }
        }
    }

    /**
     * Run a {@link Runnable} in server thread.
     * <p>
     * If the current thread is server thread, it will be invoked immediately. Otherwise, it will be invoked in the next
     * server loop.
     *
     * @throws IllegalStateException if the server is {@code null} or the server is stopped.
     */
    public static ListenableFuture<Object> addScheduledTask(Runnable runnableToSchedule) {
        Validate.notNull(runnableToSchedule);
        return callFromMainThread(Executors.callable(runnableToSchedule));
    }

}
