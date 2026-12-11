package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile.rules.wild.RegionalPopulations;
import com.cybersicilian.exile.rules.wild.RegionalPopulations.Abundance;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.bestiary.Bestiary;
import com.cybersicilian.exile_core.bestiary.BestiaryView;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Headless checks for regional wild animal populations (#3341). */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class AnimalPopulationsGameTest {
    private static final ResourceLocation COW = BuiltInRegistries.ENTITY_TYPE.getKey(EntityType.COW);
    private static final ResourceLocation SHEEP = BuiltInRegistries.ENTITY_TYPE.getKey(EntityType.SHEEP);
    private static final ResourceLocation PIG = BuiltInRegistries.ENTITY_TYPE.getKey(EntityType.PIG);

    private AnimalPopulationsGameTest() {}

    /** Killing N wild cows thins their regional spawn weight, hunting them out blocks spawns, and the Bestiary reads the word. */
    @GameTest(template = "empty")
    public static void killsThinSpawnWeightAndBestiaryReadsWord(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos rel = new BlockPos(0, 1, 0);
        BlockPos at = h.absolutePos(rel);
        AnimalPopulations.resetRegion(level, at, COW);
        AnimalPopulations.resetRegion(level, at, SHEEP);

        ServerPlayer reader = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "pop-reader"));
        reader.setPos(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        Bestiary.study(reader, COW, 1);

        if (AnimalPopulations.spawnWeight(level, at, COW) != 1.0) {
            h.fail("Fresh region should start at full spawn weight");
            return;
        }
        String startWord = pageWord(reader, COW);
        if (!"plenty".equals(startWord)) {
            h.fail("Expected Bestiary local abundance 'plenty', got '" + startWord + "'");
            return;
        }

        int kills = 6;
        for (int i = 0; i < kills; i++) {
            Cow cow = h.spawn(EntityType.COW, rel);
            cow.hurt(level.damageSources().generic(), 1000f);
        }
        h.runAfterDelay(2, () -> {
            double thinned = AnimalPopulations.spawnWeight(level, at, COW);
            if (!(thinned > 0.0 && thinned < 1.0)) {
                AnimalPopulations.resetRegion(level, at, COW);
                h.fail("Killing " + kills + " cows should lower spawn weight into (0, 1), got " + thinned);
                return;
            }
            if (AnimalPopulations.abundance(level, at, COW) != Abundance.THINNING) {
                AnimalPopulations.resetRegion(level, at, COW);
                h.fail("Expected thinning abundance after " + kills + " kills, got " + AnimalPopulations.abundance(level, at, COW));
                return;
            }
            if (!"thinning".equals(pageWord(reader, COW))) {
                AnimalPopulations.resetRegion(level, at, COW);
                h.fail("Bestiary page did not update to 'thinning', got '" + pageWord(reader, COW) + "'");
                return;
            }
            if (AnimalPopulations.spawnWeight(level, at, SHEEP) != 1.0) {
                AnimalPopulations.resetRegion(level, at, COW);
                h.fail("Killing cows should not thin sheep in the same region");
                return;
            }
            // Hunt the rest out completely.
            int rest = (int) RegionalPopulations.DEFAULT_CAPACITY - kills;
            for (int i = 0; i < rest; i++) {
                Cow cow = h.spawn(EntityType.COW, rel);
                cow.hurt(level.damageSources().generic(), 1000f);
            }
            h.runAfterDelay(2, () -> {
                try {
                    if (AnimalPopulations.spawnWeight(level, at, COW) != 0.0) {
                        h.fail("Hunted-out cows should have 0 spawn weight");
                        return;
                    }
                    if (AnimalPopulations.allowsNaturalSpawn(level, at, COW, 0.0)) {
                        h.fail("Hunted-out cows should not be allowed to spawn naturally");
                        return;
                    }
                    if (!"gone".equals(pageWord(reader, COW))) {
                        h.fail("Bestiary page did not report 'gone', got '" + pageWord(reader, COW) + "'");
                        return;
                    }
                    h.succeed();
                } finally {
                    AnimalPopulations.resetRegion(level, at, COW);
                }
            });
        });
    }

    /** Advancing days regrows a depleted population according to the region's outdoor climate. */
    @GameTest(template = "empty")
    public static void daysRegrowDepletedPopulation(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos at = h.absolutePos(new BlockPos(0, 1, 0));
        AnimalPopulations.resetRegion(level, at, PIG);
        long was = level.getDayTime();
        try {
            for (int i = 0; i < 14; i++) AnimalPopulations.recordKill(level, at, PIG);
            double scarceCount = AnimalPopulations.count(level, at, PIG);
            if (AnimalPopulations.abundance(level, at, PIG) != Abundance.SCARCE) {
                h.fail("Expected scarce after 14 kills, got " + AnimalPopulations.abundance(level, at, PIG));
                return;
            }
            level.setDayTime(was + 24000L * 6);
            double recovered = AnimalPopulations.count(level, at, PIG);
            if (!(recovered > scarceCount)) {
                h.fail("Population did not regrow after 6 days (" + scarceCount + " -> " + recovered + ")");
                return;
            }
            h.succeed();
        } finally {
            level.setDayTime(was);
            AnimalPopulations.resetRegion(level, at, PIG);
        }
    }

    private static String pageWord(ServerPlayer p, ResourceLocation entity) {
        String id = entity.toString();
        return Bestiary.view(p).pages().stream().filter(pg -> pg.entity().equals(id))
                .map(BestiaryView.Page::abundance).findFirst().orElse("");
    }
}
