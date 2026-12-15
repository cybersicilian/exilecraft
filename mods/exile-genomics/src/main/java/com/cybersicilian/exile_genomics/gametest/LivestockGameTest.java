package com.cybersicilian.exile_genomics.gametest;

import com.cybersicilian.exile.rules.genome.AllelePair;
import com.cybersicilian.exile.rules.genome.GeneSet;
import com.cybersicilian.exile.rules.genome.Genome;
import com.cybersicilian.exile_genomics.ExileGenomics;
import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile_genomics.LivestockGenetics;
import com.cybersicilian.exile_genomics.LivestockTraits;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.animal.Cow;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Livestock on the genome in a real level (#316): the hooks, not the rules (those are GenomeTest in libs/exile-rules).
 * A cow rolls genes when it appears; two true-bred cows give a calf that carries one allele of each; a bountiful cow
 * drops more by its yield stat; temper changes its goals; hardiness spares it a cold place's toll; and livestock that
 * breed by themselves outside a herded pen are refused.
 */
@GameTestHolder(ExileGenomics.MODID)
@PrefixGameTestTemplate(false)
public final class LivestockGameTest {
    private LivestockGameTest() {}

    static GeneSet set(GameTestHelper h) {
        Optional<GeneSet> s = LivestockGenetics.set(h.getLevel().registryAccess());
        if (s.isEmpty()) throw new AssertionError("no exile_genomics:livestock kind in the data");
        return s.get();
    }

    static Genome line(String yield, String fertility) {
        return line(yield, fertility, "calm", "tender");
    }

    static Genome line(String yield, String fertility, String temper, String hardiness) {
        return new Genome("minecraft:cow", Map.of("yield", AllelePair.twice(yield), "fertility", AllelePair.twice(fertility),
                "temper", AllelePair.twice(temper), "hardiness", AllelePair.twice(hardiness), "coat", AllelePair.twice("plain")));
    }

    @GameTest(template = "empty")
    public static void aCowRollsGenesWhenItAppears(GameTestHelper h) {
        set(h);
        Cow cow = h.spawn(EntityType.COW, new BlockPos(1, 2, 1));
        h.succeedWhen(() -> {
            Genome g = LivestockGenetics.stored(cow).orElseThrow(() -> new AssertionError("the cow has no genes"));
            h.assertTrue(g.species().equals("minecraft:cow"), "species is " + g.species());
            h.assertTrue(g.genes().keySet().containsAll(java.util.List.of("yield", "fertility", "temper", "hardiness", "coat")),
                    "genes are " + g.genes().keySet());
        });
    }

    @GameTest(template = "empty")
    public static void aCalfTakesOneAlleleFromEachParent(GameTestHelper h) {
        GeneSet set = set(h);
        Cow mother = h.spawn(EntityType.COW, new BlockPos(1, 2, 1));
        Cow father = h.spawn(EntityType.COW, new BlockPos(2, 2, 1));
        LivestockGenetics.put(mother, line("bountiful", "fecund"));
        LivestockGenetics.put(father, line("meagre", "average"));
        Cow calf = EntityType.COW.create(h.getLevel());
        if (calf == null) throw new AssertionError("no calf");
        Genome g = LivestockGenetics.bred(h.getLevel(), mother, father, calf, 0).orElseThrow(() -> new AssertionError("no cross"));
        h.assertTrue(set.pair(g, set.gene("yield").orElseThrow()).equals(AllelePair.of("bountiful", "meagre")),
                "yield is " + g.genes().get("yield"));
        h.assertTrue(set.has(g, LivestockGenetics.TWINS), "a calf carrying fecund shows it (dominant)");
        h.assertTrue(LivestockGenetics.stored(calf).isPresent(), "the calf's genes are recorded on it");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void bountifulYieldsMoreAndMeagreLess(GameTestHelper h) {
        GeneSet set = set(h);
        h.assertTrue(set.stat(line("bountiful", "average"), LivestockGenetics.YIELD) > 1.4, "bountiful yields half again");
        h.assertTrue(set.stat(line("meagre", "average"), LivestockGenetics.YIELD) < 0.8, "meagre yields three quarters");
        h.assertTrue(Math.abs(set.stat(line("fair", "average"), LivestockGenetics.YIELD) - 1) < 1e-6, "fair yields as vanilla");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aSkittishCowShiesAndADocileOneNeverBolts(GameTestHelper h) {
        GeneSet set = set(h);
        Cow shy = h.spawn(EntityType.COW, new BlockPos(1, 2, 1));
        Cow tame = h.spawn(EntityType.COW, new BlockPos(2, 2, 1));
        LivestockTraits.temper(shy, set, line("fair", "average", "skittish", "tender"));
        LivestockTraits.temper(tame, set, line("fair", "average", "docile", "tender"));
        h.assertTrue(shy.goalSelector.getAvailableGoals().stream().anyMatch(w -> w.getGoal() instanceof AvoidEntityGoal<?>),
                "a skittish cow shies from players");
        h.assertFalse(tame.goalSelector.getAvailableGoals().stream().anyMatch(w -> w.getGoal() instanceof PanicGoal),
                "a docile cow never bolts");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aFrostHardyCowKeepsItsYieldInTheCold(GameTestHelper h) {
        GeneSet set = set(h);
        double tender = LivestockTraits.climate(RoomClimate.Warmth.COLD, RoomClimate.Wetness.NORMAL, set, line("fair", "average"));
        double hardy = LivestockTraits.climate(RoomClimate.Warmth.COLD, RoomClimate.Wetness.NORMAL, set,
                line("fair", "average", "calm", "frost_hardy"));
        h.assertTrue(Math.abs(tender - LivestockTraits.EXPOSED) < 1e-6, "a tender cow yields less in the cold: " + tender);
        h.assertTrue(Math.abs(hardy - 1) < 1e-6, "a frost-hardy one yields in full: " + hardy);
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aRoofSparesTheColdAndWaterSparesTheDry(GameTestHelper h) {
        GeneSet set = set(h);
        Genome tender = line("fair", "average");
        double roofed = LivestockTraits.climate(RoomClimate.Warmth.FREEZING, RoomClimate.Wetness.DRY, set, tender, true, false);
        double kept = LivestockTraits.climate(RoomClimate.Warmth.FREEZING, RoomClimate.Wetness.DRY, set, tender, true, true);
        double out = LivestockTraits.climate(RoomClimate.Warmth.FREEZING, RoomClimate.Wetness.DRY, set, tender, false, false);
        h.assertTrue(Math.abs(out - LivestockTraits.EXPOSED * LivestockTraits.EXPOSED) < 1e-6, "left out in a cold dry place: " + out);
        h.assertTrue(Math.abs(roofed - LivestockTraits.EXPOSED) < 1e-6, "a roof spares the cold but not the dry: " + roofed);
        h.assertTrue(Math.abs(kept - 1) < 1e-6, "roofed and watered, it yields in full: " + kept);
        h.succeed();
    }

    @GameTest(template = "empty", skyAccess = true)
    public static void aPenHasRoomForEightAndWaterIsFoundNearby(GameTestHelper h) {
        Cow first = h.spawn(EntityType.COW, new BlockPos(1, 2, 1));
        first.setNoAi(true);
        for (int i = 0; i < LivestockTraits.PEN_ROOM - 1; i++) h.spawn(EntityType.COW, new BlockPos(1 + i % 3, 2, 1 + i / 3)).setNoAi(true);
        h.assertFalse(LivestockTraits.crowded(h.getLevel(), first), "eight cows fit a pen");
        h.spawn(EntityType.COW, new BlockPos(2, 2, 2)).setNoAi(true);
        h.assertTrue(LivestockTraits.crowded(h.getLevel(), first), "a ninth cow crowds it");
        BlockPos at = h.absolutePos(new BlockPos(1, 2, 1));
        h.assertTrue(!LivestockTraits.sheltered(h.getLevel(), at), "under the open sky is no shelter");
        h.setBlock(new BlockPos(1, 4, 1), net.minecraft.world.level.block.Blocks.OAK_PLANKS);
        h.assertTrue(LivestockTraits.sheltered(h.getLevel(), at), "a roof overhead is shelter");
        h.assertFalse(LivestockTraits.watered(h.getLevel(), at), "no water yet");
        h.setBlock(new BlockPos(3, 2, 3), net.minecraft.world.level.block.Blocks.WATER);
        h.assertTrue(LivestockTraits.watered(h.getLevel(), at), "water three blocks off is in reach");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void selfBreedingOutsideAHerdedPenIsRefused(GameTestHelper h) {
        Cow a = h.spawn(EntityType.COW, new BlockPos(1, 2, 1));
        Cow b = h.spawn(EntityType.COW, new BlockPos(2, 2, 1));
        Cow calf = EntityType.COW.create(h.getLevel());
        BabyEntitySpawnEvent e = NeoForge.EVENT_BUS.post(new BabyEntitySpawnEvent(a, b, calf));
        h.assertTrue(e.isCanceled(), "two cows with no trough and no herder near breed only by a player's hand");
        h.succeed();
    }
}
