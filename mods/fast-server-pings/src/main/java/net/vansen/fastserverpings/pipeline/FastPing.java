package net.vansen.fastserverpings.pipeline;

import com.google.common.util.concurrent.ThreadFactoryBuilder;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.JsonOps;
import io.netty.bootstrap.Bootstrap;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.ChannelFuture;
import io.netty.channel.ChannelFutureListener;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelOption;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.nio.NioSocketChannel;
import io.netty.util.concurrent.ScheduledFuture;
import net.minecraft.SharedConstants;
import net.minecraft.client.multiplayer.resolver.ResolvedServerAddress;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.client.multiplayer.resolver.ServerNameResolver;
import net.minecraft.network.protocol.status.ServerStatus;
import org.slf4j.Logger;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Consumer;

/**
 * The ping pipeline: a raw status handshake on a dedicated Netty group, in two phases. The status JSON fires the
 * {@code early} listener; the pong completes the future with the round-trip time.
 */
public final class FastPing {
    private static final Logger LOG = LogUtils.getLogger();
    private static final int CONNECT_TIMEOUT_MS = 3_000, READ_TIMEOUT_S = 7, DEADLINE_S = 10;

    /** A finished ping: the server's status and the round trip in milliseconds. */
    public record Status(ServerStatus status, long ping) {}

    private static final NioEventLoopGroup GROUP = new NioEventLoopGroup(4,
            new ThreadFactoryBuilder().setNameFormat("FastPing-Netty #%d").setDaemon(true).build());
    /** Resolution (DNS and SRV) blocks, so it and the retries run here rather than in vanilla's five-thread pool. */
    private static final ExecutorService PINGER = Executors.newFixedThreadPool(32,
            new ThreadFactoryBuilder().setNameFormat("FastPing #%d").setDaemon(true).build());

    private FastPing() {}

    /** Resolves through vanilla's resolver (SRV records, the server blocklist), then pings up to {@code attempts} times. */
    public static CompletableFuture<Status> pingWithRetry(ServerAddress address, int attempts,
                                                          Consumer<ServerStatus> early, Runnable onRetry) {
        return CompletableFuture.supplyAsync(() -> {
            InetSocketAddress target = ServerNameResolver.DEFAULT.resolveAddress(address)
                    .map(ResolvedServerAddress::asInetSocketAddress)
                    .orElseThrow(() -> new CompletionException(new UnknownHostException(address.getHost())));
            Throwable last = null;
            for (int i = 0; i < attempts; i++) {
                try {
                    return ping(target, address, early).join();
                } catch (Throwable t) {
                    last = t;
                    if (i + 1 < attempts) onRetry.run();
                }
            }
            LOG.debug("Can't ping {}: {}", address, last == null ? "?" : last.toString());
            throw last instanceof CompletionException ce ? ce : new CompletionException(last);
        }, PINGER);
    }

    /** One two-phase ping of {@code target}, handshaking with the address the player typed (as vanilla does). */
    public static CompletableFuture<Status> ping(InetSocketAddress target, ServerAddress handshake, Consumer<ServerStatus> early) {
        CompletableFuture<Status> future = new CompletableFuture<>();
        ChannelFuture connect = new Bootstrap()
                .group(GROUP)
                .channel(NioSocketChannel.class)
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, CONNECT_TIMEOUT_MS)
                .option(ChannelOption.TCP_NODELAY, true)
                .handler(new ChannelInitializer<>() {
                    @Override
                    protected void initChannel(Channel ch) {
                        ch.pipeline().addLast(new PingHandler(future, handshake, early));
                    }
                })
                .connect(target)
                .addListener((ChannelFutureListener) f -> {
                    if (!f.isSuccess()) future.completeExceptionally(f.cause());
                });
        // The handler's timeout starts only once the channel is active; this bounds a connect that never answers.
        ScheduledFuture<?> deadline = GROUP.schedule(() -> {
            if (future.completeExceptionally(new TimeoutException("Ping deadline exceeded"))) connect.channel().close();
        }, DEADLINE_S, TimeUnit.SECONDS);
        future.whenComplete((s, e) -> deadline.cancel(false));
        return future;
    }

    private static ServerStatus parse(String json) {
        return ServerStatus.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
    }

    /** Sends handshake and status request, reads the status (packet 0), pings, and reads the pong (packet 1). */
    private static final class PingHandler extends ChannelInboundHandlerAdapter {
        private final CompletableFuture<Status> future;
        private final ServerAddress handshake;
        private final Consumer<ServerStatus> early;
        private final ByteBuf cumulation = Unpooled.buffer();
        private ServerStatus status;
        private long pingStart;
        private ScheduledFuture<?> timeout;

        PingHandler(CompletableFuture<Status> future, ServerAddress handshake, Consumer<ServerStatus> early) {
            this.future = future;
            this.handshake = handshake;
            this.early = early;
        }

        @Override
        public void channelActive(ChannelHandlerContext ctx) {
            timeout = ctx.executor().schedule(() -> {
                if (future.completeExceptionally(new TimeoutException("Ping timeout"))) ctx.close();
            }, READ_TIMEOUT_S, TimeUnit.SECONDS);
            ctx.write(handshakePacket());
            ctx.writeAndFlush(packet(0, b -> {}));
        }

        @Override
        public void channelRead(ChannelHandlerContext ctx, Object msg) {
            ByteBuf in = (ByteBuf) msg;
            cumulation.writeBytes(in);
            in.release();
            while (true) {
                cumulation.markReaderIndex();
                try {
                    int length = VarInts.read(cumulation);
                    if (cumulation.readableBytes() < length) {
                        cumulation.resetReaderIndex();
                        return;
                    }
                    handlePacket(ctx, cumulation.readSlice(length));
                } catch (IndexOutOfBoundsException e) {
                    cumulation.resetReaderIndex();
                    return;
                }
            }
        }

        private void handlePacket(ChannelHandlerContext ctx, ByteBuf packet) {
            int id = VarInts.read(packet);
            if (id == 0 && status == null) {
                byte[] json = new byte[VarInts.read(packet)];
                packet.readBytes(json);
                status = parse(new String(json, StandardCharsets.UTF_8));
                early.accept(status);
                pingStart = System.nanoTime();
                ctx.writeAndFlush(packet(1, b -> b.writeLong(pingStart)));
            } else if (id == 1 && status != null) {
                packet.readLong();
                if (timeout != null) timeout.cancel(false);
                future.complete(new Status(status, (System.nanoTime() - pingStart) / 1_000_000));
                ctx.close();
            }
        }

        @Override
        public void channelInactive(ChannelHandlerContext ctx) {
            future.completeExceptionally(new IOException("Channel closed"));
            cumulation.release();
        }

        @Override
        public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
            future.completeExceptionally(cause);
            ctx.close();
        }

        private ByteBuf handshakePacket() {
            byte[] host = handshake.getHost().getBytes(StandardCharsets.UTF_8);
            return packet(0, b -> {
                VarInts.write(b, SharedConstants.getCurrentVersion().getProtocolVersion());
                VarInts.write(b, host.length);
                b.writeBytes(host);
                b.writeShort(handshake.getPort());
                VarInts.write(b, 1); // next state: status
            });
        }

        private static ByteBuf packet(int id, Consumer<ByteBuf> body) {
            ByteBuf inner = Unpooled.buffer();
            VarInts.write(inner, id);
            body.accept(inner);
            ByteBuf out = Unpooled.buffer(inner.readableBytes() + 5);
            VarInts.write(out, inner.readableBytes());
            out.writeBytes(inner);
            inner.release();
            return out;
        }
    }
}
