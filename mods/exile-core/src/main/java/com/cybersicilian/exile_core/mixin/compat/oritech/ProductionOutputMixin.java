package com.cybersicilian.exile_core.mixin.compat.oritech;

import com.cybersicilian.exile_core.progress.OperatorCredit;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Observe only committed deposits, never a recipe lookup, free space check or idle tick. */
@Pseudo
@Mixin(targets = {"rearth.oritech.block.entity.interaction.PowerPoleEntity",
        "rearth.oritech.block.entity.storage.UnstableContainerBlockEntity",
        "rearth.oritech.block.base.entity.PassiveGeneratorBlockEntity",
        "rearth.oritech.block.entity.reactor.ReactorControllerBlockEntity",
        "rearth.oritech.block.entity.interaction.DeepDrillEntity"}, remap = false)
abstract class ProductionOutputMixin {
    @ModifyExpressionValue(method = "outputEnergy", at = @At(value = "INVOKE",
            target = "Lrearth/oritech/api/energy/EnergyApi;transfer(Lrearth/oritech/api/energy/EnergyApi$EnergyStorage;Lrearth/oritech/api/energy/EnergyApi$EnergyStorage;JZ)Ljava/lang/Long;"),
            require = 0)
    private Long exile$sent(Long amount) {
        if (amount != null && amount > 0) OperatorCredit.completed((BlockEntity) (Object) this);
        return amount;
    }

    @ModifyExpressionValue(method = {"tick", "serverTick"}, at = @At(value = "INVOKE",
            target = "Lrearth/oritech/api/energy/containers/SimpleEnergyStorage;insertIgnoringLimit(JZ)J"),
            require = 0)
    private long exile$generated(long amount) {
        if (amount > 0) OperatorCredit.completed((BlockEntity) (Object) this);
        return amount;
    }

    @ModifyExpressionValue(method = "craftResult", at = @At(value = "INVOKE",
            target = "Lrearth/oritech/api/item/containers/SimpleInventoryStorage;insert(Lnet/minecraft/world/item/ItemStack;Z)I"),
            require = 0)
    private int exile$drilled(int amount) {
        if (amount > 0) OperatorCredit.completed((BlockEntity) (Object) this);
        return amount;
    }
}
