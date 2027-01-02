package org.mc210alert.poc;

import org.junit.After;
import org.junit.Test;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.Assert.*;

public class MercusysSdReadinessGateTest {
    private final MercusysSdReadinessGate gate = new MercusysSdReadinessGate();

    @After public void closeGate() { gate.close(); }

    @Test public void acceptsOnlyMatchingDeviceContextAndVersionTwo() throws Exception {
        CountDownLatch ready = new CountDownLatch(1);
        gate.await("camera-1", "ctx-1", (id, ctx, callback) ->
            callback.onResult(new MercusysSdReadinessGate.ComponentSnapshot(id, ctx, 2)),
            new MercusysSdReadinessGate.Listener() {
                @Override public void onReady(MercusysSdReadinessGate.ComponentSnapshot s) {
                    assertEquals("camera-1", s.deviceId);
                    ready.countDown();
                }
                @Override public void onNotReady(MercusysSdReadinessGate.Failure f) {
                    fail("unexpected failure: " + f.reason);
                }
            });
        assertTrue(ready.await(2, TimeUnit.SECONDS));
    }

    @Test public void rejectsWrongContextAndRetriesBoundedly() throws Exception {
        CountDownLatch failed = new CountDownLatch(1);
        AtomicInteger calls = new AtomicInteger();
        gate.await("camera-1", "ctx-expected", (id, ctx, callback) -> {
            calls.incrementAndGet();
            callback.onResult(new MercusysSdReadinessGate.ComponentSnapshot(id, "ctx-other", 2));
        }, new MercusysSdReadinessGate.Listener() {
            @Override public void onReady(MercusysSdReadinessGate.ComponentSnapshot s) {
                fail("wrong context must never become ready");
            }
            @Override public void onNotReady(MercusysSdReadinessGate.Failure f) {
                assertEquals(MercusysSdReadinessGate.FailureReason.CONTEXT_MISMATCH, f.reason);
                assertEquals(3, f.attempts);
                failed.countDown();
            }
        });
        assertTrue(failed.await(8, TimeUnit.SECONDS));
        assertEquals(3, calls.get());
    }

    @Test public void rejectsVersionBelowTwo() throws Exception {
        CountDownLatch failed = new CountDownLatch(1);
        gate.await("camera-1", "ctx-1", (id, ctx, callback) ->
            callback.onResult(new MercusysSdReadinessGate.ComponentSnapshot(id, ctx, 1)),
            new MercusysSdReadinessGate.Listener() {
                @Override public void onReady(MercusysSdReadinessGate.ComponentSnapshot s) {
                    fail("version 1 must not permit export");
                }
                @Override public void onNotReady(MercusysSdReadinessGate.Failure f) {
                    assertEquals(MercusysSdReadinessGate.FailureReason.REMOTE_DOWNLOAD_UNSUPPORTED, f.reason);
                    failed.countDown();
                }
            });
        assertTrue(failed.await(8, TimeUnit.SECONDS));
    }
}
