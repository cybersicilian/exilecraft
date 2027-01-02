package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import net.minecraft.world.item.ItemStack;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.form.FormedFluidFaces.Tank;
import com.cybersicilian.exile_core.multiblock.form.FormedFluidFaces.Way;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.panel.PanelReadings;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidType;

/** Buffer partial pipe deliveries. Only a whole bucket goes into a completely empty, loaded vessel. */
public final class WaterSupply {
    private static final String KEY = "supply_water";
    private static final int BUCKET = FluidType.BUCKET_VOLUME;

    private WaterSupply() {}

    public static Tank tank(FormedMachine m) {
        return new Tank(m, KEY, BUCKET, f -> f == Fluids.WATER, Way.BOTH);
    }

    static MachinePanel.Gauge gauge(FormedMachine m) {
        return PanelReadings.gauge(Cue.Gauge.WATER, Items.BUCKET, Tank.held(m, KEY).getAmount(), BUCKET, "mb", "supply");
    }

    public static boolean ready(FormedMachine m) {
        return m.data().contains(KEY) && Tank.held(m, KEY).getAmount() == BUCKET && MachineSettings.running(m);
    }

    public static void refill(FormedMachine m, BlockPos at) {
        var level = m.level();
        if (!level.isLoaded(at) || !ready(m)) return;
        var vat = level.getBlockEntity(at) instanceof AlchemistCauldronBlockEntity be ? be : null;
        var water = AlchemyTables.map("water");
        if (vat != null ? vat.hasLiquid() || water == null : !level.getBlockState(at).is(Blocks.CAULDRON)) return;
        // Reserve before the block update so a neighbour cannot drain the same bucket a second time.
        var paid = Tank.use(m, KEY, BUCKET);
        boolean filled = vat != null ? vat.fill(water)
                : level.setBlockAndUpdate(at, Blocks.WATER_CAULDRON.defaultBlockState()
                        .setValue(LayeredCauldronBlock.LEVEL, LayeredCauldronBlock.MAX_FILL_LEVEL));
        if (!filled) Tank.put(m, KEY, BUCKET, paid);
        else {
            MachineActivity.emit(m, "cistern_fill", 20, null, at, ItemStack.EMPTY, paid.getAmount(), -1, 0);
            m.changed();
        }
    }
}
