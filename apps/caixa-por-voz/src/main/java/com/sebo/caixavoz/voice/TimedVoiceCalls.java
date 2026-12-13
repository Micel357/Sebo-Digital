package com.sebo.caixavoz.voice;

import jakarta.annotation.PreDestroy;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class TimedVoiceCalls {
    private final int timeoutSeconds;
    private final ThreadPoolExecutor executor;

    public TimedVoiceCalls(@Value("${caixa.voice.timeout-seconds:30}") int timeoutSeconds) {
        this.timeoutSeconds = timeoutSeconds;
        AtomicInteger sequence = new AtomicInteger();
        ThreadFactory threads = task -> {
            Thread thread = new Thread(task, "caixa-voice-io-" + sequence.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        };
        this.executor = new ThreadPoolExecutor(4, 4, 0L, TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(16), threads, new ThreadPoolExecutor.AbortPolicy());
    }

    public <T> T executar(VoiceStageException.Stage stage, Callable<T> operation) {
        final Future<T> future;
        try {
            future = executor.submit(operation);
        } catch (RejectedExecutionException e) {
            throw new VoiceCapacityException();
        }
        try {
            return future.get(timeoutSeconds, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            future.cancel(true);
            throw new VoiceStageException(stage, e);
        } catch (InterruptedException e) {
            future.cancel(true);
            Thread.currentThread().interrupt();
            throw new VoiceStageException(stage, e);
        } catch (ExecutionException e) {
            throw new VoiceStageException(stage, e.getCause());
        }
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdownNow();
    }
}
