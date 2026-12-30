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

@Mixin(net.minecraft.world.entity.projectile.FishingHook.class)
abstract class LiveBaitMixin {
    @Shadow private int timeUntilLured;
    @Unique private boolean exile$live;

    @Inject(method="<init>(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/level/Level;II)V", at=@At("RETURN"))
    private void exile$cast(Player owner, Level level, int luck, int speed, CallbackInfo ci) {
        if (owner instanceof ServerPlayer p) {
            ItemStack rod=p.getMainHandItem().getItem() instanceof net.minecraft.world.item.FishingRodItem
                    ? p.getMainHandItem() : p.getOffhandItem();
            exile$live=FishingGround.arm(p,rod,(net.minecraft.world.entity.Entity)(Object)this);
        }
    }

    @Inject(method="catchingFish",at=@At("HEAD"))
    private void exile$liveBite(CallbackInfo ci) {
        if (exile$live && timeUntilLured>1) timeUntilLured--;
    }
}
