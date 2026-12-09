package com.cybersicilian.exile_core.vanity.dye;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.net.ToClient;
import com.cybersicilian.exile_core.vanity.VanityItems.Place;
import com.cybersicilian.exile_core.world.RoomClimates;
import io.netty.buffer.ByteBuf;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * The warmth a status dye reads (#1566): Exile's real climate at the wearer, worked out on the server (the room's heat
 * and cold sources, insulation, warm springs, the local sun) and sent to everyone who sees them, so the Shedskin dye
 * shows what the wearer feels rather than the bare biome. Only wearers of a dye that reads warmth are measured, every
 * {@link #EVERY} ticks, and a new value goes out only when it moves by a whole degree. A wearer with no value yet reads
 * the outdoor biome reading on the client, as before.
 */
public final class WarmthSync {
    static final int EVERY = 40;

    /** Server to client: an entity's climate warmth in whole degrees Celsius. */
    public record Warmth(int entity, int celsius) implements CustomPacketPayload {
        public static final Type<Warmth> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "dye_warmth"));
        public static final StreamCodec<ByteBuf, Warmth> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Warmth::entity, ByteBufCodecs.VAR_INT, Warmth::celsius, Warmth::new);

        @Override
        public Type<Warmth> type() { return TYPE; }
    }

    /** Server: the last degree sent for each wearer. */
    private static final Map<UUID, Integer> SENT = new ConcurrentHashMap<>();
    /** Client: the degree last heard for each entity id. */
    private static final Map<Integer, Integer> HEARD = new ConcurrentHashMap<>();

    private WarmthSync() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToClient(Warmth.TYPE, Warmth.CODEC, (msg, ctx) -> HEARD.put(msg.entity(), msg.celsius())));
        NeoForge.EVENT_BUS.addListener(WarmthSync::onTick);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.StartTracking e) -> {
            if (e.getTarget() instanceof ServerPlayer wearer && e.getEntity() instanceof ServerPlayer watcher) {
                Integer c = SENT.get(wearer.getUUID());
                if (c != null) ToClient.send(watcher, new Warmth(wearer.getId(), c));
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> SENT.remove(e.getEntity().getUUID()));
    }

    /** Client: the climate warmth heard for this entity, if any. */
    public static Optional<Integer> heard(int entity) { return Optional.ofNullable(HEARD.get(entity)); }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % EVERY != 0 || !readsWarmth(p)) return;
        BlockPos at = p.blockPosition();
        int c = (int) Math.round(RoomClimates.nearby(p.level(), at, p.level().canSeeSky(at)).tempC());
        Integer last = SENT.put(p.getUUID(), c);
        if (last == null || last != c) PacketDistributor.sendToPlayersTrackingEntityAndSelf(p, new Warmth(p.getId(), c));
    }

    /** Whether any dye the player wears reads warmth. */
    static boolean readsWarmth(ServerPlayer p) {
        for (Place row : Place.values()) {
            Holder<DyeKind> k = WearableDyeItem.kind(Dyes.dye(p, row));
            if (k != null && k.value().reads().filter(r -> r == DyeKind.Reads.WARMTH).isPresent()) return true;
        }
        return false;
    }
}
