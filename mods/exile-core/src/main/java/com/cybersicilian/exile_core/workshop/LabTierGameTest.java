package com.cybersicilian.exile_core.workshop;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.crafting.BenchTierGameTest;
import com.cybersicilian.exile_core.crafting.tier.StationTiers;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.gametest.Arena;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The lab's ladder (#2133, exile/station_ladders/lab.json): a Chemist's bench stands at tier 1 alone, at tier 2 with a
 * retort and a cupel hearth in its own room, at tier 3 with the electrolysis cell there too (the Act 3 cell, #2294) and
 * at tier 4 with a vent besides (only where a vent mod is loaded); with the door open it is tier 1 again. A batch a chemist at
 * Chemistry 70 works there comes out at that tier's grade ({@link Batch#grade}), which sets its chance of one more.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class LabTierGameTest {
    private static final BlockPos BENCH = BenchTierGameTest.BENCH;
    private static final TagKey<Block> VENT =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "workshop/lab/vent"));

    private LabTierGameTest() {}

    @GameTest(template = "empty", setupTicks = 1)
    public static void aBatchsTierRisesWithItsRoomAndParts(GameTestHelper h) {
        Arena.whenLoaded(h, BlockPos.ZERO, new BlockPos(6, 6, 6), () -> {
            BenchTierGameTest.room(h);
            h.setBlock(BENCH, Workshops.CHEMISTS_BENCH.get().defaultBlockState());
            ServerPlayer chemist = MockPlayers.join(h, "chemist");
            try {
                chemist.setGameMode(GameType.CREATIVE);   // works the bench as built, whatever their act
                Skill chemistry = Skill.named("chemistry");
                while (ExileXp.of(chemist).level(chemistry) < 70) ExileXp.grantLevel(chemist, chemistry);
                expectTier(h, chemist, 1, ForgeQuality.PLAIN, "a bare Chemist's bench in its lab");
                h.setBlock(BENCH.east(), Workshops.RETORT.get().defaultBlockState());
                expectTier(h, chemist, 1, ForgeQuality.PLAIN, "a retort without a cupel hearth");
                h.setBlock(BENCH.west(), Workshops.CUPEL_HEARTH.get().defaultBlockState());
                expectTier(h, chemist, 2, ForgeQuality.FINE, "a retort and a cupel hearth in its lab");
                h.setBlock(BENCH.south(), Workshops.ELECTROLYSIS_CELL.get().defaultBlockState());
                expectTier(h, chemist, 3, ForgeQuality.SUPERIOR, "a lab with an electrolysis cell");
                Optional<Block> vent = BuiltInRegistries.BLOCK.getTag(VENT).flatMap(t -> t.stream().findFirst()).map(Holder::value);
                if (vent.isPresent()) {
                    h.setBlock(BENCH.north(), vent.get());
                    expectTier(h, chemist, 4, ForgeQuality.MASTERWORK, "a vented lab with an electrolysis cell");
                } else {
                    ExileCore.LOGGER.info("LabTierGameTest: no vent block is loaded; tier 4 is skipped");
                }
                h.setBlock(new BlockPos(3, 2, 0), Blocks.AIR);   // the door out: no longer the lab's own room
                h.setBlock(new BlockPos(3, 3, 0), Blocks.AIR);
                expectTier(h, chemist, 1, ForgeQuality.PLAIN, "the same lab with its door open");
                h.succeed();
            } finally {
                MockPlayers.leave(chemist);
            }
        });
    }

    private static void expectTier(GameTestHelper h, ServerPlayer chemist, int tier, ForgeQuality grade, String what) {
        BlockPos at = h.absolutePos(BENCH);
        StationTiers.forget(h.getLevel(), at);
        int built = StationTiers.at(h.getLevel(), at, BuiltInRegistries.BLOCK.getKey(Workshops.CHEMISTS_BENCH.get()))
                .map(StationTiers.Standing::built).orElse(0);
        ForgeQuality got = Batch.grade(h.getLevel(), at, chemist);
        if (built != tier || got != grade) {
            throw new GameTestAssertException(what + ": stands at tier " + tier + " grading " + grade + ", not tier "
                    + built + " grading " + got);
        }
    }
}
