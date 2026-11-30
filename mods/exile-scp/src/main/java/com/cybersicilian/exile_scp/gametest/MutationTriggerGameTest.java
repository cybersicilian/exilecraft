package com.cybersicilian.exile_scp.gametest;

import com.cybersicilian.exile_scp.ExileScp;
import com.cybersicilian.exile_scp.ScpRegistry;
import com.cybersicilian.exile_scp.carbuncle.CarbuncleEntity;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.commands.FillBiomeCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * What makes a specimen take a mutation where it spawns (#822): the fungal form in a lush cave (a biome trigger), the
 * tainted form on fouled ground (a ground trigger, {@code #exile_scp:tainted_ground}), the plain form elsewhere. Each
 * spawns the way a natural spawn does, through {@code finalizeSpawn}. The ground test needs a block in the tag, which
 * only Exile Core gives (tailings, garbage): run with {@code -PwithCore}; without Core it passes as skipped.
 */
@GameTestHolder(ExileScp.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MutationTriggerGameTest {
    private static final TagKey<Block> TAINTED_GROUND =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileScp.MOD_ID, "tainted_ground"));

    private MutationTriggerGameTest() {}

    /** A carbuncle spawned as a natural spawn on a floor of {@code floor}, with no ceiling over it. */
    private static CarbuncleEntity spawnOn(GameTestHelper h, Block floor) {
        CarbuncleGameTest.clear(h, 12); // no ceiling within its reach, so it stays on the floor
        for (int x = 0; x < 3; x++) for (int z = 0; z < 3; z++) h.setBlock(new BlockPos(x, 0, z), floor);
        CarbuncleEntity c = h.spawn(ScpRegistry.CARBUNCLE.get(), new Vec3(1.5, 1, 1.5));
        ServerLevel level = h.getLevel();
        c.finalizeSpawn(level, level.getCurrentDifficultyAt(c.blockPosition()), MobSpawnType.NATURAL, null);
        return c;
    }

    @GameTest(template = "specimen_cell")
    public static void aLushCaveGivesTheFungalForm(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos from = h.absolutePos(new BlockPos(0, 0, 0));
        BlockPos to = h.absolutePos(new BlockPos(2, 2, 2));
        Holder<Biome> before = level.getBiome(from);
        Holder<Biome> lush = level.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(Biomes.LUSH_CAVES);
        FillBiomeCommand.fill(level, from, to, lush);
        try {
            CarbuncleEntity c = spawnOn(h, Blocks.MOSS_BLOCK);
            if (!"exile_scp:fungal".equals(c.mutationId())) {
                h.fail("a carbuncle spawned in a lush cave should be fungal, was '" + c.mutationId() + "'");
                return;
            }
        } finally {
            FillBiomeCommand.fill(level, from, to, before);
        }
        h.succeed();
    }

    @GameTest(template = "specimen_cell")
    public static void fouledGroundGivesTheTaintedForm(GameTestHelper h) {
        Optional<Block> fouled = BuiltInRegistries.BLOCK.getTag(TAINTED_GROUND)
                .flatMap(set -> set.stream().findFirst()).map(Holder::value);
        if (fouled.isEmpty()) {
            h.succeed(); // skipped: no block in #exile_scp:tainted_ground without Exile Core
            return;
        }
        CarbuncleEntity c = spawnOn(h, fouled.get());
        if (!"exile_scp:tainted".equals(c.mutationId())) {
            h.fail("a carbuncle spawned on " + fouled.get() + " should be tainted, was '" + c.mutationId() + "'");
            return;
        }
        h.succeed();
    }

    @GameTest(template = "specimen_cell")
    public static void plainStoneGivesThePlainForm(GameTestHelper h) {
        CarbuncleEntity c = spawnOn(h, Blocks.STONE);
        if (!c.mutationId().isEmpty()) {
            h.fail("a carbuncle on plain stone outside any mutation's biome should be plain, was '" + c.mutationId() + "'");
            return;
        }
        h.succeed();
    }
}
