package com.cybersicilian.exile_core.mixin.stack;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

/**
 * Reads an empty compound as no stack, without logging (#1841). {@code {}} is how
 * {@link ItemStack#OPTIONAL_CODEC} and {@code saveOptional} write the empty stack, yet several mods
 * (Create Big Cannons' shot, Deeper Darker's gloomslate pot, Goety's gravestone, all placed by the
 * Foundry) read theirs back through {@link ItemStack#parse}, which logs "No key id" for each. The
 * result is unchanged: parse already returned nothing for it.
 */
@Mixin(ItemStack.class)
abstract class ItemStackEmptyParseMixin {
    @Inject(method = "parse(Lnet/minecraft/core/HolderLookup$Provider;Lnet/minecraft/nbt/Tag;)Ljava/util/Optional;",
            at = @At("HEAD"), cancellable = true)
    private static void exile$emptyIsNoStack(HolderLookup.Provider registries, Tag tag,
                                             CallbackInfoReturnable<Optional<ItemStack>> cir) {
        if (tag instanceof CompoundTag compound && compound.isEmpty()) {
            cir.setReturnValue(Optional.empty());
        }
    }
}
