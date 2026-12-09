package com.cybersicilian.exile_tinkers.forge;

import com.cybersicilian.exile.rules.HeatLevel;
import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.crafting.BenchTierGameTest;
import com.cybersicilian.exile_core.crafting.tier.StationTiers;
import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.tables.TinkerTables;
import slimeknights.tconstruct.tables.block.entity.table.TinkerStationBlockEntity;

/**
 * The smithy's ladder at the forge (#2132): a part's grade cap follows the tier the anvil's smithy stands at. An Iron
 * Anvil stays at tier 1 (Plain) even in its smithy; a Steel Anvil there is tier 2 (Fine), and with a quench trough
 * beside it tier 3 (Superior), so a well-struck steel head comes off finer than Plain. With the smithy's door open it is
 * tier 1 again, and the same head comes off Plain at best. The smith is creative, so their act doesn't hold the tier.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class SmithyTierGameTest {
    private static final BlockPos ANVIL = BenchTierGameTest.BENCH;

    private SmithyTierGameTest() {
    }

    @GameTest(template = "empty", setupTicks = 1)
    public static void aPartsGradeCapFollowsTheSmithysTier(GameTestHelper h) {
        Arena.whenLoaded(h, BlockPos.ZERO, new BlockPos(6, 6, 6), () -> {
            BenchTierGameTest.room(h);
            ServerPlayer smith = MockPlayers.join(h, "smith");
            try {
                smith.setGameMode(GameType.CREATIVE);
                long now = h.getLevel().getGameTime();
                WorkpieceBlockEntity piece = ForgeGameTest.lay(h, ANVIL, TinkerTables.tinkersAnvil.get().defaultBlockState(),
                        steel(now), now);
                expectCap(h, smith, ForgeQuality.PLAIN, "an Iron Anvil in its smithy");
                steelAnvil(h);
                expectCap(h, smith, ForgeQuality.FINE, "a Steel Anvil in its smithy");
                h.setBlock(ANVIL.east(), Blocks.WATER_CAULDRON);
                expectCap(h, smith, ForgeQuality.SUPERIOR, "a Steel Anvil in its smithy with a quench trough");
                ItemStack fine = ForgeGameTest.forge(h, smith, piece, now + 10);
                if (fine == null) return;
                if (!fine.has(Forge.FORGED.get()) || !fine.get(Forge.FORGED.get()).quality().atLeast(ForgeQuality.FINE)) {
                    throw new GameTestAssertException("a well-struck head at tier 3 comes off finer than Plain: " + fine.get(Forge.FORGED.get()));
                }
                h.setBlock(new BlockPos(3, 2, 0), Blocks.AIR);   // the door out: no longer the smithy's own room
                h.setBlock(new BlockPos(3, 3, 0), Blocks.AIR);
                smith.getInventory().clearContent();
                long later = now + 400;
                piece = ForgeGameTest.lay(h, ANVIL, TinkerTables.tinkersAnvil.get().defaultBlockState(), steel(later), later);
                steelAnvil(h);
                expectCap(h, smith, ForgeQuality.PLAIN, "a Steel Anvil with its quench trough in the open");
                ItemStack plain = ForgeGameTest.forge(h, smith, piece, later + 10);
                if (plain == null) return;
                if (!plain.has(Forge.FORGED.get()) || plain.get(Forge.FORGED.get()).quality().atLeast(ForgeQuality.FINE)) {
                    throw new GameTestAssertException("the same head at tier 1 comes off Plain at best: " + plain.get(Forge.FORGED.get()));
                }
                h.succeed();
            } finally {
                MockPlayers.leave(smith);
            }
        });
    }

    /** Two steel ingots heated to working heat. */
    private static ItemStack steel(long now) {
        ItemStack steel = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("tconstruct:steel_ingot")), 2);
        ForgeEvents.heat(steel, HeatLevel.HOT.celsius(), 200, now, 0);
        return steel;
    }

    /** Makes the anvil a Steel Anvil (an anvil placed by id alone is iron, #2563). */
    private static void steelAnvil(GameTestHelper h) {
        if (!(h.getBlockEntity(ANVIL) instanceof TinkerStationBlockEntity anvil)) throw new GameTestAssertException("no anvil entity");
        anvil.setMaterial(new MaterialId("tconstruct", "steel"));
    }

    private static void expectCap(GameTestHelper h, ServerPlayer smith, ForgeQuality want, String what) {
        BlockPos at = h.absolutePos(ANVIL);
        StationTiers.forget(h.getLevel(), at);
        ForgeTable.Anvil anvil = ForgeTable.anvilAt(h.getLevel(), at)
                .orElseThrow(() -> new GameTestAssertException("the forge doesn't read an anvil at " + at));
        ForgeQuality cap = SmithyTier.cap(h.getLevel(), at, anvil, smith);
        if (cap != want) throw new GameTestAssertException(what + ": caps a part at " + want + ", not " + cap);
    }
}
