package com.cybersicilian.exile_core.mixin.sky;

import com.cybersicilian.exile_core.sky.LocalSky;
import com.cybersicilian.exile_core.sky.SkyContext;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;

/** An entity ticks (with its passengers) under the sun over it ({@link SkyContext}): undead burn by their own day. */
@Mixin(ServerLevel.class)
public abstract class ServerLevelSkyMixin {
    @WrapMethod(method = "tickNonPassenger")
    private void exile$localSky(Entity entity, Operation<Void> tick) {
        ServerLevel self = (ServerLevel) (Object) this;
        if (!LocalSky.local(self)) {
            tick.call(entity);
            return;
        }
        SkyContext.push(self, entity.getBlockX(), entity.getBlockZ());
        try {
            tick.call(entity);
        } finally {
            SkyContext.pop();
        }
    }
}
