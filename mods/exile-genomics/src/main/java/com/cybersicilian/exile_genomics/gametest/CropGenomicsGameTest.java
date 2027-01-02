package com.cybersicilian.exile_genomics.gametest;

import com.cybersicilian.exile.rules.genome.AllelePair;
import com.cybersicilian.exile.rules.genome.GeneSet;
import com.cybersicilian.exile.rules.genome.Genome;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_genomics.CropGenetics;
import com.cybersicilian.exile_genomics.ExileGenomics;
import com.cybersicilian.exile_genomics.PlantedGenes;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Crop genetics in a real level (#54): the hooks, not the rules (those are GenomeTest in libs/exile-rules). Planting
 * a seed records its genes; two true-bred lines side by side give their hybrid; a clonal crop comes up as itself; a
 * frost-hardy crop tells Exile Core's frost rule so.
 */
@GameTestHolder(ExileGenomics.MODID)
@PrefixGameTestTemplate(false)
public final class CropGenomicsGameTest {
    private static final GameProfile PLANTER = new GameProfile(UUID.fromString("5eed5eed-0000-4000-8000-000000000054"), "[Planter]");

    private CropGenomicsGameTest() {}

    static Genome line(String species, String yield, String growth, String hardiness) {
        return line(species, yield, growth, hardiness, "bland");
    }

    /** A true-bred line in every gene, flavor (#1014) too. */
    static Genome line(String species, String yield, String growth, String hardiness, String flavor) {
        Genome line = new Genome(species, Map.of("yield", AllelePair.twice(yield), "growth", AllelePair.twice(growth),
                "hardiness", AllelePair.twice(hardiness), "flavor", AllelePair.twice(flavor)));
        return species.equals("minecraft:wheat") ? line.with("rib", AllelePair.twice("stiff")) : line;
    }

    static GeneSet set(GameTestHelper h) {
        Optional<GeneSet> s = CropGenetics.set(h.getLevel());
        if (s.isEmpty()) throw new AssertionError("no exile_genomics:crop kind in the data");
        return s.get();
    }

    /** A ripe crop of {@code block} on farmland at relative {@code at}, with {@code genome} recorded. */
    static BlockPos ripe(GameTestHelper h, BlockPos at, Block block, Genome genome) {
        h.setBlock(at.below(), Blocks.FARMLAND);
        CropBlock crop = (CropBlock) block;
        h.setBlock(at, crop.getStateForAge(crop.getMaxAge()));
        BlockPos abs = h.absolutePos(at);
        PlantedGenes.put(h.getLevel(), abs, genome);
        return abs;
    }

    static List<ItemStack> drops(GameTestHelper h, BlockPos abs) {
        ServerLevel level = h.getLevel();
        BlockState state = level.getBlockState(abs);
        return Block.getDrops(state, level, abs, null);
    }

    @GameTest(template = "empty")
    public static void aHarvestPermissionCheckDoesNotPlantTheHeldSeed(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Genome parent = line("minecraft:wheat", "bountiful", "steady", "tender");
        Genome held = line("minecraft:wheat", "meagre", "steady", "tender");
        BlockPos pos = ripe(h, new BlockPos(1, 2, 1), Blocks.WHEAT, parent);
        ServerPlayer p = FakePlayerFactory.get(level, PLANTER);
        ItemStack before = p.getMainHandItem();
        try {
            p.setItemInHand(InteractionHand.MAIN_HAND, CropGenetics.withGenome(new ItemStack(Items.WHEAT_SEEDS), held));
            var standing = net.neoforged.neoforge.common.util.BlockSnapshot.create(level.dimension(), level, pos);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(
                    new net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent(standing, level.getBlockState(pos.below()), p));
            h.assertTrue(PlantedGenes.get(level, pos).filter(parent::equals).isPresent(), "held seed replaced the parent");
        } finally {
            p.setItemInHand(InteractionHand.MAIN_HAND, before);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void plantingASeedRecordsItsGenes(GameTestHelper h) {
        Genome gold = line("minecraft:wheat", "bountiful", "steady", "tender");
        h.setBlock(new BlockPos(1, 1, 1), Blocks.FARMLAND);
        h.setBlock(new BlockPos(1, 2, 1), Blocks.AIR); // the empty template's ceiling is barrier
        ServerPlayer p = FakePlayerFactory.get(h.getLevel(), PLANTER);
        ItemStack seed = CropGenetics.withGenome(new ItemStack(Items.WHEAT_SEEDS, 4), gold);
        p.setItemInHand(InteractionHand.MAIN_HAND, seed);
        BlockPos soil = h.absolutePos(new BlockPos(1, 1, 1));
        seed.useOn(new UseOnContext(p, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(soil).add(0, 0.5, 0), Direction.UP, soil, false)));
        h.assertBlockPresent(Blocks.WHEAT, new BlockPos(1, 2, 1));
        Optional<Genome> stored = PlantedGenes.get(h.getLevel(), soil.above());
        if (stored.isEmpty() || !stored.get().genes().equals(gold.genes()))
            h.fail("planted wheat should carry the seed's genes, got " + stored);
        else h.succeed();
    }

    @GameTest(template = "empty")
    public static void twoTrueLinesSideBySideGiveTheirHybrid(GameTestHelper h) {
        GeneSet set = set(h);
        Genome gold = line("minecraft:wheat", "bountiful", "steady", "tender");
        Genome swift = line("minecraft:wheat", "fair", "brisk", "frost_hardy", "savoury");
        BlockPos a = ripe(h, new BlockPos(1, 2, 1), Blocks.WHEAT, gold);
        ripe(h, new BlockPos(2, 2, 1), Blocks.WHEAT, swift);
        Genome hybrid = new Genome("minecraft:wheat", Map.of("yield", AllelePair.of("bountiful", "fair"),
                "growth", AllelePair.of("steady", "brisk"), "hardiness", AllelePair.of("tender", "frost_hardy"),
                "flavor", AllelePair.of("bland", "savoury")));
        // Ripe wheat drops 0-3 bonus seeds, so harvest until some come (each time from the gold line again).
        int seeds = 0;
        for (int tries = 0; tries < 10 && seeds == 0; tries++) {
            PlantedGenes.put(h.getLevel(), a, gold);
            for (ItemStack s : drops(h, a)) {
                if (!s.is(Items.WHEAT_SEEDS)) continue;
                seeds += s.getCount();
                Optional<Genome> g = CropGenetics.seedGenome(s);
                if (g.isEmpty() || !g.get().genes().equals(hybrid.genes())) { h.fail("each seed should be the hybrid, got " + g); return; }
            }
        }
        if (seeds == 0) { h.fail("ripe wheat dropped no seed in ten harvests"); return; }
        if (set.heterozygosity(hybrid) != 1.0) { h.fail("the hybrid should be fully vigorous"); return; }
        if (!set.has(hybrid, CropGenetics.FROST_HARDY)) { h.fail("the hybrid should show the dominant frost hardiness"); return; }
        Optional<Genome> replant = PlantedGenes.get(h.getLevel(), a);
        if (replant.isEmpty() || !replant.get().genes().equals(hybrid.genes())) { h.fail("the crop left standing grows on from a seed, got " + replant); return; }
        h.succeed();
    }

    /** Geneweaver (#3037): a crop locked on yield, beside another line, gives seed that keeps its own yield and lock. */
    @GameTest(template = "empty")
    public static void aLockedGeneSurvivesTheCross(GameTestHelper h) {
        Genome locked = new Genome("minecraft:wheat", Map.of("yield", AllelePair.of("bountiful", "meagre"),
                "growth", AllelePair.twice("steady"), "hardiness", AllelePair.twice("tender"),
                "flavor", AllelePair.twice("bland"))).lock("yield");
        BlockPos a = ripe(h, new BlockPos(1, 2, 1), Blocks.WHEAT, locked);
        ripe(h, new BlockPos(2, 2, 1), Blocks.WHEAT, line("minecraft:wheat", "fair", "brisk", "frost_hardy"));
        int seeds = 0;
        for (int tries = 0; tries < 10 && seeds == 0; tries++) {
            PlantedGenes.put(h.getLevel(), a, locked);
            for (ItemStack s : drops(h, a)) {
                if (!s.is(Items.WHEAT_SEEDS)) continue;
                seeds += s.getCount();
                Optional<Genome> g = CropGenetics.seedGenome(s);
                if (g.isEmpty() || !AllelePair.of("bountiful", "meagre").equals(g.get().genes().get("yield"))
                        || !g.get().locked().equals(Optional.of("yield"))) {
                    h.fail("each seed should keep the locked yield pair and its lock, got " + g);
                    return;
                }
            }
        }
        if (seeds == 0) h.fail("ripe wheat dropped no seed in ten harvests");
        else h.succeed();
    }

    @GameTest(template = "empty")
    public static void aClonalCropComesUpAsItself(GameTestHelper h) {
        Genome spud = line("minecraft:potatoes", "bountiful", "brisk", "tender");
        BlockPos a = ripe(h, new BlockPos(1, 2, 1), Blocks.POTATOES, spud);
        ripe(h, new BlockPos(2, 2, 1), Blocks.POTATOES, line("minecraft:potatoes", "meagre", "sluggish", "frost_hardy"));
        for (ItemStack s : drops(h, a)) {
            if (!s.is(Items.POTATO)) continue;
            Optional<Genome> g = CropGenetics.seedGenome(s);
            if (g.isEmpty() || !g.get().genes().equals(spud.genes())) { h.fail("a potato should be a clone, got " + g); return; }
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void hardinessReachesCoresFieldRules(GameTestHelper h) {
        BlockPos hardy = ripe(h, new BlockPos(1, 2, 1), Blocks.WHEAT, line("minecraft:wheat", "fair", "steady", "frost_hardy"));
        BlockPos tender = ripe(h, new BlockPos(3, 2, 1), Blocks.WHEAT, line("minecraft:wheat", "fair", "steady", "tender"));
        BlockPos dry = ripe(h, new BlockPos(1, 2, 3), Blocks.WHEAT, line("minecraft:wheat", "fair", "steady", "drought_hardy"));
        ServerLevel level = h.getLevel();
        var traits = ExileServices.cropTraits();
        if (!traits.frostHardy(level, hardy, level.getBlockState(hardy))) { h.fail("frost-hardy wheat should read frost hardy"); return; }
        if (traits.frostHardy(level, tender, level.getBlockState(tender))) { h.fail("tender wheat should not read frost hardy"); return; }
        if (!traits.droughtHardy(level, dry, level.getBlockState(dry))) { h.fail("drought-hardy wheat should read drought hardy"); return; }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void unplantedSeedIsALandraceOfItsPlace(GameTestHelper h) {
        BlockPos at = new BlockPos(1, 2, 1);
        h.setBlock(at.below(), Blocks.FARMLAND);
        h.setBlock(at, Blocks.WHEAT.defaultBlockState());
        BlockPos abs = h.absolutePos(at);
        PlantedGenes.remove(h.getLevel(), abs);
        Optional<Genome> g = CropGenetics.genomeAt(h.getLevel(), abs, h.getLevel().getBlockState(abs));
        if (g.isEmpty() || g.get().genes().size() != set(h).genesFor("minecraft:wheat").size()) { h.fail("wheat with no record should roll a landrace, got " + g); return; }
        if (!PlantedGenes.get(h.getLevel(), abs).equals(g)) { h.fail("the landrace should be recorded"); return; }
        h.succeed();
    }
}
