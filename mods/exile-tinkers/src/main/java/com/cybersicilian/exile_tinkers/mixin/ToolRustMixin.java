package com.cybersicilian.exile_tinkers.mixin;

import com.cybersicilian.exile_tinkers.chem.ToolCorrosion;
import javax.annotation.Nullable;
import com.cybersicilian.exile_tinkers.station.ToolBrace;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.helper.ToolDamageUtil;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * Rust (#982, {@code chem/ToolCorrosion}): every wear a Tinkers tool or armour piece takes goes through the
 * five-argument {@link ToolDamageUtil#damage} (the one with the {@link ModifierId}): the four-argument one delegates to
 * it, and {@code damageAnimated} (mining, hitting, armour) and {@code damageLauncher} (bows) call it directly, as the
 * Neo Tinkers 3.12.1 jar's bytecode shows. So the amount is read there, before the tool's own modifiers reduce it: a
 * piece that is mostly iron, used wet and not oiled, takes twice the wear. {@code require = 0}: if another Tinkers build moves the
 * method, rust is off and nothing else breaks.
 */
@Mixin(value = ToolDamageUtil.class, remap = false)
abstract class ToolRustMixin {
    @Inject(method="damage(Lslimeknights/tconstruct/library/tools/nbt/IToolStackView;ILnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lslimeknights/tconstruct/library/modifiers/ModifierId;)Z",
            at=@At("HEAD"),cancellable=true)
    private static void exile_tinkers$spend(IToolStackView tool,int amount,LivingEntity user,ItemStack stack,
                                            ModifierId cause,CallbackInfoReturnable<Boolean> result) {
        if (ToolBrace.spend(tool,amount)) result.setReturnValue(true);
    }

    @Inject(method="repair",at=@At("RETURN"))
    private static void exile_tinkers$repair(IToolStackView tool,int amount,CallbackInfo ci) {
        if (amount>0) ToolBrace.repaired(tool);
    }

    @ModifyVariable(
            method = "damage(Lslimeknights/tconstruct/library/tools/nbt/IToolStackView;ILnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lslimeknights/tconstruct/library/modifiers/ModifierId;)Z",
            at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private static int exile_tinkers$rust(int amount, IToolStackView tool, int sameAmount, @Nullable LivingEntity entity,
                                          @Nullable ItemStack stack, @Nullable ModifierId cause) {
        return ToolCorrosion.wear(tool, amount, entity, stack);
    }
}
