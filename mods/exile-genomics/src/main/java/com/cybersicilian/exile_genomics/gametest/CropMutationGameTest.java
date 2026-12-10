package com.cybersicilian.exile_genomics.gametest;

import com.cybersicilian.exile.rules.genome.GeneSet;
import com.cybersicilian.exile.rules.genome.Genome;
import com.cybersicilian.exile.rules.genome.Mutation;
import com.cybersicilian.exile.rules.genome.MutationLuck;
import com.cybersicilian.exile_genomics.CropGenetics;
import com.cybersicilian.exile_genomics.CropMutations;
import com.cybersicilian.exile_genomics.ExileGenomics;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Crop mutations in a real level (#1013): wheat beside beetroot on farmland, with a test-only table (wheat and beetroot
 * make potatoes on farmland), gives a potato carrying genes within {@link MutationLuck#worstCase} harvests; with a
 * condition that never holds, it gives none. The pack's own table (sorghum, quinoa) is data in the crop kind.
 */
@GameTestHolder(ExileGenomics.MODID)
@PrefixGameTestTemplate(false)
public final class CropMutationGameTest {
    private CropMutationGameTest() {}

    private static final double CHANCE = 0.25;

    private static Optional<ItemStack> harvestUntil(GameTestHelper h, Mutation m, int tries) {
        GeneSet set = CropGenomicsGameTest.set(h);
        Genome wheat = CropGenomicsGameTest.line("minecraft:wheat", "bountiful", "steady", "tender");
        BlockPos a = CropGenomicsGameTest.ripe(h, new BlockPos(1, 2, 1), Blocks.WHEAT, wheat);
        CropGenomicsGameTest.ripe(h, new BlockPos(2, 2, 1), Blocks.BEETROOTS,
                CropGenomicsGameTest.line("minecraft:beetroots", "fair", "brisk", "frost_hardy"));
        CropMutations.setFailures(h.getLevel(), a, m, 0);
        for (int i = 0; i < tries; i++) {
            Optional<ItemStack> got = CropMutations.roll(h.getLevel(), a, set, wheat, List.of(m),
                    CropGenetics.random(h.getLevel().random));
            if (got.isPresent()) return got;
        }
        return Optional.empty();
    }

    @GameTest(template = "empty")
    public static void twoSpeciesWithConditionsMetMutateWithinTheFloor(GameTestHelper h) {
        Mutation m = new Mutation("minecraft:wheat", "minecraft:beetroots", "minecraft:potatoes", CHANCE,
                List.of("soil:minecraft:farmland"));
        Optional<ItemStack> got = harvestUntil(h, m, MutationLuck.worstCase(CHANCE));
        if (got.isEmpty()) { h.fail("no mutant in " + MutationLuck.worstCase(CHANCE) + " harvests"); return; }
        if (!got.get().is(Items.POTATO)) { h.fail("the mutant should be a potato, got " + got.get()); return; }
        Optional<Genome> g = CropGenetics.seedGenome(got.get());
        if (g.isEmpty() || !g.get().species().equals("minecraft:potatoes")) { h.fail("the mutant should carry potato genes, got " + g); return; }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void anUnmetConditionNeverMutates(GameTestHelper h) {
        Mutation m = new Mutation("minecraft:wheat", "minecraft:beetroots", "minecraft:potatoes", CHANCE,
                List.of("soil:minecraft:farmland", "warmth:never"));
        Optional<ItemStack> got = harvestUntil(h, m, MutationLuck.worstCase(CHANCE) * 3);
        if (got.isPresent()) h.fail("a condition unmet should give no mutant, got " + got.get());
        else h.succeed();
    }
}
