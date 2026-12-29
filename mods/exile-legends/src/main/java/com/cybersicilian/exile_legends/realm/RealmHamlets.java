package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile_commons.town.PlaceNamer;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_legends.ExileLegends;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import com.cybersicilian.exile.rules.realm.model.Site;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Raises the hamlets the world turn founded (docs/realms.md R4 step 2): once a hamlet's chunk and the eight round it
 * are loaded, it becomes a Commons town of a few settlers round a campfire, and grows by Commons' rules from there.
 * Nothing loads a chunk for it. A hamlet whose ground a town already holds joins that town instead. A settlement of the
 * history planned here because a character took it as home keeps the history's name and folk.
 */
final class RealmHamlets {
    /** Ticks between looks: the list is a few hamlets long. */
    private static final int EVERY = 40;
    private static final int SETTLERS = 3;

    private RealmHamlets() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener((LevelTickEvent.Post e) -> {
            if (e.getLevel() instanceof ServerLevel level && level == level.getServer().overworld()
                    && level.getGameTime() % EVERY == 0) look(level);
        });
    }

    private static void look(ServerLevel level) {
        RealmData data = RealmData.get(level.getServer());
        for (RealmData.Hamlet h : data.hamlets()) {
            if (!loaded(level, new ChunkPos(new BlockPos(h.x(), 0, h.z())))) continue;
            raise(level, h);
            data.raised(h);
        }
    }

    private static boolean loaded(ServerLevel level, ChunkPos c) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (!level.hasChunk(c.x + dx, c.z + dz)) return false;
            }
        }
        return true;
    }

    private static void raise(ServerLevel level, RealmData.Hamlet h) {
        SettlementData towns = SettlementData.get(level.getServer());
        BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(h.x(), 0, h.z()));
        if (towns.nearest(level, ground, SettlementData.TOWN_RADIUS * 2.0).isPresent()) {
            ExileLegends.LOG.info("The hamlet at {} joins the town already there", ground.toShortString());
            return;
        }
        List<String> taken = new ArrayList<>();
        towns.towns().forEach(t -> taken.add(t.settlement.name));
        // A settlement of the history (someone's home, RealmHomes) keeps its own name and folk.
        long seed = level.getSeed();
        Optional<Site> history = RealmHomes.site(level.getServer(), h.site());
        String name = history.map(s -> RealmHomes.name(seed, s)).filter(n -> !n.isEmpty())
                .orElseGet(() -> PlaceNamer.name(level, ground, taken));
        SettlementData.Town town = towns.found(level, ground, name);
        com.cybersicilian.exile_commons.world.TownShops.provision(level, town);
        history.ifPresent(s -> town.settlement.folk.addAll(RealmHomes.folk(seed, s)));
        for (int i = 0; i < SETTLERS; i++) {
            Townsperson settler = new Townsperson(UUID.randomUUID(), null);
            settler.spawnPending = true;   // Commons' daily step places them at the centre
            town.settlement.people.add(settler);
        }
        if (level.getBlockState(ground).canBeReplaced() && level.getBlockState(ground.below()).isSolid()) {
            level.setBlockAndUpdate(ground, Blocks.CAMPFIRE.defaultBlockState());
        }
        towns.setDirty();
        ExileLegends.LOG.info("A hamlet was raised at {}: {}", ground.toShortString(), town.settlement.name);
    }
}
