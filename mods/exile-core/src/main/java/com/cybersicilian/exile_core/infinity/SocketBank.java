package com.cybersicilian.exile_core.infinity;

import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/** One real stack per socket. The first installer owns the bank until the last socket is empty. */
record SocketBank(List<String> slots) {
    private static final ResourceLocation INGOT = ResourceLocation.parse("avaritia:infinity_ingot");

    private static ItemStack held(FormedMachine m, String slot) {
        return ItemStack.parseOptional(m.level().registryAccess(), m.data().getCompound(slot));
    }

    boolean filled(FormedMachine m) {
        for (String slot : slots)
            if (!INGOT.equals(BuiltInRegistries.ITEM.getKey(held(m, slot).getItem()))) return false;
        return true;
    }

    ItemInteractionResult use(FormedMachine m, String part, ServerPlayer operator, ItemStack stack) {
        if (!slots.contains(part)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        var data = m.data();
        if (data.hasUUID(InfinityField.OWNER) && !data.getUUID(InfinityField.OWNER).equals(operator.getUUID())
                && !operator.hasPermissions(2)) return ItemInteractionResult.FAIL;
        var previous = held(m, part);
        if (previous.isEmpty() && INGOT.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()))) {
            data.put(part, stack.copyWithCount(1).save(m.level().registryAccess()));
            stack.shrink(1);
            data.putUUID(InfinityField.OWNER, operator.getUUID());
        } else if (!previous.isEmpty() && stack.isEmpty()) {
            data.remove(part);
            if (slots.stream().noneMatch(data::contains)) data.remove(InfinityField.OWNER);
            operator.getInventory().placeItemBackInInventory(previous);
        } else return ItemInteractionResult.FAIL;
        m.changed();
        return ItemInteractionResult.CONSUME;
    }

    void release(FormedMachine m) {
        for (String slot : slots) {
            var stack = held(m, slot);
            m.data().remove(slot);
            if (!stack.isEmpty()) Block.popResource(m.level(), m.controllerPos().above(), stack);
        }
    }
}
