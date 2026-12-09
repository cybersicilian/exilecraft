package com.cybersicilian.exile_wilderness.world.sky;

import com.cybersicilian.exile.rules.weather.CloudSea;
import com.cybersicilian.exile.rules.weather.Storm;
import com.cybersicilian.exile_core.world.weather.Sky;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * Server to client: the weather the cloud sea shows from above (docs/welkin.md, "Storms over the cloud sea"; #1679).
 * The Welkin's own thunderheads ({@link WelkinSky}) tower out of the sea in a dark swell; the overworld's rain and
 * storms underneath, at the same x and z, darken its top and, where they thunder, light it from inside. Sent every two
 * seconds to each player in the Welkin while any is near, and once more when the last has gone. The client's deck
 * ({@code client/sky/CloudDeck}) draws it.
 */
public record SeaStorms(List<SeaPatch> patches) implements CustomPacketPayload {
    public static final Type<SeaStorms> TYPE = new Type<>(ExileWilderness.id("sea_storms"));
    /** Most patches sent at once. */
    static final int MOST = 32;
    static final StreamCodec<ByteBuf, SeaPatch> PATCH_CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, SeaPatch::x, ByteBufCodecs.FLOAT, SeaPatch::z, ByteBufCodecs.FLOAT, SeaPatch::radius,
            ByteBufCodecs.FLOAT, SeaPatch::dark, ByteBufCodecs.FLOAT, SeaPatch::rise, ByteBufCodecs.BOOL, SeaPatch::flashes,
            SeaPatch::new);
    public static final StreamCodec<ByteBuf, SeaStorms> CODEC = StreamCodec.composite(
            PATCH_CODEC.apply(ByteBufCodecs.list(MOST)), SeaStorms::patches, SeaStorms::new);
    /** Ticks between sends. */
    private static final int EVERY = 40;
    /** Blocks round the player that weather is sent for: past the farthest render distance the sea is drawn to. */
    static final double REACH = 1024;
    private static final Set<UUID> SHOWING = ConcurrentHashMap.newKeySet();

    /** Client side: what the sea shows now. */
    private static volatile List<SeaPatch> shown = List.of();

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToClient(TYPE, CODEC, SeaStorms::handle);
    }

    static void init() {
        NeoForge.EVENT_BUS.addListener(SeaStorms::onLevelTick);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> SHOWING.remove(e.getEntity().getUUID()));
    }

    /** The patches over the sea within {@link #REACH} of {@code pos}: the Welkin's cells first, then the storms below. */
    static List<SeaPatch> near(ServerLevel welkin, BlockPos pos) {
        List<SeaPatch> out = new ArrayList<>();
        double cx = pos.getX() + 0.5, cz = pos.getZ() + 0.5;
        for (CloudSea.Cell c : WelkinSky.INSTANCE.cells()) {
            double dx = c.x() - cx, dz = c.z() - cz, reach = REACH + c.radius();
            if (dx * dx + dz * dz <= reach * reach && c.strength() > 0) out.add(SeaPatch.thunderhead(c));
        }
        ServerLevel overworld = welkin.getServer().overworld();
        for (Storm s : Sky.storms(overworld, pos, REACH)) {
            SeaPatch p = SeaPatch.below(s);
            if (p != null) out.add(p);
        }
        return out.size() > MOST ? List.copyOf(out.subList(0, MOST)) : out;
    }

    private static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level) || !Welkin.is(level) || level.getGameTime() % EVERY != 11) return;
        for (ServerPlayer p : level.players()) {
            List<SeaPatch> patches = near(level, p.blockPosition());
            boolean any = !patches.isEmpty();
            if (any || SHOWING.remove(p.getUUID())) PacketDistributor.sendToPlayer(p, new SeaStorms(patches));
            if (any) SHOWING.add(p.getUUID());
        }
    }

    private static void handle(SeaStorms storms, IPayloadContext context) {
        context.enqueueWork(() -> shown = List.copyOf(storms.patches()));
    }

    /** Client side: the patches the sea shows now. */
    public static List<SeaPatch> shown() {
        return shown;
    }

    /** Client side: forget them (left the Welkin, or the world). */
    public static void clear() {
        shown = List.of();
    }

    @Override
    public Type<SeaStorms> type() { return TYPE; }
}
