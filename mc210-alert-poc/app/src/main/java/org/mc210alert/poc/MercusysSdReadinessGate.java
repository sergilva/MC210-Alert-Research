package org.mc210alert.poc;

import java.util.Objects;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Per-camera readiness barrier for the native SD export path.
 *
 * It deliberately does not create an IoT context or infer support from a model
 * name. A caller must supply the already-materialised context identity and a
 * probe backed by a real MERCUSYS-compatible component refresh.
 */
public final class MercusysSdReadinessGate implements AutoCloseable {
    public static final int REQUIRED_RECORD_DOWNLOAD_VERSION = 2;
    public static final int MAX_ATTEMPTS = 3;
    private static final long ATTEMPT_TIMEOUT_MS = 8_000L;
    private static final long[] RETRY_DELAYS_MS = {1_000L, 2_500L};

    public interface ComponentProbe {
        void refresh(String deviceId, String expectedContextId, ProbeCallback callback);
    }

    public interface ProbeCallback {
        void onResult(ComponentSnapshot snapshot);
        void onError(Throwable error);
    }

    public interface Listener {
        void onReady(ComponentSnapshot snapshot);
        void onNotReady(Failure failure);
    }

    public interface Request {
        void cancel();
        boolean isDone();
    }

    public enum FailureReason {
        INVALID_REQUEST, TIMEOUT, PROBE_ERROR, DEVICE_MISMATCH,
        CONTEXT_MISMATCH, REMOTE_DOWNLOAD_UNSUPPORTED, CANCELLED
    }

    public static final class Failure {
        public final FailureReason reason;
        public final int attempts;
        public final Throwable cause;

        Failure(FailureReason reason, int attempts, Throwable cause) {
            this.reason = reason;
            this.attempts = attempts;
            this.cause = cause;
        }
    }

    public static final class ComponentSnapshot {
        public final String deviceId;
        public final String contextId;
        public final int recordDownloadVersion;

        public ComponentSnapshot(String deviceId, String contextId, int recordDownloadVersion) {
            this.deviceId = deviceId;
            this.contextId = contextId;
            this.recordDownloadVersion = recordDownloadVersion;
        }
    }

    private final ScheduledExecutorService executor;
    private final boolean ownsExecutor;

    public MercusysSdReadinessGate() {
        this(Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "MC210-SD-readiness");
            t.setDaemon(true);
            return t;
        }), true);
    }

    MercusysSdReadinessGate(ScheduledExecutorService executor, boolean ownsExecutor) {
        this.executor = Objects.requireNonNull(executor, "executor");
        this.ownsExecutor = ownsExecutor;
    }

    public Request await(String deviceId, String contextId,
                         ComponentProbe probe, Listener listener) {
        Objects.requireNonNull(listener, "listener");
        if (isBlank(deviceId) || isBlank(contextId) || probe == null) {
            listener.onNotReady(new Failure(FailureReason.INVALID_REQUEST, 0, null));
            return CompletedRequest.INSTANCE;
        }
        Operation operation = new Operation(deviceId, contextId, probe, listener);
        operation.begin();
        return operation;
    }

    private final class Operation implements Request {
        private final String deviceId;
        private final String contextId;
        private final ComponentProbe probe;
        private final Listener listener;
        private final AtomicBoolean terminal = new AtomicBoolean();
        private int attempts;
        private long attemptToken;
        private ScheduledFuture<?> timeoutFuture;
        private ScheduledFuture<?> retryFuture;

        Operation(String deviceId, String contextId, ComponentProbe probe, Listener listener) {
            this.deviceId = deviceId;
            this.contextId = contextId;
            this.probe = probe;
            this.listener = listener;
        }

        void begin() { executor.execute(this::runAttempt); }

        private synchronized void runAttempt() {
            if (terminal.get()) return;
            attempts++;
            long token = ++attemptToken;
            timeoutFuture = executor.schedule(
                () -> onAttemptFailure(token, FailureReason.TIMEOUT, null),
                ATTEMPT_TIMEOUT_MS, TimeUnit.MILLISECONDS);
            try {
                probe.refresh(deviceId, contextId, new ProbeCallback() {
                    @Override public void onResult(ComponentSnapshot snapshot) {
                        onAttemptResult(token, snapshot);
                    }
                    @Override public void onError(Throwable error) {
                        onAttemptFailure(token, FailureReason.PROBE_ERROR, error);
                    }
                });
            } catch (Throwable error) {
                onAttemptFailure(token, FailureReason.PROBE_ERROR, error);
            }
        }

        private synchronized void onAttemptResult(long token, ComponentSnapshot snapshot) {
            if (terminal.get() || token != attemptToken) return;
            cancelTimeout();
            if (snapshot == null || !deviceId.equals(snapshot.deviceId)) {
                failOrRetry(FailureReason.DEVICE_MISMATCH, null);
                return;
            }
            if (!contextId.equals(snapshot.contextId)) {
                failOrRetry(FailureReason.CONTEXT_MISMATCH, null);
                return;
            }
            if (snapshot.recordDownloadVersion < REQUIRED_RECORD_DOWNLOAD_VERSION) {
                failOrRetry(FailureReason.REMOTE_DOWNLOAD_UNSUPPORTED, null);
                return;
            }
            if (terminal.compareAndSet(false, true)) listener.onReady(snapshot);
        }

        private synchronized void onAttemptFailure(long token, FailureReason reason, Throwable error) {
            if (terminal.get() || token != attemptToken) return;
            cancelTimeout();
            failOrRetry(reason, error);
        }

        private void failOrRetry(FailureReason reason, Throwable error) {
            if (attempts >= MAX_ATTEMPTS) {
                if (terminal.compareAndSet(false, true)) {
                    listener.onNotReady(new Failure(reason, attempts, error));
                }
                return;
            }
            long delay = RETRY_DELAYS_MS[attempts - 1];
            retryFuture = executor.schedule(this::runAttempt, delay, TimeUnit.MILLISECONDS);
        }

        private void cancelTimeout() {
            if (timeoutFuture != null) {
                timeoutFuture.cancel(false);
                timeoutFuture = null;
            }
        }

        @Override public synchronized void cancel() {
            if (!terminal.compareAndSet(false, true)) return;
            ++attemptToken;
            cancelTimeout();
            if (retryFuture != null) retryFuture.cancel(false);
            listener.onNotReady(new Failure(FailureReason.CANCELLED, attempts, null));
        }

        @Override public boolean isDone() { return terminal.get(); }
    }

    private enum CompletedRequest implements Request {
        INSTANCE;
        @Override public void cancel() {}
        @Override public boolean isDone() { return true; }
    }

    private static boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }

    @Override public void close() {
        if (ownsExecutor) executor.shutdownNow();
    }
}
