package com.cybersicilian.exile_core.mixin.compat.celestech;

import com.cybersicilian.exile_core.multiblock.installation.Installation;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Amend the loader's base list once, before its own wall and tier arithmetic and pack unification.
 * Both the hologram quote and payment use this list. In-place equipment upgrades do not repay it. */
@Mixin(targets = "com.crist.celestech.ensamblador.CosteBase", remap = false)
abstract class StructurePartsMixin {
    @ModifyReturnValue(method = "de(Lnet/minecraft/world/level/block/Block;)Ljava/util/List;",
            at = @At("RETURN"), remap = false)
    private static List<ItemStack> exile$addMachineStock(List<ItemStack> base, Block controller) {
        var plan = Installation.find(BuiltInRegistries.BLOCK.getKey(controller).toString());
        if (plan == null || plan.host() == null) return base;
        var parts = new ArrayList<>(base);
        var item = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(plan.itemId())).orElseThrow();
        if (plan.included() != null) {
            String material = plan.included().item();
            var paid = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(material));
            if (paid.isPresent()) {
                int total = 0;
                for (var stack : base) if (stack.is(paid.get())) total += stack.getCount();
                if (plan.includes(material, total)) parts.removeIf(stack -> stack.is(paid.get()));
            }
        }
        parts.add(new ItemStack(item, plan.count()));
        return parts;
    }
}
