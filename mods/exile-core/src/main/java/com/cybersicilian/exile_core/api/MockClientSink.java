package com.cybersicilian.exile_core.api;

import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import io.netty.util.ReferenceCountUtil;

/**
 * Terminal recipient for GameTest clients (#3642). A tracking packet may come from an entity worker.
 * EmbeddedChannel treats every caller as its event loop, so two workers can corrupt its outbound
 * buffer during flush. No client consumes that buffer. Accept each message after the connection's
 * normal payload checks, without queuing it. Only MockPlayers installs this handler.
 */
final class MockClientSink extends ChannelOutboundHandlerAdapter {
    @Override
    public void write(ChannelHandlerContext ctx, Object message, ChannelPromise promise) {
        ReferenceCountUtil.release(message);
        promise.trySuccess();
    }

    @Override
    public void flush(ChannelHandlerContext ctx) {
        // Every write completed immediately. Never flush the embedded transport from a worker.
    }
}
