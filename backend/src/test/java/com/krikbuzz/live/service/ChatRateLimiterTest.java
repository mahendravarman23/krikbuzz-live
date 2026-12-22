package com.krikbuzz.live.service;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

class ChatRateLimiterTest {

    private static final class MutableClock extends Clock {
        private Instant instant;

        MutableClock(Instant initial) {
            this.instant = initial;
        }

        void advanceMillis(long millis) {
            this.instant = this.instant.plusMillis(millis);
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }

    @Test
    void allowsFiveAttemptsInTenSecondsRejectsSixthAndExpiresWindow() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-22T00:00:00Z"));
        ChatRateLimiter limiter = new ChatRateLimiter(5, 10_000L, clock);
        UUID userId = UUID.randomUUID();

        for (int i = 0; i < 5; i++) {
            assertThat(limiter.tryAcquire(userId).allowed()).isTrue();
            clock.advanceMillis(1000);
        }

        // At t = 5000ms, 6th attempt must be rejected
        ChatRateLimiter.Decision sixth = limiter.tryAcquire(userId);
        assertThat(sixth.allowed()).isFalse();
        assertThat(sixth.retryAfterSeconds()).isGreaterThanOrEqualTo(1L);

        // Advance past 10s from the first attempt (t = 10001ms)
        clock.advanceMillis(5001);
        assertThat(limiter.tryAcquire(userId).allowed()).isTrue();
    }

    @Test
    void concurrentAttemptsCannotBypassFiveMessageLimit() throws Exception {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-22T00:00:00Z"));
        ChatRateLimiter limiter = new ChatRateLimiter(5, 10_000L, clock);
        UUID userId = UUID.randomUUID();

        int threads = 12;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);

        List<Callable<Boolean>> tasks = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            tasks.add(() -> {
                ready.countDown();
                start.await();
                return limiter.tryAcquire(userId).allowed();
            });
        }

        List<Future<Boolean>> futures = new ArrayList<>();
        for (Callable<Boolean> t : tasks) futures.add(pool.submit(t));
        ready.await();
        start.countDown();

        int allowedCount = 0;
        for (Future<Boolean> f : futures) {
            if (f.get()) allowedCount++;
        }
        pool.shutdown();

        assertThat(allowedCount).isEqualTo(5);
    }
}
