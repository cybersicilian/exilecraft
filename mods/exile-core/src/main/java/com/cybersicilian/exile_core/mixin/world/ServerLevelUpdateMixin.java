package com.cybersicilian.exile_core.mixin.world;

import com.cybersicilian.exile_core.world.update.WorldUpdates;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.entity.PersistentEntitySectionManager;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * World updates (#1563): a chunk that starts ticking (a player has it in view, or a ticket keeps it loaded) is settled,
 * so no update regenerates it; and the read hook reaches the level's entity storage through here.
 */
@Mixin(ServerLevel.class)
public abstract class ServerLevelUpdateMixin implements WorldUpdates.LevelEntities {
    @Shadow @Final private PersistentEntitySectionManager<Entity> entityManager;

    @Override
    public PersistentEntitySectionManager<Entity> exile$entities() { return entityManager; }

    @Inject(method = "startTickingChunk", at = @At("HEAD"))
    private void exile$settle(LevelChunk chunk, CallbackInfo ci) {
        WorldUpdates.settle(chunk);
    }
}
