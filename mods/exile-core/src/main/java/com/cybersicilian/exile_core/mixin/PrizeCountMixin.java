package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.PrizeRoll;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.providers.number.NumberProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SetItemCountFunction.class)
abstract class PrizeCountMixin {
    @WrapOperation(method="run",at=@At(value="INVOKE",
            target="Lnet/minecraft/world/level/storage/loot/providers/number/NumberProvider;getInt(Lnet/minecraft/world/level/storage/loot/LootContext;)I"))
    private int exile$quantity(NumberProvider n,LootContext context,Operation<Integer> ordinary) {
        return PrizeRoll.active(context) ? PrizeRoll.count(n,context) : ordinary.call(n,context);
    }
}
