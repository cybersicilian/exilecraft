package com.cybersicilian.exile_core.compat.ae2;

import appeng.api.config.CondenserOutput;
import appeng.api.config.Settings;
import appeng.api.implementations.items.IStorageComponent;
import appeng.blockentity.misc.CondenserBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;

/** Exercise AE2’s actual buffer, output, charge and item slots. Only loaded with AE2. */
final class Ae2CondenserChecks {
    private Ae2CondenserChecks() {}

    static void oneBatch(GameTestHelper h) {
        var pos = new BlockPos(2, 1, 2);
        h.setBlock(pos, AEBlocks.CONDENSER.block());
        CondenserBlockEntity machine = h.getBlockEntity(pos);
        machine.getConfigManager().putSetting(Settings.CONDENSER_OUTPUT, CondenserOutput.SINGULARITY);
        int price = CondenserOutput.SINGULARITY.requiredPower;
        h.assertTrue(price > 0 && machine.getRequiredPower() == price, "Lost the configured price");
        var slots = machine.getInternalInventory();
        // AE2 19.2: input, output, storage component.
        h.assertTrue(machine.getStorage() == 0, "Condenser works without a component");
        var small = AEItems.CELL_COMPONENT_1K.stack();
        slots.setItemDirect(2, small);
        h.assertTrue(machine.getStorage() == bytes(small) * 8, "Ordinary component changed");
        var resonium = AEItems.CELL_COMPONENT_4K.stack();
        int before = bytes(resonium);
        slots.setItemDirect(2, resonium);
        h.assertTrue(machine.getStorage() == Math.max(before * 8, price), "Cannot store one batch");
        machine.addPower(price - 1);
        h.assertTrue(slots.getStackInSlot(1).isEmpty() && machine.getStoredPower() == price - 1,
                "Short batch paid early or lost progress");
        machine.addPower(1);
        var output = slots.getStackInSlot(1);
        h.assertTrue(output.is(AEItems.SINGULARITY.asItem()) && output.getCount() == 1
                && machine.getStoredPower() == 0, "Expected one paid singularity");
        h.assertTrue(bytes(slots.getStackInSlot(2)) == before, "Changed normal storage");
        slots.setItemDirect(2, ItemStack.EMPTY);
        h.assertTrue(machine.getStorage() == 0, "Capacity outlived the component");
        h.succeed();
    }

    private static int bytes(ItemStack stack) {
        return ((IStorageComponent) stack.getItem()).getBytes(stack);
    }
}
