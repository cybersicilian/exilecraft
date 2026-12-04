package com.cybersicilian.exile_wilderness.world.places;

import com.cybersicilian.exile_wilderness.geo.Geography;
import com.cybersicilian.exile_wilderness.geo.Region;
import com.cybersicilian.exile_wilderness.geo.WaterBody;
import com.cybersicilian.exile_wilderness.world.landmark.LandmarkDiscovery;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Names as you walk: stepping into a region or onto a river or lake you haven't seen shows its name as a title and
 * records it on the player ("exile_wilderness:places": key -> {name, kind, x, y, z, day}, the same shape as the
 * landmark record, for the map and the survey). Coming back later shows the name quietly above the hotbar. Walking into
 * a village shows its name, from the place it stands, and records it with the landmarks, so the map marks villages too.
 */
public final class PlaceDiscovery {
    public static final String KEY = "exile_wilderness:places";

    /** Where each player last was, so a name shows when it changes and not every check. Not saved. */
    private record Here(Region.Key region, long water) {
    }

    private static final Map<UUID, Here> HERE = new ConcurrentHashMap<>();
    private static final Map<Long, CompletableFuture<String>> VILLAGES = new ConcurrentHashMap<>();

    private PlaceDiscovery() {
    }

    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        HERE.remove(event.getEntity().getUUID());
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 10) {
            return;
        }
        Geography g = Places.of(player.serverLevel());
        if (g == null) {
            return;
        }
        BlockPos pos = player.blockPosition();
        Here was = HERE.getOrDefault(player.getUUID(), new Here(null, 0));
        Here now = was;
        Optional<Region> region = g.regionNow(pos.getX(), pos.getZ());
        if (region.isPresent() && !region.get().key().equals(was.region())) {
            Region r = region.get();
            now = new Here(r.key(), now.water());
            arrive(player, "region:" + r.key().id(), r.title(), "region/" + r.kind().id,
                    new BlockPos(r.x(), pos.getY(), r.z()), Component.literal(r.kind().label));
        }
        Optional<WaterBody> water = g.waterNow(pos.getX(), pos.getZ());
        if (water.isPresent() && water.get().id() != was.water()) {
            WaterBody w = water.get();
            now = new Here(now.region(), w.id());
            arrive(player, w.kind().id + ":" + w.id(), w.title(), w.kind().id, pos, Component.literal(w.kind().label));
        }
        if (now != was) {
            HERE.put(player.getUUID(), now);
        }
        village(player, g, pos);
    }

    /** First time: a title and a record. Again: the name above the hotbar. */
    private static void arrive(ServerPlayer player, String key, String name, String kind, BlockPos at, Component label) {
        CompoundTag all = player.getPersistentData().getCompound(KEY);
        if (all.contains(key)) {
            player.displayClientMessage(Component.literal(name).withStyle(ChatFormatting.GOLD), true);
            return;
        }
        CompoundTag entry = new CompoundTag();
        entry.putString("name", name);
        entry.putString("kind", kind);
        entry.putInt("x", at.getX());
        entry.putInt("y", at.getY());
        entry.putInt("z", at.getZ());
        entry.putLong("day", player.level().getDayTime() / 24000L);
        all.put(key, entry);
        player.getPersistentData().put(KEY, all);
        LandmarkDiscovery.announce(player, name, label);
    }

    /** A vanilla village: named once from its site, off the server thread, then announced like a landmark. */
    private static void village(ServerPlayer player, Geography g, BlockPos pos) {
        ServerLevel level = player.serverLevel();
        StructureStart start = level.structureManager().getStructureWithPieceAt(pos, StructureTags.VILLAGE);
        if (!start.isValid()) {
            return;
        }
        long chunk = start.getChunkPos().toLong();
        String key = "village@" + chunk;
        CompoundTag all = player.getPersistentData().getCompound(LandmarkDiscovery.KEY);
        if (all.contains(key)) {
            return;
        }
        BlockPos at = start.getChunkPos().getMiddleBlockPosition(pos.getY());
        String name = VILLAGES.computeIfAbsent(chunk, c -> CompletableFuture.supplyAsync(() -> {
            List<String> names = g.settlementNames(at.getX(), at.getZ());
            return names.isEmpty() ? null : names.get(0);
        }, Util.backgroundExecutor()).exceptionally(t -> null)).getNow(null);
        if (name == null) {
            return; // still working it out; the next check announces it
        }
        LandmarkDiscovery.record(player, all, key, name, "village", at);
        LandmarkDiscovery.announce(player, name, Component.literal("Village"));
    }
}
