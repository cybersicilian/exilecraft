package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CommonsTowns;
import com.cybersicilian.exile_core.world.gen.HouseholdSite;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * A lone generated home gets its household (#3623): any structure piece that is a {@link HouseholdSite} (an Aviari
 * loft on a Welkin island is the first) is founded the first time its start chunk loads, as a settlement is
 * ({@link SettlementFounding}). It joins the town in reach or founds a steading there, the town's folk are the
 * site's people if it has none yet, and its settlers start where the site says. Founded once, kept in
 * {@link TownBuilds}; without Commons nobody comes.
 */
@EventBusSubscriber(modid = ExileCommand.MODID)
public final class HouseholdFounding {
    private record Waiting(ResourceKey<Level> dimension, long chunk, HouseholdSite.Household home) {
    }

    private static final Deque<Waiting> QUEUE = new ArrayDeque<>();

    private HouseholdFounding() {
    }

    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load e) {
        if (e.getLevel().isClientSide() || !(e.getChunk() instanceof LevelChunk chunk) || !(e.getLevel() instanceof ServerLevel level)) return;
        for (StructureStart start : chunk.getAllStarts().values()) {
            if (!start.isValid()) continue;
            for (StructurePiece p : start.getPieces()) {
                if (!(p instanceof HouseholdSite site)) continue;
                Optional<HouseholdSite.Household> home = site.household();
                if (home.isEmpty()) continue;
                synchronized (QUEUE) {
                    QUEUE.add(new Waiting(level.dimension(), chunk.getPos().toLong(), home.get()));
                }
            }
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post e) {
        Waiting w;
        synchronized (QUEUE) {
            w = QUEUE.poll();
        }
        if (w == null) return;
        ServerLevel level = e.getServer().getLevel(w.dimension());
        if (level != null) found(level, w.chunk(), w.home());
    }

    /** The key a household's start is kept under in the founded book: apart from a settlement start in the same chunk. */
    static long key(long chunk) {
        return ~chunk;
    }

    static void found(ServerLevel level, long chunk, HouseholdSite.Household home) {
        if (!ModList.get().isLoaded("exile_commons") || !TownBuilds.get(level).found(key(chunk))) return;
        Optional<UUID> id = CommonsTowns.townFor(level, home.at(), false);
        if (id.isEmpty()) return;
        TownBuilds.Town town = TownBuilds.get(level).town(id.get());
        if (town.size == null) town.size = Settlements.Size.STEADING;
        TownBuilds.get(level).setDirty();
        CommonsTowns.people(level, id.get(), Map.of(home.people(), 1), home.people());
        String village = BuiltInRegistries.VILLAGER_TYPE.getKey(VillagerType.byBiome(level.getBiome(home.at()))).getPath();
        for (int i = 0; i < home.settlers(); i++) CommonsTowns.settle(level, home.at(), null, village);
    }
}
