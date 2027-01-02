package com.cybersicilian.exile_core.stoneworks;

import com.cybersicilian.exile_core.multiblock.form.FormedItemFaces;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.OrderBook;
import com.cybersicilian.exile_core.multiblock.form.StockPort;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/** The table, panel, bed and mounted ports always address the same detached stock snapshot. */
final class YardItems {
    private YardItems() {}

    static void register() { FormedItemFaces.register(StoneYard.INSTANCE, YardItems::at); }

    static boolean accepts(FormedMachine m, ItemStack input) {
        if (input.isEmpty()) return false;
        if (!OrderBook.enabled(m))
            return !StoneDressing.product(m.level(), StoneYard.ID, input, YardPanel.form(m)).isEmpty();
        for (var form:StoneDressing.Form.values())
            if (!StoneDressing.product(m.level(), StoneYard.ID, input, form).isEmpty()) return true;
        return false;
    }

    static StockPort ports(FormedMachine m) {
        return new StockPort(StoneYard.BED, StoneYard.TABLES, YardStore.TABLE_SLOTS,
                () -> YardStore.read(m.data(),m.level().registryAccess()).stock(),
                stock -> StoneYard.save(m, m.level(), new YardStore(stock)),
                input -> accepts(m,input), () -> StoneYard.bedCap(m));
    }

    @Nullable static IItemHandler at(FormedMasterBlockEntity m, ServerLevel level, String part) {
        return ports(m).face(part);
    }
}
