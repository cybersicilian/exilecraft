package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.SkillRules;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.skills.Overachiever;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.crafting.RecipeType;

/** A builder and an operator share one installation. The builder alone pays for the fittings. */
final class AssemblyPracticeChecks {
    private static final Skill TRADE = Skill.ENGINEERING;
    private static final ResourceLocation FRAME = ResourceLocation.parse("exile_core:duratium_machine_frame");

    private AssemblyPracticeChecks() {}

    static void onFormedTable(GameTestHelper h, CraftingStumpBlockEntity table) {
        var holder = h.getLevel().getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING).stream()
                .filter(r -> FRAME.equals(r.id())).findFirst().orElseThrow();
        var recipe = holder.value();
        var parts = RecipeRack.ingredients(recipe);
        var output = recipe.getResultItem(h.getLevel().registryAccess());
        h.assertTrue(parts.size() == 32 && output.getCount() == 12 && TierWork.ring(recipe) == 6,
                "expected a full-sized Duratium frame batch");
        h.assertTrue(RecipeRack.layout(recipe, table) == null, "formation supplied unpaid cells");
        var builder = MockPlayers.join(h, "fit_builder");
        try {
            builder.moveTo(table.getBlockPos().above().getCenter());
            for (int ring = 3; ring <= 6; ring++) inlay(h, table, builder, ring);
        } finally {
            MockPlayers.leave(builder);
        }
        var machine = com.cybersicilian.exile_core.multiblock.form.KeptUse.owner(table).orElseThrow();
        var press = com.cybersicilian.exile_core.multiblock.panel.PanelReadings.at(machine, GrandAssemblyForm.PRESS);
        var power = h.getLevel().getCapability(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK,
                press, net.minecraft.core.Direction.UP);
        h.assertTrue(power != null && power.getMaxEnergyStored() == 100_000, "missing press power input");
        var op = MockPlayers.join(h, "fit_operator");
        try {
            op.moveTo(table.getBlockPos().above().getCenter());
            var progress = ExileXp.of(op).progress();
            var slots = RecipeRack.layout(recipe, table);
            h.assertTrue(slots != null && slots.size() == parts.size(), "fitted surface cannot take the pattern");
            long fittings = table.grid().bits(), funds = Purse.balance(op);
            for (int rank : new int[]{1, 20, 45, 70, 99, SkillRules.LEGENDARY_RESET_LEVEL}) {
                if (rank == SkillRules.LEGENDARY_RESET_LEVEL)
                    h.assertTrue(Overachiever.makeLegendary(op, TRADE), "Legendary Engineering");
                else if (rank != 1) progress.restoreXp(TRADE, XpCurve.xpForLevel(rank));
                h.assertTrue(progress.level(TRADE) == rank, "operator rank " + rank);
                var stock = op.getInventory();
                int before = stock.countItem(output.getItem());
                for (var part : parts) {
                    var options = part.getItems();
                    h.assertTrue(options.length > 0 && stock.add(options[0].copyWithCount(1)), "missing frame stock");
                }
                h.assertTrue(RecipeRack.layOut(op, table, FRAME, 1) == 1, "frame layout at " + rank);
                h.assertTrue(table.items().stream().filter(s -> !s.isEmpty()).count() == parts.size(),
                        "a full frame must use all its parts");
                h.assertTrue(power.receiveEnergy(1_999, false) == 1_999, "press did not charge");
                table.craft(op, true);
                h.assertTrue(power.getEnergyStored() == 1_999 && stock.countItem(output.getItem()) == before
                        && table.items().stream().filter(s -> !s.isEmpty()).count() == parts.size(),
                        "underpowered batch spent ingredients or energy");
                power.receiveEnergy(1, false);
                table.craft(op, false);
                h.assertTrue(power.getEnergyStored() == 0, "expected 2,000 FE per recipe, independent of output count");
                h.assertTrue(stock.countItem(output.getItem()) >= before + output.getCount() && table.gridEmpty(),
                        "lost a frame batch at " + rank);
                h.assertTrue(fittings == table.grid().bits() && funds == Purse.balance(op),
                        "the operator lost a fitted cell or was charged twice");
            }
        } finally {
            MockPlayers.leave(op);
        }
    }

    private static void inlay(GameTestHelper h, CraftingStumpBlockEntity table, ServerPlayer builder, int ring) {
        var cost = StationAssignments.INSTANCE.station(table.station()).cellCost(ring);
        long price = Purse.value(cost.tag()) * cost.count();
        h.assertTrue(price > 0, "expected a bead price on ring " + ring);
        h.assertTrue(ExileXp.of(builder).level(TRADE) == 1, "a fresh builder fits the entire surface");
        long before = Purse.balance(builder);
        h.assertTrue(before == 0, "new builder must start with an empty purse");
        table.buy(builder, ring - 1, 0);
        h.assertTrue(!table.owns(ring - 1, 0), "an unpaid cell opened on ring " + ring);
        Purse.add(builder, price * (2L * ring - 1));
        for (int i = 0; i < ring - 1; i++) {
            table.buy(builder, ring - 1, i);
            table.buy(builder, i, ring - 1);
        }
        table.buy(builder, ring - 1, ring - 1);
        h.assertTrue(table.grid().size() == ring * ring && Purse.balance(builder) == before,
                "missing fitting or incorrect price on ring " + ring);
    }
}
