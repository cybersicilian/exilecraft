package com.cybersicilian.exile_core.mixin.world;

import com.cybersicilian.exile_core.crafting.CairnSpawns;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;

/** Vanilla has checked the category caps. Retry misses, never add a second successful pack.
 * Preserve the original density predicate and accounting callback for every candidate. */
@Mixin(NaturalSpawner.class)
abstract class CairnSpawnMixin {
    @WrapMethod(method="spawnCategoryForChunk")
    private static void exile$battle(MobCategory category, ServerLevel level, LevelChunk chunk,
            NaturalSpawner.SpawnPredicate filter, NaturalSpawner.AfterSpawnCallback callback, Operation<Void> original) {
        int limit=category==MobCategory.MONSTER ? CairnSpawns.attempts(level,chunk.getPos()) : 1;
        if (limit==1) {
            original.call(category,level,chunk,filter,callback);
            return;
        }
        boolean[] spawned={false};
        NaturalSpawner.AfterSpawnCallback track=(mob,source) -> {
            spawned[0]=true;
            callback.run(mob,source);
        };
        original.call(category,level,chunk,filter,track);
        for (int i=1;i<limit && !spawned[0];i++) {
            int roll=i;
            NaturalSpawner.SpawnPredicate inside=(type,pos,source) ->
                    CairnSpawns.bonus(level,pos,roll) && filter.test(type,pos,source);
            original.call(category,level,chunk,inside,track);
        }
    }
}
