package com.cybersicilian.exile.compat.mixin.curios;

import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import com.cybersicilian.exile.compat.CuriosPredicateKeys;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import top.theillusivec4.curios.api.SlotResult;

/**
 * Goety, Botania and CelesTech ask Curios "is anything worn that matches this test?" with
 * {@code findFirstCurio(Predicate)}, which passes an empty cache key, so Curios walks every slot on every call, several
 * times a frame on the client (#2261 item 14, #1394). On the client only, a test that is a stateless lambda (its class
 * has no fields, so the JVM hands out one instance and its answer depends only on the stacks) now gets its own key and
 * goes through Curios' own per-tick cache, as an item lookup does. Capturing lambdas, other predicates and every server
 * call are untouched, so nothing a server decides can see an answer from earlier in the tick.
 */
@Pseudo
@Mixin(targets = "top.theillusivec4.curios.common.capability.CurioInventoryCapability", remap = false)
public abstract class PredicateKeyCacheMixin {
    @Shadow(remap = false)
    @Final
    LivingEntity livingEntity;

    @Shadow(remap = false)
    public abstract Optional<SlotResult> findFirstCurio(Predicate<ItemStack> filter, boolean includeInactive,
            String cacheKey);

    @Inject(method = "findFirstCurio(Ljava/util/function/Predicate;)Ljava/util/Optional;", at = @At("HEAD"),
            cancellable = true, remap = false)
    private void exile_compat$firstByPredicateKey(Predicate<ItemStack> filter,
            CallbackInfoReturnable<Optional<SlotResult>> cir) {
        if (livingEntity == null || !livingEntity.level().isClientSide()) {
            return;
        }
        String key = CuriosPredicateKeys.keyFor(filter);
        if (!key.isEmpty()) {
            cir.setReturnValue(findFirstCurio(filter, false, key));
        }
    }
}
