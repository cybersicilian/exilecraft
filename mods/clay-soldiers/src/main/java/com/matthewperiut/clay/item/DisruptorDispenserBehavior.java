package com.matthewperiut.clay.item;

import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.OptionalDispenseItemBehavior;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** A dispenser fires a disruptor in place: it kills the clay creatures around it and takes the wear. */
public class DisruptorDispenserBehavior extends OptionalDispenseItemBehavior {
    @Override
    protected ItemStack execute(BlockSource source, ItemStack stack) {
        if (stack.getItem() instanceof DisruptorItem disruptor) {
            setSuccess(DisruptorItem.killClayEntities(source.level(), Vec3.atCenterOf(source.pos()), null));
            if (isSuccess() && !disruptor.unlimited()) {
                stack.hurtAndBreak(1, source.level(), (ServerPlayer) null, item -> { });
            }
        }
        return stack;
    }
}
