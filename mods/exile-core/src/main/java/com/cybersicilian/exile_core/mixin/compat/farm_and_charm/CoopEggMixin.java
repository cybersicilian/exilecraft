package com.cybersicilian.exile_core.mixin.compat.farm_and_charm;

import com.cybersicilian.exile_core.food.husbandry.Livestock;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.animal.Chicken;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "net.satisfy.farm_and_charm.core.block.entity.ChickenCoopBlockEntity", remap = false)
abstract class CoopEggMixin {
    @Shadow public abstract void addEgg();
    @Shadow public abstract int getEggCount();
    @Shadow public abstract List<CompoundTag> getStoredChickens();

    // The coop has already saved and discarded this hen. Reset her saved timer only if it accepted the egg.
    @Redirect(method = "addChicken", at = @At(value = "INVOKE",
            target = "Lnet/satisfy/farm_and_charm/core/block/entity/ChickenCoopBlockEntity;addEgg()V"), require = 1)
    private void exile$collectDueEgg(@Coerce Object coop, Chicken hen) {
        if (!Livestock.mayVisitCoop(hen)) return;
        CompoundTag saved = getStoredChickens().getLast();
        if (!saved.hasUUID("CapturedUUID") || !saved.getUUID("CapturedUUID").equals(hen.getUUID())
                || !saved.contains("EggLayTime", 3)) return;
        int before = getEggCount();
        addEgg();
        if (getEggCount() > before) saved.putInt("EggLayTime", hen.getRandom().nextInt(6000) + 6000);
    }
}
