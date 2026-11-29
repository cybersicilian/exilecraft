package com.cybersicilian.exile.compat.mixin;

import dev.ryanhcode.sable.util.SubLevelInclusiveLevelEntityGetter;
import net.minecraft.world.level.entity.EntityLookup;
import net.minecraft.world.level.entity.EntitySectionStorage;
import net.minecraft.world.level.entity.LevelEntityGetter;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import qouteall.imm_ptl.core.mixin.common.mc_util.IELevelEntityGetterAdapter;

/**
 * Immersive Portals walks a level's entity sections by casting {@code Level.getEntities()} to its accessor on vanilla's
 * {@code LevelEntityGetterAdapter} ({@code McHelper.traverseEntities}, used by every nearby-portal lookup). Sable swaps
 * that getter for its {@code SubLevelInclusiveLevelEntityGetter}, so the cast failed and the client crashed the first
 * time a portal was near (run 2026-11-29, #425). This gives Sable's wrapper the same accessor, passed through to the
 * vanilla getter it wraps: Immersive Portals sees the level's own entities, as it did before Sable.
 */
@Mixin(value = SubLevelInclusiveLevelEntityGetter.class, remap = false)
abstract class SableEntityGetterPortalMixin implements IELevelEntityGetterAdapter {
    @Shadow
    @Final
    private LevelEntityGetter<?> delegate;

    @Override
    public EntitySectionStorage<?> getCache() {
        return ((IELevelEntityGetterAdapter) delegate).getCache();
    }

    @Override
    public EntityLookup<?> getIndex() {
        return ((IELevelEntityGetterAdapter) delegate).getIndex();
    }
}
