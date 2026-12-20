package com.cybersicilian.exile_core.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class MockClientSinkTest {
    @Test
    void concurrentTrackingUpdatesCompleteAndReleaseWithoutAClientQueue() throws Exception {
        var channel = new EmbeddedChannel(new MockClientSink());
        var start = new CountDownLatch(1);
        var jobs = new ArrayList<Future<Void>>();
        var pool = Executors.newFixedThreadPool(8, Thread.ofPlatform().daemon().factory());
        try {
            for (int i = 0; i < 8; i++) {
                jobs.add(pool.submit(() -> {
                    start.await();
                    for (int j = 0; j < 1_000; j++) {
                        var message = Unpooled.buffer(1).writeByte(j);
                        var completion = channel.writeAndFlush(message);
                        assertTrue(completion.isSuccess());
                        assertEquals(0, message.refCnt());
                    }
                    return null;
                }));
            }
            start.countDown();
            for (var job : jobs) job.get(15, TimeUnit.SECONDS);
            assertTrue(channel.isActive());
            assertTrue(channel.outboundMessages().isEmpty());
        } finally {
            pool.shutdownNow();
            assertFalse(channel.finishAndReleaseAll());
        }
    }
}
