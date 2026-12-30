package com.cybersicilian.exile_genomics;

import com.cybersicilian.exile.rules.genome.AllelePair;
import com.cybersicilian.exile.rules.genome.GeneSet;
import com.cybersicilian.exile.rules.genome.Genome;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Farming's breeder perks and its level-99 unlock, on the hooks {@link CropPerks} and {@link CropHarvest} use (#1015).
 * In the genomics package so the package-private hooks stay closed; the player checks ({@link CropPerks#backcrosses},
 * {@link CropPerks#keepsLines}) are one line each and are left to play.
 */
@GameTestHolder(ExileGenomics.MODID)
@PrefixGameTestTemplate(false)
public final class BreederPerksGameTest {
    private static final String WHEAT = "minecraft:wheat";

    private BreederPerksGameTest() {}

    static Genome line(String yield, String growth, String hardiness, String flavor) {
        return new Genome(WHEAT, Map.of("yield", AllelePair.twice(yield), "growth", AllelePair.twice(growth),
                "hardiness", AllelePair.twice(hardiness), "flavor", AllelePair.twice(flavor)));
    }

    static final Genome GOLD = line("bountiful", "steady", "tender", "bland");
    static final Genome SWIFT = line("fair", "brisk", "frost_hardy", "savoury");
    static final Genome HYBRID = new Genome(WHEAT, Map.of("yield", AllelePair.of("bountiful", "fair"),
            "growth", AllelePair.of("steady", "brisk"), "hardiness", AllelePair.of("tender", "frost_hardy"),
            "flavor", AllelePair.of("bland", "savoury")));

    static GeneSet set(GameTestHelper h) {
        Optional<GeneSet> s = CropGenetics.set(h.getLevel());
        if (s.isEmpty()) throw new AssertionError("no exile_genomics:crop kind in the data");
        return s.get();
    }

    /** Sixteen seeds of {@code crop} with {@code father} as its only donor, under {@code hands}. */
    static List<Genome> seeds(GameTestHelper h, Genome crop, Genome father, CropHarvest.Hands hands) {
        CropHarvest.Result r = CropHarvest.harvest(set(h), crop, true, false, Items.WHEAT_SEEDS, List.of(father),
                List.of(new ItemStack(Items.WHEAT_SEEDS, 16)), h.getLevel().random, hands);
        List<Genome> out = new java.util.ArrayList<>();
        for (ItemStack s : r.loot()) {
            if (!s.is(Items.WHEAT_SEEDS)) continue;
            Genome g = CropGenetics.seedGenome(s).orElseThrow(() -> new AssertionError("a seed without genes"));
            for (int i = 0; i < s.getCount(); i++) out.add(g);
        }
        if (out.size() != 16) throw new AssertionError("expected 16 seeds, got " + out.size());
        return out;
    }

    static boolean all(List<Genome> seeds, Genome g) {
        return seeds.stream().allMatch(s -> s.genes().equals(g.genes()));
    }

    /** A ripe wheat on farmland at relative {@code at}, with {@code genome} recorded; its absolute position. */
    static BlockPos ripe(GameTestHelper h, BlockPos at, Genome genome) {
        h.setBlock(at.below(), Blocks.FARMLAND);
        CropBlock crop = (CropBlock) Blocks.WHEAT;
        h.setBlock(at, crop.getStateForAge(crop.getMaxAge()));
        BlockPos abs = h.absolutePos(at);
        PlantedGenes.put(h.getLevel(), abs, genome);
        return abs;
    }

    @GameTest(template = "empty")
    public static void backcrossGivesTheTrueParentsLine(GameTestHelper h) {
        if (!all(seeds(h, HYBRID, GOLD, new CropHarvest.Hands(true, false)), GOLD)) {
            h.fail("under Backcross every seed of a hybrid by its true-bred parent should be that parent's line");
            return;
        }
        if (all(seeds(h, HYBRID, GOLD, CropHarvest.Hands.OPEN), GOLD)) {
            h.fail("without Backcross the cross should segregate");
            return;
        }
        if (all(seeds(h, GOLD, HYBRID, new CropHarvest.Hands(true, false)), GOLD)) {
            h.fail("a true-bred crop by a hybrid father is no backcross: its seed should segregate");
            return;
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aDeliberateLockSurvivesBackcrossAndLineKeeping(GameTestHelper h) {
        Genome locked = HYBRID.lock("growth");
        var offspring = seeds(h, locked, GOLD.named("Gold"), new CropHarvest.Hands(true, false));
        for (Genome child : offspring) {
            h.assertTrue(child.locked().equals(locked.locked()) && child.line().isEmpty(), "Retain lock and retire mismatched name");
            h.assertTrue(child.genes().get("growth").equals(HYBRID.genes().get("growth")), "Locked pair");
            h.assertTrue(child.genes().get("yield").equals(GOLD.genes().get("yield")), "Rest of backcross");
        }
        for (Genome child : seeds(h, HYBRID, locked, new CropHarvest.Hands(false, true)))
            h.assertTrue(child.locked().equals(locked.locked()), "The donor lock survives a same-line harvest");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aLineKeeperKeepsAHybridField(GameTestHelper h) {
        CropHarvest.Hands keeper = new CropHarvest.Hands(false, true);
        if (!all(seeds(h, HYBRID, HYBRID, keeper), HYBRID)) {
            h.fail("at Farming 99 a hybrid pollinated by its own genome should give seed of that hybrid");
            return;
        }
        if (all(seeds(h, HYBRID, HYBRID, CropHarvest.Hands.OPEN), HYBRID)) {
            h.fail("below Farming 99 a hybrid's own seed should segregate");
            return;
        }
        if (all(seeds(h, HYBRID, GOLD, keeper), HYBRID)) {
            h.fail("a line keeper's cross with another line should still cross");
            return;
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void brushedPollenIsTheOnlyFather(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos a = ripe(h, new BlockPos(1, 2, 1), GOLD);
        ripe(h, new BlockPos(2, 2, 1), SWIFT);
        if (!CropPerks.fathers(level, a, level.getBlockState(a)).equals(List.of(SWIFT))) {
            h.fail("unbrushed, the crop's father should be its neighbour");
            return;
        }
        PlantedGenes.pollinate(level, a, HYBRID);
        if (!CropPerks.fathers(level, a, level.getBlockState(a)).equals(List.of(HYBRID))) {
            h.fail("brushed pollen should be the crop's only father");
            return;
        }
        PlantedGenes.clearPollen(level, a);
        if (!CropPerks.fathers(level, a, level.getBlockState(a)).equals(List.of(SWIFT))) {
            h.fail("after one harvest the neighbour should father the crop again");
            return;
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void seedSavingFindsTheRowsBestPlant(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos first = ripe(h, new BlockPos(1, 2, 1), SWIFT);
        ripe(h, new BlockPos(2, 2, 1), SWIFT);
        ripe(h, new BlockPos(3, 2, 1), GOLD);
        ripe(h, new BlockPos(4, 2, 1), SWIFT);
        Optional<Genome> best = CropPerks.bestOfRow(level, first, level.getBlockState(first), set(h));
        if (best.isEmpty() || !best.get().genes().equals(GOLD.genes())) {
            h.fail("the row's best plant should be the bountiful line, got " + best);
            return;
        }
        h.succeed();
    }
}
