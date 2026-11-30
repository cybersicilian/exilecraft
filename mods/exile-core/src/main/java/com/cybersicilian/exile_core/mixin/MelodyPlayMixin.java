package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.event.NicheMods;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Striking up a song on an Immersive Melodies instrument trains Musicianship ({@link NicheMods#songStarted}, #1000).
 * The mod tracks a song's end only on the client, so the start is the act. Only vanilla types are named; Pseudo and
 * {@code require = 0}, so it is skipped without the mod and a renamed method only loses the XP.
 */
@Pseudo
@Mixin(targets = "immersive_melodies.item.InstrumentItem")
abstract class MelodyPlayMixin {
    @Inject(method = "play(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/Entity;)V",
            at = @At("HEAD"), require = 0)
    private void exile$song(ItemStack stack, ResourceLocation melody, Level level, Entity musician, CallbackInfo ci) {
        if (!level.isClientSide()) NicheMods.songStarted(musician, melody);
    }
}
