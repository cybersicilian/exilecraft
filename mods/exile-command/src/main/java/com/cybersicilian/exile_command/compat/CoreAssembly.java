package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile_core.api.FieldAssembly;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;

/** Keep optional tool provider and Core types out of the Command work queue. */
public final class CoreAssembly {
    private CoreAssembly() {}

    public static ItemStack form(ServerLevel level, Item output, Item blank) {
        return form(level, output, blank, null);
    }

    public static ItemStack form(ServerLevel level, Item output, Item blank, @javax.annotation.Nullable Item binding) {
        if (!CoreWork.loaded()) return ItemStack.EMPTY;
        return NeoForge.EVENT_BUS.post(new FieldAssembly(level, output, blank, binding)).result();
    }
}
