package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.FishingGround;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@org.spongepowered.asm.mixin.Pseudo
@Mixin(targets="com.li64.tide.registries.entities.misc.fishing.TideFishingHook",remap=false)
abstract class TideBaitMixin {
    @Shadow private int timeUntilLured;
    @Unique private boolean exile$live;

    @Inject(method="<init>(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/Level;IIFLnet/minecraft/world/item/ItemStack;)V", at=@At("RETURN"))
    private void exile$cast(net.minecraft.world.entity.EntityType<?> type, Player owner, Level level, int luck, int speed, float charge, ItemStack rod, CallbackInfo ci) {
        if (owner instanceof ServerPlayer p) {
            exile$live=FishingGround.arm(p,rod,(net.minecraft.world.entity.Entity)(Object)this);
        }
    }

    @Inject(method="catchingFish",at=@At("HEAD"))
    private void exile$liveBite(CallbackInfo ci) {
        if (exile$live && timeUntilLured>1) timeUntilLured--;
    }
}
