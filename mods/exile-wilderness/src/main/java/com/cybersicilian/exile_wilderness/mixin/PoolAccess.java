package com.cybersicilian.exile_wilderness.mixin;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Read the actual weighted list, including additions made by other packs. */
@Mixin(StructureTemplatePool.class)
public interface PoolAccess {
    @Accessor("templates")
    ObjectArrayList<StructurePoolElement> wayworks$weighted();
}
