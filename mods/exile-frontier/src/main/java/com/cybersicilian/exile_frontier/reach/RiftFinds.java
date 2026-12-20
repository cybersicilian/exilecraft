package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The rifts each player has found (#3352): the star chart's survey layer ({@code SurveyRules.Layer.SKY}) shows "the
 * Reaches' entrances once found", drawn by {@code reach.client.RiftMapLayer}. The overworld's open rifts are kept here
 * as they open ({@link RiftEruptions}) and close ({@link RiftBlock}); a player who comes within {@link #SEEN} blocks
 * of one has found it, kept per player and saved with the overworld. A closed rift leaves every player's chart, so
 * the chart shows only entrances that still stand (a stabilized rift stays). Each player gets the whole list of their
 * finds on login and whenever it changes ({@link RiftFindsNet.Shown}).
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID)
public final class RiftFinds extends SavedData {
    static final String NAME = "exile_frontier_rift_finds";
    /** How near a player must come to a rift to have found it. */
    static final int SEEN = 24;
    /** How often (ticks) a player's surroundings are checked for rifts. */
    static final int EVERY = 40;

    /** Open rifts in the overworld: position (as long) to Reach. */
    private final Map<Long, Reach> open = new LinkedHashMap<>();
    /** Each player's found rifts, positions as longs. */
    private final Map<UUID, Set<Long>> found = new HashMap<>();

    static RiftFinds of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(RiftFinds::new, RiftFinds::load, null), NAME);
    }

    boolean isOpen(long key) {
        return open.containsKey(key);
    }

    /** All currently open overworld rift positions (#2379). */
    public static List<BlockPos> openRifts(MinecraftServer server) {
        RiftFinds f = of(server);
        List<BlockPos> out = new ArrayList<>(f.open.size());
        for (long at : f.open.keySet()) out.add(BlockPos.of(at));
        return List.copyOf(out);
    }

    /** A rift to {@code reach} opened at {@code pos} (overworld only; other levels are ignored). */
    public static void opened(ServerLevel level, BlockPos pos, Reach reach) {
        if (level.dimension() != Level.OVERWORLD) return;
        RiftFinds f = of(level.getServer());
        f.open.put(pos.asLong(), reach);
        f.setDirty();
    }

    /** The rift at {@code pos} closed: it leaves the open list and every player's chart, and releases drifted blocks. */
    public static void closed(ServerLevel level, BlockPos pos) {
        if (level.dimension() != Level.OVERWORLD) return;
        RiftFinds f = of(level.getServer());
        long at = pos.asLong();
        boolean changed = f.open.remove(at) != null;
        for (Map.Entry<UUID, Set<Long>> e : f.found.entrySet()) {
            if (!e.getValue().remove(at)) continue;
            changed = true;
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(e.getKey());
            if (p != null) f.send(p);
        }
        if (changed) f.setDirty();
        BrokenWorldGravity.onRiftClosed(level, pos);
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer player) || player.tickCount % EVERY != 0 || player.isSpectator()) return;
        ServerLevel level = player.serverLevel();
        if (level.dimension() != Level.OVERWORLD) return;
        if (player.tickCount % 200 == 0) {
            syncSky(player);
        }
        RiftFinds f = of(level.getServer());
        if (f.open.isEmpty()) return;
        List<BlockPos> gone = new ArrayList<>();
        Set<Long> mine = null;
        boolean added = false;
        for (Map.Entry<Long, Reach> r : f.open.entrySet()) {
            BlockPos pos = BlockPos.of(r.getKey());
            if (!pos.closerToCenterThan(player.position(), SEEN)) continue;
            if (level.isLoaded(pos) && Reach.behind(level.getBlockState(pos)).isEmpty()) {   // gone some other way
                gone.add(pos);
                continue;
            }
            if (mine == null) mine = f.found.computeIfAbsent(player.getUUID(), u -> new LinkedHashSet<>());
            added |= mine.add(r.getKey());
        }
        for (BlockPos pos : gone) closed(level, pos);
        if (added) {
            f.setDirty();
            f.send(player);
        }
    }

    @SubscribeEvent
    public static void loggedIn(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer player && player.getServer() != null) {
            of(player.getServer()).send(player);
            syncSky(player);
        }
    }

    /** Sends the current Act 10 broken-sky state to {@code player} (#2379). */
    public static void syncSky(ServerPlayer player) {
        if (player.getServer() == null) return;
        boolean broken = com.cybersicilian.exile_frontier.foundry.FoundryData.get(player.getServer())
                .hasFlag(com.cybersicilian.exile_frontier.boss.selenarch.SelenarchEntity.FLAG);
        PacketDistributor.sendToPlayer(player, new RiftFindsNet.SkyState(broken));
    }

    /** Sends the player every rift they have found that is still open. */
    private void send(ServerPlayer player) {
        List<RiftFindsNet.Entry> out = new ArrayList<>();
        for (long at : found.getOrDefault(player.getUUID(), Set.of())) {
            Reach reach = open.get(at);
            if (reach == null || out.size() >= RiftFindsNet.MOST) continue;
            out.add(new RiftFindsNet.Entry(BlockPos.of(at), reach.ordinal()));
        }
        PacketDistributor.sendToPlayer(player, new RiftFindsNet.Shown(out));
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag rifts = new ListTag();
        for (Map.Entry<Long, Reach> r : open.entrySet()) {
            CompoundTag t = new CompoundTag();
            t.putLong("pos", r.getKey());
            t.putString("reach", r.getValue().id);
            rifts.add(t);
        }
        tag.put("open", rifts);
        CompoundTag players = new CompoundTag();
        for (Map.Entry<UUID, Set<Long>> e : found.entrySet()) {
            if (!e.getValue().isEmpty()) {
                players.put(e.getKey().toString(), new LongArrayTag(e.getValue().stream().mapToLong(Long::longValue).toArray()));
            }
        }
        tag.put("found", players);
        return tag;
    }

    private static RiftFinds load(CompoundTag tag, HolderLookup.Provider registries) {
        RiftFinds f = new RiftFinds();
        for (Tag t : tag.getList("open", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            for (Reach r : Reach.values()) if (r.id.equals(c.getString("reach"))) f.open.put(c.getLong("pos"), r);
        }
        CompoundTag players = tag.getCompound("found");
        for (String key : players.getAllKeys()) {
            Set<Long> set = new LinkedHashSet<>();
            for (long at : players.getLongArray(key)) if (f.open.containsKey(at)) set.add(at);
            try {
                f.found.put(UUID.fromString(key), set);
            } catch (IllegalArgumentException ignored) {
                // a malformed key is dropped
            }
        }
        return f;
    }
}
