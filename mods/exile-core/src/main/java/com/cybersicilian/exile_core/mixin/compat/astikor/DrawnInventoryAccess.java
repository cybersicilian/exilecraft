package com.cybersicilian.exile_core.mixin.compat.astikor;

import com.jusipat.astikorcartsredux.entity.AbstractDrawnInventoryEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Astikor's plain-use action on its implements (the plow raises or lowers its share), for the cart controls. */
@Mixin(value = AbstractDrawnInventoryEntity.class, remap = false)
public interface DrawnInventoryAccess {
    @Invoker("onInteractNotOpen")
    InteractionResult exile$interactNotOpen(Player player, InteractionHand hand);
}
