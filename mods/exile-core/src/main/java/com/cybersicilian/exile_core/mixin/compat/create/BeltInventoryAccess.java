package com.cybersicilian.exile_core.mixin.compat.create;

import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.transport.BeltInventory;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The belt a {@link BeltInventory} belongs to (package-private in Create), for belt bodies (#2392). */
@Mixin(value = BeltInventory.class, remap = false)
interface BeltInventoryAccess {
    @Accessor("belt")
    BeltBlockEntity exile$belt();
}
