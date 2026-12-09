package com.cybersicilian.exile_core.forms;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import io.netty.buffer.ByteBuf;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * Who is in beast shape, told to everyone who sees them (#1110), so the werewolf's turn shows on the body
 * ({@link com.cybersicilian.exile_core.forms.client.BeastLook}) and not only in its effects. The server checks
 * {@link Werewolf#beast} each second and sends a change only; a watcher who starts tracking a beast is told at once,
 * and a respawn or a change of dimension (a new entity id) is told again.
 */
public final class BeastSync {
    static final int EVERY = 20;

    /** Server to client: entity {@code entity} is in beast shape ({@code on}) or out of it. */
    public record Beast(int entity, boolean on) implements CustomPacketPayload {
        public static final Type<Beast> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "beast_shape"));
        public static final StreamCodec<ByteBuf, Beast> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Beast::entity, ByteBufCodecs.BOOL, Beast::on, Beast::new);

        @Override
        public Type<Beast> type() { return TYPE; }
    }

    /** Server: the players last told to be in beast shape. */
    private static final Set<UUID> SENT = ConcurrentHashMap.newKeySet();
    /** Client: the entity ids heard to be in beast shape. */
    private static final Set<Integer> HEARD = ConcurrentHashMap.newKeySet();

    private BeastSync() {}

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToClient(Beast.TYPE, Beast.CODEC, (msg, ctx) -> {
                    if (msg.on()) HEARD.add(msg.entity());
                    else HEARD.remove(msg.entity());
                }));
        NeoForge.EVENT_BUS.addListener(BeastSync::onTick);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.StartTracking e) -> {
            if (e.getTarget() instanceof ServerPlayer beast && e.getEntity() instanceof ServerPlayer watcher && SENT.contains(beast.getUUID())) {
                ToClient.send(watcher, new Beast(beast.getId(), true));
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerRespawnEvent e) -> SENT.remove(e.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> SENT.remove(e.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> SENT.remove(e.getEntity().getUUID()));
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_core.forms.client.BeastLook.init();
    }

    /** Client: whether this entity was last heard to be in beast shape. */
    public static boolean heard(int entity) { return HEARD.contains(entity); }

    /** Client: forgets every beast heard (leaving a server). */
    public static void forget() { HEARD.clear(); }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer || p.tickCount % EVERY != 0) return;
        boolean now = Werewolf.beast(p);
        if (now == SENT.contains(p.getUUID())) return;
        if (now) SENT.add(p.getUUID());
        else SENT.remove(p.getUUID());
        Beast msg = new Beast(p.getId(), now);
        ToClient.send(p, msg);
        PacketDistributor.sendToPlayersTrackingEntity(p, msg);
    }
}
