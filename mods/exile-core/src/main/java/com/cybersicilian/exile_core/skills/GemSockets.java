package com.cybersicilian.exile_core.skills;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.ItemStack;

/** Socket operations stay with the module that owns the vise, purity ladder and compatible gear. */
public interface GemSockets {
    boolean atWheel(BlockState station);
    boolean cutStone(ItemStack gem);
    ItemStack smaller(ItemStack gem);
    Component preview(ServerPlayer wearer, ItemStack gear, ItemStack gem);
    String recut(ItemStack gear);
    List<ItemStack> worn(ServerPlayer wearer);
    List<ItemStack> withdraw(ItemStack gear);
}
