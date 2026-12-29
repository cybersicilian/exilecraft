package com.cybersicilian.exile_core.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Suppress only the CBC barrel-charge roll for the swabbed shot. Obstructions and overloads still matter. */
@Pseudo
@Mixin(targets = "rbasamoyai.createbigcannons.cannon_control.contraption.MountedBigCannonContraption", remap = false)
abstract class CannonSwabMixin {
    @Unique private boolean exile$swabbed;
    @Unique private Entity exile$firingGun;

    @Inject(method="squibBlocks",at=@At("RETURN"),require=0)
    private void exile$stuck(net.minecraft.core.BlockPos first, java.util.List<?> rounds,
            net.minecraft.core.HolderLookup.Provider provider,CallbackInfo ci){
        if(exile$firingGun!=null && !rounds.isEmpty()){
            var d=exile$firingGun.getPersistentData();
            d.putLong("exile_squib",first.asLong());
            d.putInt("exile_stuck",rounds.size());
        }
    }

    @WrapOperation(method="fireShot",at=@At(value="INVOKE",
            target="Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"),require=0)
    private boolean exile$shell(ServerLevel l,Entity entity,Operation<Boolean> original){
        if(exile$firingGun!=null && entity instanceof net.minecraft.world.entity.projectile.Projectile shot)
            com.cybersicilian.exile_core.skills.Artillery.launched(exile$firingGun,shot);
        return original.call(l,entity);
    }

    @Inject(method="fireShot",at=@At("RETURN"),require=0)
    private void exile$done(CallbackInfo ci){exile$firingGun=null;}


    @Inject(method = "fireShot", at = @At("HEAD"), require = 0)
    private void exile$check(ServerLevel level, @Coerce Entity gun, CallbackInfo ci) {
        exile$firingGun=gun;
        var d = gun.getPersistentData();
        exile$swabbed = d.getBoolean("exile_swabbed");
        d.remove("exile_swabbed");
    }

    @WrapOperation(method = "fireShot",
            at = @At(value = "INVOKE",
                    target = "Lrbasamoyai/createbigcannons/cannon_control/contraption/"
                             + "MountedBigCannonContraption;rollBarrelBurst(Lnet/minecraft/util/RandomSource;)Z"),
            require = 0)
    private boolean exile$burst(RandomSource random, Operation<Boolean> original) {
        return !exile$swabbed && original.call(random);
    }
}
