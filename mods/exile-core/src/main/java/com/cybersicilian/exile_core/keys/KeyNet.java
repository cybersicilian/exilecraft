package com.cybersicilian.exile_core.keys;

import com.cybersicilian.exile.rules.judge.JevConfig;
import com.cybersicilian.exile_core.ai.AiSetup;
import com.cybersicilian.exile_core.keys.KeyProbe.Result;
import com.cybersicilian.exile_core.keys.WorldKeys.Provider;
import com.cybersicilian.exile_core.keys.WorldKeys.Source;
import com.cybersicilian.exile_core.net.ToClient;
import java.io.IOException;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.EnumMap;
import java.util.concurrent.TimeUnit;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Settings belong to the running host. Mutations and permission checks run on the server thread. */
public final class KeyNet {
    public enum Action { STATUS, TEST, SAVE, CLEAR, USE }

    public record Request(int id, int revision, Provider provider, Action action, String draft)
            implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("exile_core", "api_keys"));
        static final StreamCodec<FriendlyByteBuf, Request> CODEC = StreamCodec.of((b, r) -> {
            b.writeInt(r.id);
            b.writeInt(r.revision);
            b.writeEnum(r.provider);
            b.writeEnum(r.action);
            b.writeUtf(r.draft, WorldKeys.LIMIT);
        }, b -> new Request(b.readInt(), b.readInt(), b.readEnum(Provider.class), b.readEnum(Action.class),
                b.readUtf(WorldKeys.LIMIT)));

        @Override public Type<Request> type() { return TYPE; }
        @Override public String toString() { return "API keys " + action + " " + provider; }
    }

    /** Deliberately no string fields: no keys, provider bodies or exceptions on the return path. */
    public record Reply(int id, int revision, Result result, Source jev, Source openai, Source claude,
                        boolean standardJev, boolean enabled, boolean openaiOn, boolean claudeOn)
            implements CustomPacketPayload {
        static final Type<Reply> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath("exile_core", "api_key_status"));
        static final StreamCodec<FriendlyByteBuf, Reply> CODEC = StreamCodec.of((b, r) -> {
            b.writeInt(r.id);
            b.writeInt(r.revision);
            b.writeEnum(r.result);
            b.writeEnum(r.jev);
            b.writeEnum(r.openai);
            b.writeEnum(r.claude);
            b.writeBoolean(r.standardJev);
            b.writeBoolean(r.enabled);
            b.writeBoolean(r.openaiOn);
            b.writeBoolean(r.claudeOn);
        }, b -> new Reply(b.readInt(), b.readInt(), b.readEnum(Result.class), b.readEnum(Source.class),
                b.readEnum(Source.class), b.readEnum(Source.class), b.readBoolean(), b.readBoolean(),
                b.readBoolean(), b.readBoolean()));

        public Source source(Provider provider) {
            return switch (provider) {
                case JEV -> jev;
                case OPENAI -> openai;
                case CLAUDE -> claude;
            };
        }
        @Override public Type<Reply> type() { return TYPE; }
    }

    private static KeyNet live;
    private final WorldKeys keys;
    private final JevConfig jev;
    private final Runnable refreshJudge;
    private final EnumMap<Provider, Long> nextTest = new EnumMap<>(Provider.class);
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NEVER).build();
    private int revision;

    private KeyNet(WorldKeys keys, JevConfig jev, Runnable refreshJudge) {
        this.keys = keys;
        this.jev = jev;
        this.refreshJudge = refreshJudge;
    }

    public static void start(WorldKeys keys, JevConfig jev, Runnable refreshJudge) {
        live = new KeyNet(keys, jev, refreshJudge);
    }

    public static void stop() {
        if (live != null) live.http.shutdownNow();
        live = null;
    }

    public static void init(IEventBus bus) {
        if (FMLEnvironment.dist.isClient()) com.cybersicilian.exile_core.keys.client.KeyScreen.initMenu();
        bus.addListener((RegisterPayloadHandlersEvent event) -> {
            var registrar = event.registrar("1").optional();
            registrar.playToServer(Request.TYPE, Request.CODEC, (r, ctx) -> ctx.enqueueWork(() -> {
                if (live != null && ctx.player() instanceof ServerPlayer p) live.handle(p, r);
            }));
            if (FMLEnvironment.dist.isClient()) {
                registrar.playToClient(Reply.TYPE, Reply.CODEC, (r, ctx) -> ctx.enqueueWork(() ->
                        com.cybersicilian.exile_core.keys.client.KeyScreen.receive(r)));
            } else registrar.playToClient(Reply.TYPE, Reply.CODEC, (r, ctx) -> {});
        });
    }

    private static Result access(ServerPlayer p) {
        MinecraftServer server = p.getServer();
        if (server == null || p.connection == null || server.getPlayerList().getPlayer(p.getUUID()) != p)
            return Result.DENIED;
        var connection = p.connection.getConnection();
        // isOp also includes everyone when a LAN game allows commands. Require an actual entry.
        return permission(connection.isMemoryConnection(), server.isSingleplayerOwner(p.getGameProfile()),
                server.getPlayerList().getOps().get(p.getGameProfile()) != null, connection.isEncrypted());
    }

    static Result permission(boolean local, boolean owner, boolean op, boolean encrypted) {
        if (local && owner) return Result.STATUS;
        if (!op) return Result.DENIED;
        return encrypted ? Result.STATUS : Result.INSECURE;
    }

    private boolean standard() { return jev.baseUrl().equals(JevConfig.DEFAULTS.baseUrl()); }

    private void reply(ServerPlayer p, int id, Result result) {
        if (live != this) return;
        Result permission = access(p);
        if (permission != Result.STATUS) {
            ToClient.send(p, new Reply(id, 0, permission, Source.NONE, Source.NONE, Source.NONE,
                    false, false, false, false));
            return;
        }
        ToClient.send(p, new Reply(id, revision, keys.readable() ? result : Result.STORAGE,
                keys.source(Provider.JEV), keys.source(Provider.OPENAI), keys.source(Provider.CLAUDE),
                standard(), AiSetup.enabled(), AiSetup.active() == Provider.OPENAI, AiSetup.active() == Provider.CLAUDE));
    }

    private void handle(ServerPlayer p, Request r) {
        if (access(p) != Result.STATUS || r.action == Action.STATUS || !keys.readable()) {
            reply(p, r.id, Result.STATUS);
            return;
        }
        if (r.revision != revision) {
            reply(p, r.id, Result.CHANGED);
            return;
        }
        Provider provider = r.provider;
        if (provider == Provider.JEV && !standard() && r.action != Action.CLEAR) {
            reply(p, r.id, Result.UNAVAILABLE);
            return;
        }
        if (r.action == Action.TEST) {
            String candidate = r.draft.isEmpty() ? keys.key(provider) : r.draft;
            if (!WorldKeys.valid(candidate)) {
                reply(p, r.id, Result.INVALID);
                return;
            }
            test(p, r.id, provider, candidate);
            return;
        }
        if (r.action == Action.SAVE && !WorldKeys.valid(r.draft)
                || r.action == Action.CLEAR && keys.source(provider) != Source.SAVED
                || r.action == Action.USE && (provider == Provider.JEV || keys.key(provider).isEmpty())) {
            reply(p, r.id, Result.INVALID);
            return;
        }
        try {
            keys.update(provider, switch (r.action) {
                case SAVE -> r.draft;
                case CLEAR -> "";
                case USE -> null;
                default -> throw new IllegalStateException();
            });
        } catch (IOException | SecurityException problem) {
            reply(p, r.id, Result.STORAGE);
            return;
        }
        revision++;
        if (provider == Provider.JEV) refreshJudge.run();
        else AiSetup.refresh(p.getServer(), keys);
        reply(p, r.id, r.action == Action.SAVE ? Result.SAVED : r.action == Action.USE ? Result.SELECTED : Result.CLEARED);
    }

    private void test(ServerPlayer p, int id, Provider provider, String candidate) {
        long now = System.nanoTime();
        if (nextTest.containsKey(provider) && now - nextTest.get(provider) < 0) {
            reply(p, id, Result.BUSY);
            return;
        }
        nextTest.put(provider, now + TimeUnit.SECONDS.toNanos(17));
        int before = revision;
        MinecraftServer server = p.getServer();
        String model = provider == Provider.JEV ? jev.model() : AiSetup.model(provider);
        KeyProbe.run(http, provider, model, candidate).thenAccept(result -> server.execute(() -> {
            nextTest.put(provider, now + TimeUnit.SECONDS.toNanos(2));
            if (server.getPlayerList().getPlayer(p.getUUID()) == p)
                reply(p, id, before == revision ? result : Result.CHANGED);
        }));
    }
}
