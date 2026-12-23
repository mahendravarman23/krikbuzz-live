package com.krikbuzz.live.ai;

import com.krikbuzz.live.config.CommentaryProperties;
import com.krikbuzz.live.entity.CommentaryStatus;
import com.krikbuzz.live.repository.BallRepository;
import com.krikbuzz.live.simulator.BallCommittedEvent;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Bounded asynchronous worker that processes committed deliveries in small batches
 * without blocking the cricket simulator or WebSocket ball broadcasts.
 */
@Component
public class CommentaryWorker {

    private static final Logger log = LoggerFactory.getLogger(CommentaryWorker.class);

    private final CommentaryService commentaryService;
    private final BallRepository ballRepository;
    private final GeminiClient geminiClient;
    private final CommentaryProperties properties;
    private final ExecutorService workerExecutor;
    private final Semaphore concurrencySemaphore;

    private final AtomicInteger recentCommittedCount = new AtomicInteger(0);
    private final AtomicLong lastFlushEpochMs = new AtomicLong(System.currentTimeMillis());
    private final AtomicLong completedCount = new AtomicLong(0);
    private final AtomicLong failedOrRetriedCount = new AtomicLong(0);
    private final AtomicLong totalBatches = new AtomicLong(0);
    private final AtomicLong lastBatchLatencyMs = new AtomicLong(0);

    public CommentaryWorker(
            CommentaryService commentaryService,
            BallRepository ballRepository,
            GeminiClient geminiClient,
            CommentaryProperties properties
    ) {
        this.commentaryService = commentaryService;
        this.ballRepository = ballRepository;
        this.geminiClient = geminiClient;
        this.properties = properties;
        int threads = properties.effectiveMaxConcurrentRequests();
        this.workerExecutor = Executors.newFixedThreadPool(threads);
        this.concurrencySemaphore = new Semaphore(threads);
    }

    @PreDestroy
    public void shutdown() {
        workerExecutor.shutdownNow();
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onBallCommitted(BallCommittedEvent event) {
        if (!properties.enabled() || !geminiClient.isConfigured()) {
            return;
        }
        int pending = recentCommittedCount.incrementAndGet();
        if (pending >= properties.effectiveBatchSize()) {
            recentCommittedCount.set(0);
            submitBatchAsync(properties.effectiveBatchSize());
        }
    }

    @Scheduled(fixedDelayString = "${app.ai.commentary.poll-interval-ms:5000}")
    public void scheduledSweep() {
        if (!properties.enabled() || !geminiClient.isConfigured()) {
            return;
        }
        long now = System.currentTimeMillis();
        long elapsed = now - lastFlushEpochMs.get();
        int recent = recentCommittedCount.get();
        if (recent > 0 && elapsed >= properties.effectiveMaxWaitMs()) {
            recentCommittedCount.set(0);
            submitBatchAsync(properties.effectiveBatchSize());
            return;
        }

        // Controlled recovery/backfill of pending balls across restarts
        long pendingBacklog = ballRepository.countByCommentaryStatus(CommentaryStatus.PENDING);
        if (pendingBacklog > 0 && elapsed >= properties.effectiveMaxWaitMs()) {
            int limit = Math.min(properties.effectiveBatchSize(), properties.effectiveBackfillLimit());
            submitBatchAsync(limit);
        }
    }

    public void submitBatchAsync(int batchSize) {
        if (!concurrencySemaphore.tryAcquire()) {
            return;
        }
        workerExecutor.execute(() -> {
            try {
                processSingleBatch(batchSize);
            } finally {
                concurrencySemaphore.release();
            }
        });
    }

    public void processSingleBatch(int batchSize) {
        long startNs = System.nanoTime();
        lastFlushEpochMs.set(System.currentTimeMillis());
        CommentaryService.ClaimedBatch claimed = commentaryService.claimNextPendingBatch(batchSize);
        if (claimed.inputs().isEmpty()) {
            return;
        }

        Map<Long, String> validBySeq = Map.of();
        try {
            validBySeq = commentaryService.generateValidatedBatch(claimed.inputs(), claimed.knownPlayerNames());
        } catch (Exception ex) {
            log.warn("AI commentary batch failed ({}): {}", ex.getClass().getSimpleName(), ex.getMessage());
        }

        CommentaryService.PersistSummary summary = commentaryService.persistBatchOutcomes(claimed.inputs(), validBySeq);
        totalBatches.incrementAndGet();
        completedCount.addAndGet(summary.completed());
        failedOrRetriedCount.addAndGet(summary.failedOrRetried());
        lastBatchLatencyMs.set((System.nanoTime() - startNs) / 1_000_000L);
    }

    public CommentaryMetrics getMetrics() {
        return new CommentaryMetrics(
                completedCount.get(),
                failedOrRetriedCount.get(),
                totalBatches.get(),
                ballRepository.countByCommentaryStatus(CommentaryStatus.PENDING),
                lastBatchLatencyMs.get()
        );
    }

    public record CommentaryMetrics(
            long completedCount,
            long failedOrRetriedCount,
            long totalBatches,
            long pendingBacklog,
            long lastBatchLatencyMs
    ) {
    }
}
