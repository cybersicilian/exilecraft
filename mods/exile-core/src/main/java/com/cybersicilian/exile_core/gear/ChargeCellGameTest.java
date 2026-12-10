package com.cybersicilian.exile_core.gear;

import com.cybersicilian.exile.rules.ChargeCell;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Charge cells (#1173): an empty cell refills at a charger, and a cell-fed gun spends its charge. A charger is any FE
 * item charger (the tesla coil in the pack); each pushes through the item's energy store, which is what these tests
 * call, so they run without Crafts &amp; Additions.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ChargeCellGameTest {
    private ChargeCellGameTest() {}

    private static IEnergyStorage store(GameTestHelper helper, ItemStack cell) {
        IEnergyStorage e = cell.getCapability(Capabilities.EnergyStorage.ITEM);
        if (e == null) throw new net.minecraft.gametest.framework.GameTestAssertException("a cell has no energy store");
        return e;
    }

    @GameTest(template = "empty")
    public static void anEmptyCellRefillsAtACharger(GameTestHelper helper) {
        ItemStack cell = new ItemStack(ChargeCells.CELL.get());
        IEnergyStorage e = store(helper, cell);
        helper.assertTrue(e.getEnergyStored() == 0 && e.canReceive(), "a new cell is empty and takes charge");
        int ticks = 0;
        while (e.getEnergyStored() < ChargeCell.CAPACITY && ticks++ < 100) e.receiveEnergy(ChargeCell.MAX_RECEIVE, false);
        helper.assertValueEqual(ChargeCells.charge(cell), ChargeCell.CAPACITY, "charge after charging");
        helper.assertValueEqual(ticks, ChargeCell.CAPACITY / ChargeCell.MAX_RECEIVE, "ticks to fill");
        helper.assertValueEqual(e.receiveEnergy(ChargeCell.MAX_RECEIVE, false), 0, "a full cell takes no more");
        helper.assertValueEqual(e.extractEnergy(ChargeCell.CAPACITY, false), 0, "nothing drains a cell as a battery");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aCellFedGunSpendsCarriedCharge(GameTestHelper helper) {
        ServerPlayer p = MockPlayers.join(helper, "cell_gun");
        try {
            ItemStack full = new ItemStack(ChargeCells.CELL.get());
            ChargeCells.setCharge(full, ChargeCell.CAPACITY);
            ItemStack low = new ItemStack(ChargeCells.CELL.get());
            ChargeCells.setCharge(low, ChargeCell.PER_ROUND * 3);
            p.getInventory().add(low);
            p.getInventory().add(full);
            int held = ChargeCells.rounds(p);
            helper.assertValueEqual(held, ChargeCell.rounds(ChargeCell.CAPACITY) + 3, "shots carried");
            helper.assertValueEqual(ChargeCells.spend(p, 5), 5, "shots spent");
            helper.assertValueEqual(ChargeCells.rounds(p), held - 5, "shots left");
            helper.assertValueEqual(ChargeCells.spend(p, 1000), held - 5, "a gun takes only what the cells hold");
            helper.assertTrue(p.getInventory().countItem(ChargeCells.CELL.get()) == 2, "spent cells are kept");
        } finally {
            MockPlayers.leave(p);
        }
        helper.succeed();
    }
}
