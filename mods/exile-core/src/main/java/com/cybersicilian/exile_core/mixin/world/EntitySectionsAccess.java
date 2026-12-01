package com.cybersicilian.exile_core.mixin.world;

import net.minecraft.world.level.entity.EntityPersistentStorage;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Where a level saves its entities, so world updates can delete a regenerated chunk's old creatures (#1563). */
@Mixin(PersistentEntitySectionManager.class)
public interface EntitySectionsAccess {
    @Accessor("permanentStorage")
    EntityPersistentStorage<?> exile$permanentStorage();
}
