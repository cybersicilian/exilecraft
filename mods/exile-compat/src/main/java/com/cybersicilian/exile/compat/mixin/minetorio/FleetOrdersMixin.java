package com.cybersicilian.exile.compat.mixin.minetorio;

import com.cybersicilian.exile_core.automata.WorkOrders;
import com.cybersicilian.exile_core.automata.WorkOrders.Channel;
import com.projectreddog.minetorio.logistics.RoboportBlockEntity;
import com.projectreddog.minetorio.registry.ModItems;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Refuse a withdrawal just like an empty bay. Never touch flight, cargo, docking or charging. */
@Pseudo
@Mixin(targets = "com.projectreddog.minetorio.logistics.RoboportBlockEntity", remap = false)
public abstract class FleetOrdersMixin implements WorkOrders.Fleet {
    @Override public int exile$docked(Channel channel) {
        int[] bays = ((RoboportBlockEntity) (Object) this).robotsHeld();
        return bays[channel == Channel.LOGISTICS ? 0 : 1];
    }

    @Inject(method = "takeRobot(Lnet/minecraft/world/item/Item;)Z", at = @At("HEAD"), cancellable = true)
    private void exile$permit(Item item, CallbackInfoReturnable<Boolean> result) {
        var level = ((RoboportBlockEntity) (Object) this).getLevel();
        if (level == null || level.isClientSide) return;
        Channel channel;
        if (item == ModItems.LOGISTIC_ROBOT.get()) channel = Channel.LOGISTICS;
        else if (item == ModItems.CONSTRUCTION_ROBOT.get()) channel = Channel.CONSTRUCTION;
        else return;
        if (WorkOrders.remaining(this, channel, level.getGameTime()) > 0) result.setReturnValue(false);
    }
}
