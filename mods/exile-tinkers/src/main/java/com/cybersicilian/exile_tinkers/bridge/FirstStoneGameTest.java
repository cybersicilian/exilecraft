package com.cybersicilian.exile_tinkers.bridge;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.gemcutting.LapGrid;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.compat.resonance.LiquidResonance;
import com.cybersicilian.exile_core.gametest.Handwork;
import com.cybersicilian.exile_core.power.ResonanceCoil;
import com.cybersicilian.exile_core.power.ResonanceCoilBlockEntity;
import com.cybersicilian.exile_core.skills.ArcanaCraftPerks;
import com.cybersicilian.exile_core.skills.GemcuttingPerks;
import com.cybersicilian.exile_core.spellcraft.deck.Tomes;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.lapidary.Lapidary;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class FirstStoneGameTest {
    private FirstStoneGameTest() {}
    private static final BlockPos BENCH = new BlockPos(1, 1, 1);
    private static final BlockPos COIL = new BlockPos(3, 1, 1);

    @GameTest(template = "empty", batch = "perk_verbs")
    public static void aNewCutterCanSplitChooseTuneAndSet(GameTestHelper h) {
        var p = MockPlayers.join(h, "first_stone");
        MockPlayers.check(h, List.of(p), () -> {
            var feet = h.absolutePos(BENCH.south());
            MockPlayers.trained(p, feet, Skill.GEMCUTTING, 1);
            p.getInventory().clearContent();
            var pick = new ItemStack(Items.IRON_PICKAXE);
            var stone = Lapidary.rough("apotheosis:core/warlord", LapGrid.Purity.NORMAL);
            var half = Handwork.stack(p, stone, pick);
            h.assertTrue(GemcuttingPerks.isCleaved(half) && p.getInventory().countItem(half.getItem()) == 2
                    && pick.getDamageValue() == 1, "one rough stone, two halves and one point of wear");
            Handwork.stack(p, half, pick);
            h.assertTrue(p.getInventory().countItem(half.getItem()) == 2 && pick.getDamageValue() == 1,
                    "a split stone cannot be split again");
            h.setBlock(BENCH, Lapidary.WHEEL.get());
            var cut = ViseSamples.matchingStone(ViseSamples.sword());
            var untouched = cut.copy();
            Handwork.use(h, p, BENCH, cut);
            h.assertTrue(!ItemStack.isSameItemSameComponents(untouched, cut), "change a loose stone at the wheel");
            p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            tune(h, p, cut);
            var gold = new ItemStack(Items.GOLD_NUGGET);
            var setting = Handwork.stack(p, cut, gold);
            h.assertTrue(gold.isEmpty() && setting.is(Items.GOLD_NUGGET) && setting.has(net.minecraft.core.component.DataComponents.CUSTOM_DATA),
                    "one loose cut stone and one nugget make a setting");
            MockPlayers.trained(p, feet, Skill.GEMCUTTING, 99, GemcuttingPerks.CLEAVE_ROUGH);
            Handwork.stack(p, Lapidary.rough("apotheosis:core/warlord", LapGrid.Purity.NORMAL), pick);
            h.assertTrue(pick.getDamageValue() == 1, "Cleave Rough saves the edge");
            return null;
        });
    }

    private static void tune(GameTestHelper h, ServerPlayer p, ItemStack gem) {
        var chips = new ItemStack(Items.AMETHYST_SHARD, 2);
        Handwork.stack(p, gem, chips);
        h.assertTrue(Tomes.takes(gem) && chips.getCount() == 1, "one chip makes a playable card");
        Handwork.stack(p, gem, chips);
        h.assertTrue(chips.getCount() == 1, "no cost for a repeated pitch");
    }

    @GameTest(template = "empty", batch = "perk_verbs")
    public static void aFirstImpressionPaysForInkAndKeepsTheCard(GameTestHelper h) {
        if (LiquidResonance.fluid() == Fluids.EMPTY) {
            h.succeed();
            return;
        }
        var p = MockPlayers.join(h, "first_page");
        MockPlayers.check(h, List.of(p), () -> {
            var feet = h.absolutePos(BENCH.south());
            MockPlayers.trained(p, feet, Skill.ARCANA, 1);
            p.getInventory().clearContent();
            var card = ViseSamples.matchingStone(ViseSamples.sword());
            tune(h, p, card);
            p.inventoryMenu.getSlot(9).set(ItemStack.EMPTY);
            h.setBlock(BENCH, Blocks.LECTERN);
            h.setBlock(COIL, ResonanceCoil.BLOCK.get());
            var coil = (ResonanceCoilBlockEntity) h.getBlockEntity(COIL);
            var paper = new ItemStack(Items.PAPER);
            p.setItemInHand(InteractionHand.OFF_HAND, card);
            Handwork.use(h, p, BENCH, paper);
            h.assertTrue(paper.getCount() == 1 && card.getCount() == 1, "missing ink never takes a card");
            var at = h.absolutePos(COIL);
            var pipe = h.getLevel().getCapability(Capabilities.FluidHandler.BLOCK, at, Direction.UP);
            pipe.fill(LiquidResonance.stack(10), IFluidHandler.FluidAction.EXECUTE);
            coil.tick(h.getLevel(), at);
            var ink = new ItemStack(Items.INK_SAC, 2);
            int before = coil.energy();
            Handwork.use(h, p, COIL, ink);
            h.assertTrue(ink.getCount() == 2 && coil.energy() == before, "no partial debit");
            for (int i = 0; i < 4; i++) coil.tick(h.getLevel(), at);
            before = coil.energy();
            Handwork.use(h, p, COIL, ink);
            h.assertTrue(coil.energy() == before - 250, "the ordinary ink cost");
            Handwork.use(h, p, BENCH, paper);
            h.assertTrue(paper.isEmpty() && card.getCount() == 1 && p.getInventory().countItem(Items.INK_SAC) == 0
                    && p.getInventory().contains(ArcanaCraftPerks::isScroll), "spend paper and ink, preserve the original");
            MockPlayers.trained(p, feet, Skill.ARCANA, 99, ArcanaCraftPerks.INK_CHARGING);
            int balance = coil.energy();
            Handwork.use(h, p, COIL, new ItemStack(Items.INK_SAC));
            h.assertTrue(coil.energy() == balance - 200, "Ink Charging discounts the same impression");
            return null;
        });
    }
}
