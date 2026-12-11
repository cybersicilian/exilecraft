package org.thecelestialworkshop.celestisynth.mixin;

import org.thecelestialworkshop.celestisynth.api.item.CSWeapons;
import org.thecelestialworkshop.celestisynth.api.item.CSWeapon;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import org.thecelestialworkshop.celestisynth.util.StackTags;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import javax.annotation.Nullable;

@Mixin(Minecraft.class)
public class MinecraftMixin {

    @Shadow @Nullable public LocalPlayer player;

    private MinecraftMixin() {
        throw new IllegalAccessError("Attempted to instantiate a Mixin Class!");
    }

    @Inject(method = "handleKeybinds", at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/player/Inventory;selected:I", shift = At.Shift.BEFORE), cancellable = true)
    private void celestisynth$handleKeybinds(CallbackInfo info) {
        ItemStack selected = player.getInventory().getSelected();
        if (CSWeapons.of(selected) instanceof CSWeapon && StackTags.readElement(selected, CSWeapon.CS_CONTROLLER_TAG_ELEMENT).getBoolean(CSWeapon.ANIMATION_BEGUN_KEY)) {
            info.cancel();
        }
    }
}
