package com.cybersicilian.exile_core.mixin.world;

import net.minecraft.world.level.chunk.storage.EntityStorage;
import net.minecraft.world.level.chunk.storage.SimpleRegionStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The region files under a level's entity storage (#1563). */
@Mixin(EntityStorage.class)
public interface EntityStorageAccess {
    @Accessor("simpleRegionStorage")
    SimpleRegionStorage exile$regions();
}
