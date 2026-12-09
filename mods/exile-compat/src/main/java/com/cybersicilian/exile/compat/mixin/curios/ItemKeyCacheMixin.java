package com.cybersicilian.exile.compat.mixin.curios;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import top.theillusivec4.curios.Curios;
import top.theillusivec4.curios.api.SlotResult;

/**
 * Curios answers "is this item worn?" from a per-tick cache, but builds the cache's key first, on every call: a fresh
 * default stack of the item and a string of its id and every default component (1.3% of all allocation in #1358's
 * profile, through Iron's Spells, Superb Warfare, Goety and CelesTech, on both sides). The key is now built once per
 * item and kept; it is the same string, so Curios' own cache answers exactly as before (FPS pass, 4 Dec).
 */
@Pseudo
@Mixin(targets = "top.theillusivec4.curios.common.capability.CurioInventoryCapability", remap = false)
public abstract class ItemKeyCacheMixin {
    @Unique
    private static final Map<Item, String> exile_compat$keys = new ConcurrentHashMap<>();

    @Shadow(remap = false)
    public abstract Optional<SlotResult> findFirstCurio(Predicate<ItemStack> filter, String cacheKey);

    @Shadow(remap = false)
    public abstract List<SlotResult> findCurios(Predicate<ItemStack> filter, boolean includeInactive, String cacheKey);

    @Unique
    private static String exile_compat$key(Item item) {
        return exile_compat$keys.computeIfAbsent(item, i -> Curios.itemCacheKey(i.getDefaultInstance()));
    }

    @Inject(method = "findFirstCurio(Lnet/minecraft/world/item/Item;)Ljava/util/Optional;", at = @At("HEAD"),
            cancellable = true, remap = false)
    private void exile_compat$firstByKeptKey(Item item, CallbackInfoReturnable<Optional<SlotResult>> cir) {
        cir.setReturnValue(findFirstCurio(stack -> stack.getItem() == item, exile_compat$key(item)));
    }

    @Inject(method = "findCurios(Lnet/minecraft/world/item/Item;)Ljava/util/List;", at = @At("HEAD"),
            cancellable = true, remap = false)
    private void exile_compat$allByKeptKey(Item item, CallbackInfoReturnable<List<SlotResult>> cir) {
        cir.setReturnValue(findCurios(stack -> stack.getItem() == item, false, exile_compat$key(item)));
    }
}
