package com.cybersicilian.exile_core.mixin.compat.superbwarfare;

import com.cybersicilian.exile_core.compat.superbwarfare.RelayInput;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets = "com.atsuishio.superbwarfare.inventory.menu.ChargingStationMenu", remap = false)
abstract class RelayMenuMixin {
    @Redirect(method = "<init>", at = @At(value = "NEW", target = "net/minecraft/world/inventory/Slot", ordinal = 0),
            require = 1)
    private static Slot exile_core$input(Container inventory, int index, int x, int y) {
        return new RelayInput(inventory, index, x, y);
    }
}
