package com.cybersicilian.exile_core.mixin.vanity;

import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Moves a slot (vanilla's are final): the offhand, to make room for the vanity column. */
@Mixin(Slot.class)
public interface SlotAccessor {
    @Mutable
    @Accessor("x")
    void exile$setX(int x);

    @Mutable
    @Accessor("y")
    void exile$setY(int y);
}
