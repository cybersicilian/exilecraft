package com.cybersicilian.exile_core.alchemy;

import java.util.LinkedHashMap;
import net.minecraft.world.item.Item;
import com.cybersicilian.exile.rules.alchemy.AlchemyCauldron;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.KeptUse;
import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.service.ServiceWork;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/** Public physical observations of a kept pot. The vessel still owns the
 * liquid, tip and per-player chart. Never project the recipe, effects, map
 * position, ingredient components, brewer, shelf contents or future output. */
final class CauldronWork {
    private CauldronWork() {}

    static int thirds(AlchemistCauldronBlockEntity pot) {
        if (!pot.hasLiquid()) return 0;
        return pot.plainWater() ? pot.waterLevels() : AlchemistCauldronBlockEntity.WATER_FULL;
    }

    static void refresh(FormedMachine m, @Nullable AlchemistCauldronBlockEntity pot) {
        if (MachineActivity.sample(m, view(m, pot))) m.changed();
    }

    private static CompoundTag view(FormedMachine m, @Nullable AlchemistCauldronBlockEntity pot) {
        var q = new CompoundTag();
        q.putString("kind", "cauldron");
        q.putBoolean("running", MachineSettings.running(m));
        q.putInt("supply", WaterSupply.tank(m).getFluidInTank(0).getAmount());
        q.putInt("batch", GreatCauldron.batchSize() + Math.min(3, ServiceWork.stats(m).jobs() - 1));
        q.putBoolean("occupied", pot != null);
        if (pot == null) {
            q.putString("status", "missing");
            return q;
        }
        int thirds = thirds(pot);
        boolean plain = pot.plainWater();
        var liquid = pot.cauldron();
        boolean heated = AlchemistCauldronBlock.heated(m.level(), pot.getBlockPos());
        int heat = liquid == null ? 0 : liquid.heatProgress();
        q.putBoolean("liquid", pot.hasLiquid());
        q.putBoolean("plain", plain);
        q.putBoolean("lava", pot.hasLava());
        q.putInt("thirds", thirds);
        q.putFloat("surface", thirds == 0 ? 0 : AlchemistCauldronBlock.vessel(pot.getBlockState()).level(thirds));
        q.putInt("water", plain ? thirds : 0);
        q.putBoolean("heated", heated);
        q.putInt("heat", heat);
        q.putInt("pumps", AlchemyEffects.CFG.heatPumps());
        q.putInt("vials", pot.vialsLeft());
        q.putString("status", !pot.hasLiquid() ? "empty" : pot.hasLava() ? "lava"
                : liquid == null ? "unknown" : liquid.isSludge() ? "sludge"
                : pot.bottling() ? "bottling" : !liquid.landings().isEmpty() ? "ready"
                : !heated ? "cold" : heat > 0 ? "heating" : liquid.isEmpty() ? "base" : "mixing");
        return q;
    }

    private static void emit(AlchemistCauldronBlockEntity pot, String type, int ticks,
                             @Nullable BlockPos from, @Nullable BlockPos to, ItemStack item,
                             int count, int slot, long value) {
        KeptUse.owner(pot).filter(m -> GreatCauldron.ID.equals(m.definition())).ifPresent(m -> {
            MachineActivity.sample(m, view(m, pot));
            MachineActivity.emit(m, type, ticks, from, to, item, count, slot, value);
            m.changed();
        });
    }

    /** The level transition is independent of an inlet payment, e.g. cistern_fill. */
    static void level(AlchemistCauldronBlockEntity pot, String type, int before) {
        int after = thirds(pot);
        if (before == after) return;
        emit(pot, type, 14, after < before ? pot.getBlockPos() : null, after > before ? pot.getBlockPos() : null,
                ItemStack.EMPTY, Math.abs(after - before), before, after);
    }

    static void stir(AlchemistCauldronBlockEntity pot, String type, AlchemyCauldron.StirOutcome result) {
        if (result != AlchemyCauldron.StirOutcome.MOVED && result != AlchemyCauldron.StirOutcome.SLUDGE) return;
        emit(pot, type, 16, pot.getBlockPos(), pot.getBlockPos(), ItemStack.EMPTY, 1, -1,
                result == AlchemyCauldron.StirOutcome.SLUDGE ? 1 : 0);
    }

    static void pump(AlchemistCauldronBlockEntity pot, boolean fan, AlchemyCauldron.HeatResult result) {
        if (result.outcome() != AlchemyCauldron.HeatOutcome.HEATING
                && result.outcome() != AlchemyCauldron.HeatOutcome.BREWED) return;
        emit(pot, fan ? "vat_fan" : "vat_heat", ApothecaryHub.PUMP_TICKS, pot.getBlockPos().below(),
                pot.getBlockPos(), ItemStack.EMPTY, 1, result.progress(),
                result.outcome() == AlchemyCauldron.HeatOutcome.BREWED ? 1 : 0);
    }

    static void feed(AlchemistCauldronBlockEntity pot, ItemStack item, boolean paid) {
        if (!item.isEmpty()) emit(pot, paid ? "vat_feed" : "vat_spared", 26, null,
                pot.getBlockPos(), item, paid ? item.getCount() : 0, -1, 0);
    }

    /** One update for the whole bill. The receipt shows the physical items
     * that left stock. A recipe with no paid units never invents a feed. */
    static void repeat(AlchemistCauldronBlockEntity pot, List<ItemStack> paid, boolean brewed) {
        KeptUse.owner(pot).filter(m -> GreatCauldron.ID.equals(m.definition())).ifPresent(m -> {
            MachineActivity.sample(m, view(m, pot));
            // Public receipts contain item ids only. Coalesce identical stacks
            // across source slots instead of truncating a bill at shelf splits.
            var total = new LinkedHashMap<Item, Integer>();
            for (var stack : paid) if (!stack.isEmpty()) total.merge(stack.getItem(), stack.getCount(), Integer::sum);
            int count = 0, index = 0;
            for (var part : total.entrySet()) {
                count += part.getValue();
                MachineActivity.emit(m, "vat_feed", 26, null, pot.getBlockPos(),
                        new ItemStack(part.getKey()), part.getValue(), index++, 0);
            }
            MachineActivity.emit(m, "vat_card", 26, null, pot.getBlockPos(), ItemStack.EMPTY, count, -1, brewed ? 1 : 0);
            m.changed();
        });
    }

    static void issue(AlchemistCauldronBlockEntity pot, String type, ItemStack out) {
        if (!out.isEmpty()) emit(pot, type, 26, pot.getBlockPos(), null, out, 1, -1,
                Math.max(0, pot.vialsLeft()));
    }

    /** Called after actual storage or a successful world drop, never on a quote. */
    static void delivered(ServerLevel level, BlockPos origin, BlockPos to, ItemStack item, int count, boolean dropped) {
        if (count > 0 && level.hasChunkAt(origin)
                && level.getBlockEntity(origin) instanceof AlchemistCauldronBlockEntity pot)
            emit(pot, dropped ? "vat_drop" : "vat_store", 12, origin, to, item, count, -1, 0);
    }
}
