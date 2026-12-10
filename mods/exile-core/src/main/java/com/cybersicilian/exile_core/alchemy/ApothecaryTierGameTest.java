package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.alchemy.AlchemyBrew;
import com.cybersicilian.exile.rules.alchemy.BrewKind;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.crafting.BenchTierGameTest;
import com.cybersicilian.exile_core.crafting.tier.StationTiers;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.gametest.Arena;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The apothecary's ladder (#2134, exile/station_ladders/apothecary.json): an Alchemy bench with a clay cauldron in its
 * room stands at tier 1 and bottles no stronger than grade II; with a drying rack and a chest in its own room it is tier 2
 * (grade III); with an iron Cauldron and a fire there too tier 3 (IV), and three loose iron Cauldrons stay tier 3 (tier 4
 * is the formed great cauldron, #2302); with the door open it is tier 1 again. A grade V brew bottled at the tier 2 room comes out at grade III. The rack is Twilight
 * Forest's ({@code -PwithTwilight}); without it, tiers 2 and up are skipped with a log line.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ApothecaryTierGameTest {
    private static final BlockPos BENCH = BenchTierGameTest.BENCH;
    private static final BlockPos POT = BENCH.east();

    private ApothecaryTierGameTest() {}

    @GameTest(template = "empty", setupTicks = 1)
    public static void theRoomsTierCapsTheBrewsPotency(GameTestHelper h) {
        Arena.whenLoaded(h, BlockPos.ZERO, new BlockPos(6, 6, 6), () -> {
            BenchTierGameTest.room(h);
            h.setBlock(BENCH, AlchemyRegistry.BENCH.get());
            h.setBlock(POT, AlchemyRegistry.CLAY_CAULDRON.get());
            ServerPlayer brewer = MockPlayers.join(h, "brewer");
            try {
                brewer.setGameMode(GameType.CREATIVE);   // works the bench as built, whatever their act
                while (ExileXp.of(brewer).level(Skill.ALCHEMY) < 70) ExileXp.grantLevel(brewer, Skill.ALCHEMY);
                expect(h, brewer, 1, 2, "a bench and a clay cauldron");
                Block rack = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("twilightforest", "oak_drying_rack"));
                if (rack == Blocks.AIR) {
                    ExileCore.LOGGER.info("ApothecaryTierGameTest: no drying rack without Twilight Forest; tiers 2 to 4 are skipped");
                    h.succeed();
                    return;
                }
                h.setBlock(BENCH.west(), rack);
                expect(h, brewer, 1, 2, "a drying rack without shelves");
                h.setBlock(BENCH.north(), Blocks.CHEST);
                expect(h, brewer, 2, 3, "a drying rack and shelves in its own room");
                ItemStack vial = AlchemistCauldronBlockEntity.vessel(ApothecaryTier.capped(strongest(),
                        ApothecaryTier.cap(h.getLevel(), h.absolutePos(POT), brewer)), "water", 0, 1);
                int got = BrewItem.brew(vial).effects().get(0).grade();
                if (got != 3) throw new GameTestAssertException("a grade V brew bottled at a tier 2 apothecary is grade III, not " + got);
                h.setBlock(BENCH.south(), AlchemyRegistry.CAULDRON.get());
                expect(h, brewer, 2, 3, "an iron Cauldron without a fire");
                h.setBlock(BENCH.south().east(), Blocks.CAMPFIRE);
                expect(h, brewer, 3, 4, "an iron Cauldron and a fire");
                h.setBlock(BENCH.south().west(), AlchemyRegistry.CAULDRON.get());
                h.setBlock(BENCH.north().east(), AlchemyRegistry.CAULDRON.get());
                expect(h, brewer, 3, 4, "three loose iron Cauldrons: tier 4 is the formed great cauldron (#2302, GreatCauldronGameTest)");
                h.setBlock(new BlockPos(3, 2, 0), Blocks.AIR);   // the door out: no longer the apothecary's own room
                h.setBlock(new BlockPos(3, 3, 0), Blocks.AIR);
                expect(h, brewer, 1, 2, "the same room with its door open");
                h.succeed();
            } finally {
                MockPlayers.leave(brewer);
            }
        });
    }

    /** A grade V draught, the strongest a cauldron can bottle. */
    private static AlchemyBrew strongest() {
        return new AlchemyBrew("water", BrewKind.DRAUGHT, List.of(new AlchemyBrew.Effect("healing", 5, 1)), false, false);
    }

    private static void expect(GameTestHelper h, ServerPlayer brewer, int tier, int cap, String what) {
        BlockPos bench = h.absolutePos(BENCH);
        StationTiers.forget(h.getLevel(), bench);
        int built = StationTiers.at(h.getLevel(), bench, BuiltInRegistries.BLOCK.getKey(AlchemyRegistry.BENCH.get()))
                .map(StationTiers.Standing::built).orElse(0);
        int got = ApothecaryTier.cap(h.getLevel(), h.absolutePos(POT), brewer);
        if (built != tier || got != cap) {
            throw new GameTestAssertException(what + ": stands at tier " + tier + " capping grade " + cap + ", not tier "
                    + built + " capping " + got);
        }
    }
}
