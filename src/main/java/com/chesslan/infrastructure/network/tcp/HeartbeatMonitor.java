package com.chesslan.infrastructure.network.tcp;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Periodic PING/PONG heartbeat and inactivity timeout monitor (5s PING, 15s timeout).
 */
public final class HeartbeatMonitor {

    public static final long DEFAULT_PING_INTERVAL_MS = 5_000L;
    public static final long DEFAULT_INACTIVITY_TIMEOUT_MS = 15_000L;

    private final long pingIntervalMs;
    private final long inactivityTimeoutMs;
    private final AtomicLong lastActivityAtMs = new AtomicLong(System.currentTimeMillis());
    private final AtomicLong sequence = new AtomicLong(0);
    private final AtomicBoolean stopped = new AtomicBoolean(false);
    private final ScheduledExecutorService scheduler;

    public HeartbeatMonitor() {
        this(DEFAULT_PING_INTERVAL_MS, DEFAULT_INACTIVITY_TIMEOUT_MS);
    }

    public HeartbeatMonitor(long pingIntervalMs, long inactivityTimeoutMs) {
        this.pingIntervalMs = pingIntervalMs;
        this.inactivityTimeoutMs = inactivityTimeoutMs;
        this.scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "chesslan-heartbeat");
            t.setDaemon(true);
            return t;
        });
    }

    public void start(java.util.function.LongConsumer sendPing, Runnable onTimeout) {
        lastActivityAtMs.set(System.currentTimeMillis());
        long checkPeriod = Math.max(200L, Math.min(pingIntervalMs, inactivityTimeoutMs / 3));
        scheduler.scheduleAtFixedRate(new Runnable() {
            private long lastPingSentAt = 0;

            @Override
            public void run() {
                if (stopped.get()) {
                    return;
                }
                long now = System.currentTimeMillis();
                if (now - lastActivityAtMs.get() >= inactivityTimeoutMs) {
                    if (stopped.compareAndSet(false, true)) {
                        scheduler.shutdownNow();
                        onTimeout.run();
                    }
                    return;
                }
                if (now - lastPingSentAt >= pingIntervalMs) {
                    lastPingSentAt = now;
                    sendPing.accept(sequence.incrementAndGet());
                }
            }
        }, checkPeriod, checkPeriod, TimeUnit.MILLISECONDS);
    }

    public void recordActivity() {
        lastActivityAtMs.set(System.currentTimeMillis());
    }

    public void stop() {
        if (stopped.compareAndSet(false, true)) {
            scheduler.shutdownNow();
        }
    }
}
