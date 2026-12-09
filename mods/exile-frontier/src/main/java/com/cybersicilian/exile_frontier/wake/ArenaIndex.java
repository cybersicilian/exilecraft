package com.cybersicilian.exile_frontier.wake;

import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * Where the world has seen each ladder boss wait (the Reckoning Board's next boss, one click from its ground): every
 * time a boss on the {@link BossLadder} comes into a loaded world, where it stands is kept, by boss and dimension,
 * so the board can mark its arena with the Works beam ({@link ReckoningNet}). A boss nobody has come near yet has no
 * place here, and the board says so rather than guessing. Places within {@link #SAME} blocks of one already kept are
 * the same arena.
 */
@EventBusSubscriber(modid = ExileFrontier.MOD_ID)
public final class ArenaIndex extends SavedData {
    private static final String NAME = "exile_frontier_arenas";
    /** Two sightings this near are one arena (a boss that wandered from its centre). */
    static final int SAME = 48;
    /** Most arenas kept per boss. */
    static final int MOST = 16;

    private final Map<ResourceLocation, List<GlobalPos>> seen = new HashMap<>();

    public static ArenaIndex get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(ArenaIndex::new, ArenaIndex::load, null), NAME);
    }

    /** A ladder boss came into the world: keep where it is. */
    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        ResourceLocation type = BuiltInRegistries.ENTITY_TYPE.getKey(e.getEntity().getType());
        for (BossLadder.Rung rung : BossLadder.rungs()) {
            if (rung.entity().equals(type)) {
                get(level.getServer()).saw(type, GlobalPos.of(level.dimension(), e.getEntity().blockPosition()));
                return;
            }
        }
    }

    void saw(ResourceLocation boss, GlobalPos at) {
        List<GlobalPos> list = seen.computeIfAbsent(boss, k -> new ArrayList<>());
        for (GlobalPos p : list) if (p.dimension().equals(at.dimension()) && p.pos().closerThan(at.pos(), SAME)) return;
        if (list.size() >= MOST) list.remove(0);
        list.add(at);
        setDirty();
    }

    /** The kept arena of {@code boss} nearest {@code from}: in the same dimension first, else the first kept anywhere. */
    public Optional<GlobalPos> nearest(ResourceLocation boss, GlobalPos from) {
        List<GlobalPos> list = seen.getOrDefault(boss, List.of());
        GlobalPos best = null;
        double bestD = Double.MAX_VALUE;
        for (GlobalPos p : list) {
            if (!p.dimension().equals(from.dimension())) continue;
            double d = p.pos().distSqr(from.pos());
            if (d < bestD) { bestD = d; best = p; }
        }
        return Optional.ofNullable(best != null ? best : list.isEmpty() ? null : list.get(0));
    }

    private static ArenaIndex load(CompoundTag tag, HolderLookup.Provider registries) {
        ArenaIndex out = new ArenaIndex();
        CompoundTag bosses = tag.getCompound("bosses");
        for (String key : bosses.getAllKeys()) {
            ResourceLocation boss = ResourceLocation.tryParse(key);
            if (boss == null) continue;
            List<GlobalPos> list = new ArrayList<>();
            for (Tag t : bosses.getList(key, Tag.TAG_COMPOUND)) {
                CompoundTag c = (CompoundTag) t;
                ResourceLocation dim = ResourceLocation.tryParse(c.getString("dim"));
                if (dim != null) list.add(GlobalPos.of(ResourceKey.create(Registries.DIMENSION, dim), BlockPos.of(c.getLong("at"))));
            }
            out.seen.put(boss, list);
        }
        return out;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        CompoundTag bosses = new CompoundTag();
        seen.forEach((boss, list) -> {
            ListTag l = new ListTag();
            for (GlobalPos p : list) {
                CompoundTag c = new CompoundTag();
                c.putString("dim", p.dimension().location().toString());
                c.putLong("at", p.pos().asLong());
                l.add(c);
            }
            bosses.put(boss.toString(), l);
        });
        tag.put("bosses", bosses);
        return tag;
    }
}
