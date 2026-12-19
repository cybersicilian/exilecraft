package com.cybersicilian.exile_tinkers.mixin;

import com.cybersicilian.exile_tinkers.chem.ToolCorrosion;
import javax.annotation.Nullable;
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
    @ModifyVariable(
            method = "damage(Lslimeknights/tconstruct/library/tools/nbt/IToolStackView;ILnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lslimeknights/tconstruct/library/modifiers/ModifierId;)Z",
            at = @At("HEAD"), argsOnly = true, ordinal = 0, require = 0)
    private static int exile_tinkers$rust(int amount, IToolStackView tool, int sameAmount, @Nullable LivingEntity entity,
                                          @Nullable ItemStack stack, @Nullable ModifierId cause) {
        return ToolCorrosion.wear(tool, amount, entity, stack);
    }
}
