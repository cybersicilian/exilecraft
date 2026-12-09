package com.cybersicilian.exile_wilderness.world.gazetteer;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.geo.Geography;
import com.cybersicilian.exile_wilderness.geo.Region;
import com.cybersicilian.exile_wilderness.geo.RegionSurvey;
import com.cybersicilian.exile_wilderness.geo.WaterBody;
import com.cybersicilian.exile_wilderness.world.atlas.AtlasItem;
import com.cybersicilian.exile_wilderness.world.landmark.LandmarkDiscovery;
import com.cybersicilian.exile_wilderness.world.places.PlaceDiscovery;
import com.cybersicilian.exile_wilderness.world.places.Places;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/**
 * The atlas's gazetteer: a player holding an open atlas asks about the region at a point, and the server answers with
 * that region's entry ({@link RegionReport}) as the player knows it. The land is measured off the server thread on
 * the places pool (a region's probes read the terrain noise); the towns are read back on the server thread, where
 * their ledgers live. One question at a time per player.
 *
 * Knowledge: a region shows its land and towns once the player has walked it. A town is listed once they have found
 * its village or a landmark beside it, or have dealt with it (the town mod says so); the others are only counted.
 */
public final class Gazetteer {
    /** How near a found village or landmark must lie to a town's centre for the town to count as found. */
    private static final int FOUND_NEAR = 96;
    /** Most rivers and lakes an entry names. */
    private static final int WATERS = 6;
    private static final Set<UUID> ASKING = ConcurrentHashMap.newKeySet();

    private Gazetteer() {
    }

    /** Client to server: which point of the atlas was asked about. */
    public record Ask(int x, int z) implements CustomPacketPayload {
        public static final Type<Ask> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileWilderness.MODID, "gazetteer_ask"));
        static final StreamCodec<ByteBuf, Ask> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Ask::x, ByteBufCodecs.VAR_INT, Ask::z, Ask::new);

        @Override
        public Type<Ask> type() {
            return TYPE;
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var r = event.registrar("1").optional();
        r.playToServer(Ask.TYPE, Ask.CODEC, Gazetteer::onAsk);
        r.playToClient(RegionReport.TYPE, RegionReport.CODEC,
                (report, ctx) -> ctx.enqueueWork(() -> RegionReport.arrived(report)));
    }

    private static void onAsk(Ask ask, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || player.level().dimension() != Level.OVERWORLD
                    || !holdsAtlas(player) || !ASKING.add(player.getUUID())) {
                return;
            }
            Geography g = Places.of(player.serverLevel());
            if (g == null) {
                ASKING.remove(player.getUUID());
                return;
            }
            Region.Key key = g.regions().keyAt(ask.x(), ask.z());
            boolean walked = walked(player, key);
            CompletableFuture.supplyAsync(() -> land(g, key, walked), Places.work())
                    .whenComplete((land, failed) -> player.server.execute(() -> {
                        ASKING.remove(player.getUUID());
                        if (failed != null) {
                            ExileWilderness.LOGGER.warn("Gazetteer: couldn't survey region {}", key.id(), failed);
                        } else if (!player.hasDisconnected()) {
                            PacketDistributor.sendToPlayer(player, walked ? withTowns(player, g, key, land) : land);
                        }
                    }));
        });
    }

    private static boolean holdsAtlas(ServerPlayer player) {
        for (InteractionHand hand : InteractionHand.values()) {
            if (player.getItemInHand(hand).getItem() instanceof AtlasItem) {
                return true;
            }
        }
        return false;
    }

    private static boolean walked(ServerPlayer player, Region.Key key) {
        return player.getPersistentData().getCompound(PlaceDiscovery.KEY).contains("region:" + key.id());
    }

    /** Off-thread: the region, its measured land, and its rivers and lakes. Towns are added on the server thread. */
    private static RegionReport land(Geography g, Region.Key key, boolean walked) {
        Region r = g.region(key);
        if (!walked) {
            return RegionReport.unwalked(r.x(), r.z(), r.title());
        }
        RegionSurvey survey = RegionSurvey.of(g.regions().samples(key, g.terrain()), g.terrain().seaLevel());
        List<RegionReport.Water> waters = new ArrayList<>();
        for (WaterBody w : g.waterWithin(r.x(), r.z(), g.regions().size())) {
            if (w.kind() != WaterBody.Kind.SEA && g.regions().keyAt(w.x(), w.z()).equals(key)) {
                waters.add(new RegionReport.Water(w.kind(), w.title(), w.runs() ? w.length() : 0));
            }
        }
        waters.sort(Comparator.comparing(RegionReport.Water::kind).thenComparing(Comparator.comparingInt(RegionReport.Water::length).reversed()));
        Region.Peak peak = r.peak();
        return new RegionReport(r.x(), r.z(), r.title(), r.kind().label, g.regions().cells().ringName(key.ring()), true,
                survey, peak == null ? "" : peak.name(), peak == null ? 0 : peak.y(),
                List.copyOf(waters.subList(0, Math.min(WATERS, waters.size()))), List.of(), 0);
    }

    /** On the server thread: the region's towns the player knows, and a count of the rest. */
    private static RegionReport withTowns(ServerPlayer player, Geography g, Region.Key key, RegionReport land) {
        List<RegionTowns.Town> all = RegionTowns.in(player, pos -> g.regions().keyAt(pos.getX(), pos.getZ()).equals(key));
        CompoundTag found = player.getPersistentData().getCompound(LandmarkDiscovery.KEY);
        List<RegionTowns.Town> known = new ArrayList<>();
        for (RegionTowns.Town t : all) {
            if (t.acquainted() || foundNear(found, t.x(), t.z())) {
                known.add(t);
            }
        }
        known.sort(Comparator.comparingInt(RegionTowns.Town::population).reversed());
        return new RegionReport(land.x(), land.z(), land.name(), land.kind(), land.ring(), true, land.land(), land.peak(),
                land.peakY(), land.waters(), List.copyOf(known), all.size() - known.size());
    }

    private static boolean foundNear(CompoundTag found, int x, int z) {
        for (String k : found.getAllKeys()) {
            CompoundTag e = found.getCompound(k);
            if (LandmarkDiscovery.in(e, net.minecraft.world.level.Level.OVERWORLD) // regions are the overworld's (#2760)
                    && Math.abs(e.getInt("x") - x) <= FOUND_NEAR && Math.abs(e.getInt("z") - z) <= FOUND_NEAR) {
                return true;
            }
        }
        return false;
    }
}
