package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.PrizeRoll;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer;
import net.minecraft.world.level.storage.loot.providers.number.NumberProvider;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LootPool.class)
abstract class PrizePoolMixin {
    @Shadow @Final private List<LootPoolEntryContainer> entries;

    @Inject(method="addRandomItem",at=@At("HEAD"),cancellable=true)
    private void exile$choose(Consumer<ItemStack> out,LootContext context,CallbackInfo ci) {
        if (!PrizeRoll.active(context)) return;
        PrizeRoll.choose(entries,context,out);
        ci.cancel();
    }

    @WrapOperation(method="addRandomItems",at=@At(value="INVOKE",
            target="Lnet/minecraft/world/level/storage/loot/providers/number/NumberProvider;getInt(Lnet/minecraft/world/level/storage/loot/LootContext;)I"))
    private int exile$rolls(NumberProvider n,LootContext context,Operation<Integer> ordinary) {
        return PrizeRoll.active(context) ? PrizeRoll.count(n,context) : ordinary.call(n,context);
    }
}
