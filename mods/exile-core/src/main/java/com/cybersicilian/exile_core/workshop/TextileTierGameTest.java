package com.cybersicilian.exile_core.workshop;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.crafting.BenchTierGameTest;
import com.cybersicilian.exile_core.crafting.tier.StationTiers;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.gametest.Arena;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The textile room's ladder (#2135, exile/station_ladders/textile.json): Chipped's loom table stands at tier 1 alone,
 * at tier 2 with a dye vat in its own room, at tier 3 with a sewing kit, a drying rack and a spinning wheel there too, and a loose Create
 * shaft besides leaves it at tier 3 (tier 4 is the formed power loom, #2300); with the door open it is tier 1 again. A pick a tailor at Tailoring 70 sends there comes out at
 * that tier's grade ({@link TextileRoom#grade}), which sets its chance of one more. Needs Chipped and Amendments
 * ({@code -PwithChipped -PwithAmendments}); tiers 3 and 4 also need Let's Do Furniture, Twilight Forest and Create.
 * Whatever is missing is logged and its tiers skipped.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class TextileTierGameTest {
    private static final BlockPos LOOM = BenchTierGameTest.BENCH;

    private TextileTierGameTest() {}

    private static Block block(String ns, String path) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath(ns, path));
    }

    @GameTest(template = "empty", setupTicks = 1)
    public static void theLoomsTierRisesWithItsRoomAndParts(GameTestHelper h) {
        Block loom = block("chipped", "loom_table"), vat = block("amendments", "dye_cauldron");
        if (loom == Blocks.AIR || vat == Blocks.AIR) {
            ExileCore.LOGGER.info("TextileTierGameTest: no loom table or dye vat without Chipped and Amendments; skipped");
            h.succeed();
            return;
        }
        Arena.whenLoaded(h, BlockPos.ZERO, new BlockPos(6, 6, 6), () -> {
            BenchTierGameTest.room(h);
            h.setBlock(LOOM, loom);
            ServerPlayer tailor = MockPlayers.join(h, "tailor");
            try {
                tailor.setGameMode(GameType.CREATIVE);   // works the loom as built, whatever their act
                while (ExileXp.of(tailor).level(Skill.TAILORING) < 70) ExileXp.grantLevel(tailor, Skill.TAILORING);
                expectTier(h, tailor, 1, ForgeQuality.PLAIN, "a bare loom table in its room");
                h.setBlock(LOOM.east(), vat);
                expectTier(h, tailor, 2, ForgeQuality.FINE, "a loom table and a dye vat in its own room");
                Block kit = block("furniture", "sewing_kit"), rack = block("twilightforest", "oak_drying_rack");
                Block shaft = block("create", "shaft");
                if (kit != Blocks.AIR && rack != Blocks.AIR && shaft != Blocks.AIR) {
                    h.setBlock(LOOM.west(), kit);
                    expectTier(h, tailor, 2, ForgeQuality.FINE, "a sewing kit without a drying rack");
                    h.setBlock(LOOM.north(), rack);
                    expectTier(h, tailor, 2, ForgeQuality.FINE, "a sewing kit and a drying rack without a spinning wheel");
                    h.setBlock(LOOM.west().north(), Workshops.SPINNING_WHEEL.get());   // touches the kit and the rack (#2909)
                    expectTier(h, tailor, 3, ForgeQuality.SUPERIOR, "a sewing kit, a drying rack and a spinning wheel");
                    h.setBlock(LOOM.south(), shaft);
                    expectTier(h, tailor, 3, ForgeQuality.SUPERIOR, "a loose shaft in the room: tier 4 is the formed power loom (#2300, PowerLoomGameTest)");
                } else {
                    ExileCore.LOGGER.info("TextileTierGameTest: no sewing kit, drying rack or shaft is loaded; tiers 3 and 4 are skipped");
                }
                h.setBlock(new BlockPos(3, 2, 0), Blocks.AIR);   // the door out: no longer the textile room's own room
                h.setBlock(new BlockPos(3, 3, 0), Blocks.AIR);
                expectTier(h, tailor, 1, ForgeQuality.PLAIN, "the same room with its door open");
                h.succeed();
            } finally {
                MockPlayers.leave(tailor);
            }
        });
    }

    private static void expectTier(GameTestHelper h, ServerPlayer tailor, int tier, ForgeQuality grade, String what) {
        BlockPos at = h.absolutePos(LOOM);
        StationTiers.forget(h.getLevel(), at);
        int built = StationTiers.at(h.getLevel(), at, BuiltInRegistries.BLOCK.getKey(h.getLevel().getBlockState(at).getBlock()))
                .map(StationTiers.Standing::built).orElse(0);
        ForgeQuality got = TextileRoom.grade(h.getLevel(), at, tailor);
        if (built != tier || got != grade) {
            throw new GameTestAssertException(what + ": stands at tier " + tier + " grading " + grade + ", not tier "
                    + built + " grading " + got);
        }
    }
}
