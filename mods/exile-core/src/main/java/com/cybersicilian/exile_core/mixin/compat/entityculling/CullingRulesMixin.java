package com.cybersicilian.exile_core.mixin.compat.entityculling;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** EntityCulling 1.12.2 only changes these private sets at registration. Publish their
 * iteration order once per registration. Every lookup still calls the live predicates. */
@Pseudo
@Mixin(targets = "dev.tr7zw.entityculling.EntityCullingModBase", remap = false)
abstract class CullingRulesMixin {
    @Shadow private Set<Function<BlockEntity, Boolean>> dynamicBlockEntityWhitelist;
    @Shadow private Set<Function<Entity, Boolean>> dynamicEntityWhitelist;
    @Unique private volatile List<Function<BlockEntity, Boolean>> exile$blocks;
    @Unique private volatile List<Function<Entity, Boolean>> exile$entities;

    @Inject(method = "addDynamicBlockEntityWhitelist", at = @At("RETURN"), require = 0, allow = 1)
    private void exile$blockRules(CallbackInfo ci) {
        exile$blocks = new ArrayList<>(dynamicBlockEntityWhitelist);
    }

    @Inject(method = "addDynamicEntityWhitelist", at = @At("RETURN"), require = 0, allow = 1)
    private void exile$entityRules(CallbackInfo ci) {
        exile$entities = new ArrayList<>(dynamicEntityWhitelist);
    }

    @WrapMethod(method = "isBlockEntityDynamicWhitelisted", require = 0, allow = 1)
    private boolean exile$checkBlock(@Coerce Object value, Operation<Boolean> original) {
        var rules = exile$blocks;
        if (rules == null && dynamicBlockEntityWhitelist.isEmpty()) return false;
        if (rules == null || rules.size() != dynamicBlockEntityWhitelist.size()) return original.call(value);
        return value instanceof BlockEntity block && exile$matches(rules, block);
    }

    @WrapMethod(method = "isEntityDynamicWhitelisted", require = 0, allow = 1)
    private boolean exile$checkEntity(@Coerce Object value, Operation<Boolean> original) {
        var rules = exile$entities;
        if (rules == null && dynamicEntityWhitelist.isEmpty()) return false;
        if (rules == null || rules.size() != dynamicEntityWhitelist.size()) return original.call(value);
        return value instanceof Entity entity && exile$matches(rules, entity);
    }

    @Unique
    private static <T> boolean exile$matches(List<Function<T, Boolean>> rules, T value) {
        for (int i = 0; i < rules.size(); i++) if (rules.get(i).apply(value)) return true;
        return false;
    }
}
