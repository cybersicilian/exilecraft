package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Engineering's level-60 unlock, diagnose (#1267): from Engineering {@value #LEVEL}, a held wrench
 * ({@code #c:tools/wrench}) reads a machine as Create's goggles do, its speed and stress. {@code CreateCompat} adds
 * {@link #reads} to Create's goggles predicates, so Create's own overlay does the reading. The overlay runs on the
 * client, which does not know the player's level, so the server sends whether they may diagnose whenever that changes
 * (checked once a second). Without Create nothing reads the predicate. The same once-a-second tick runs
 * {@link Thump#secondly} (#1280).
 */
public final class Diagnose {
    /** engineering.json's "diagnose" unlock. */
    public static final int LEVEL = 60;

    private static final Map<UUID, Boolean> SENT = new ConcurrentHashMap<>();
    /** Client side: whether the local player has the unlock (set by {@link Sync}). */
    private static volatile boolean clientSkilled;

    private Diagnose() {}

    /** Server to client: whether the player has Engineering {@value #LEVEL}. */
    public record Sync(boolean skilled) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "diagnose"));
        public static final StreamCodec<FriendlyByteBuf, Sync> CODEC = StreamCodec.of(
                (buf, s) -> buf.writeBoolean(s.skilled), buf -> new Sync(buf.readBoolean()));

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToClient(Sync.TYPE, Sync.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> clientSkilled = msg.skilled())));
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer p && !(p instanceof FakePlayer) && p.tickCount % 20 == 7) {
                tick(p);
                Thump.secondly(p);   // Percussive Maintenance's Sweet Spot and Kick Start (#1280)
                MachineWrench.secondly(p);   // overclocked machines show their mark (#1303)
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> SENT.remove(e.getEntity().getUUID()));
    }

    /** Whether the player has the unlock (server side). */
    public static boolean skilled(ServerPlayer player) {
        return ExileSkills.level(player, Skill.ENGINEERING) >= LEVEL;
    }

    /** Whether {@code player} reads machines now: the unlock and a wrench in either hand. Either side. */
    public static boolean reads(Player player) {
        boolean skilled = player instanceof ServerPlayer sp ? skilled(sp) : player.isLocalPlayer() && clientSkilled;
        return skilled && (player.getMainHandItem().is(Tags.Items.TOOLS_WRENCH) || player.getOffhandItem().is(Tags.Items.TOOLS_WRENCH));
    }

    private static void tick(ServerPlayer player) {
        boolean now = skilled(player);
        if (!Boolean.valueOf(now).equals(SENT.get(player.getUUID())) && ToClient.send(player, new Sync(now))) {
            SENT.put(player.getUUID(), now);
        }
    }
}
