package com.cybersicilian.exile_core.mixin.compat.quark;

import com.cybersicilian.exile_core.client.perf.DeferredHashMap;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.world.item.ItemStack;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The tooltip map is private to each stack, including stacks created only to index recipes. */
@Mixin(value = ItemStack.class, priority = 900)
abstract class CompactTooltipMixin {
    @WrapOperation(method = {"<init>(Ljava/lang/Void;)V", "<init>(Lnet/minecraft/world/level/ItemLike;ILnet/minecraft/core/component/PatchedDataComponentMap;)V"}, require = 0, allow = 2,
           at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD, remap = false,
                   target = "Lnet/minecraft/world/item/ItemStack;capturedAttributes:Ljava/util/Map;"))
    private void exile$lazyTooltip(ItemStack receiver, Map<?, ?> value, Operation<Void> write) {
        write.call(receiver, value != null && value.getClass() == HashMap.class && value.isEmpty()
                ? new DeferredHashMap<>() : value);
    }
}
