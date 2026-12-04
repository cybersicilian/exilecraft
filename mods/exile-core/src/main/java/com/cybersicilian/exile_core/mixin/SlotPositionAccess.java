package com.cybersicilian.exile_core.mixin;

import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Lets a screen place a menu's slots after it is built (vanilla's x and y are final), as Sophisticated's screens do. */
@Mixin(Slot.class)
public interface SlotPositionAccess {
    @Mutable
    @Accessor("x")
    void exile$setX(int x);

    @Mutable
    @Accessor("y")
    void exile$setY(int y);
}
