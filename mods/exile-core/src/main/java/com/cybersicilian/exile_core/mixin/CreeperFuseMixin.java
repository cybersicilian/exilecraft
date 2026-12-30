package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.SapperPerks;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.monster.Creeper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(Creeper.class)
abstract class CreeperFuseMixin implements SapperPerks.Fuse {
    @Shadow @Final private static EntityDataAccessor<Boolean> DATA_IS_IGNITED;
    @Shadow private int oldSwell;
    @Shadow private int swell;

    @Override
    public void exile$defuse() {
        ((Creeper)(Object)this).getEntityData().set(DATA_IS_IGNITED, false);
        oldSwell = swell = 0;
    }
}
