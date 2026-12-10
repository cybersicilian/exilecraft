package com.cybersicilian.exile.compat.mixin.names;

import com.cybersicilian.exile.compat.names.ChosenNames;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.List;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A name typed into another mod reaches a player by the character's name as well as the account's ({@link
 * ChosenNames}): a Supplementaries present's recipient (or its sender, to take it back), a Create Mobile Packages
 * address and a name on an Immersive Engineering turret's target list. The account's name, which these mods store
 * and compare, keeps working.
 */
@Pseudo
@Mixin(targets = {
        "net.mehvahdjukaar.supplementaries.common.block.tiles.PresentBlockTile",
        "de.theidler.create_mobile_packages.CMPHelper",
        "blusunrize.immersiveengineering.common.blocks.metal.TurretBlockEntity"
}, remap = false)
public abstract class TypedNameMixin {
    @WrapOperation(method = "canOpen", require = 0, expect = 0, at = @At(value = "INVOKE", remap = false,
            target = "Ljava/lang/String;equalsIgnoreCase(Ljava/lang/String;)Z"))
    private boolean exile_compat$presentForCharacter(String typed, String other, Operation<Boolean> original,
            @Local(argsOnly = true) Player player) {
        return original.call(typed, other) || ChosenNames.isCharacter(typed, player);
    }

    @WrapOperation(method = "doesAddressMatchPlayer", require = 0, expect = 0, at = @At(value = "INVOKE", remap = false,
            target = "Ljava/lang/String;equals(Ljava/lang/Object;)Z"))
    private static boolean exile_compat$addressedToCharacter(String address, Object account, Operation<Boolean> original,
            @Local(argsOnly = true) Player player) {
        return original.call(address, account) || ChosenNames.isCharacter(address, player);
    }

    @Inject(method = "isListedName", require = 0, expect = 0, at = @At("RETURN"), cancellable = true)
    private void exile_compat$listedAsCharacter(List<String> list, String account, CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()) return;
        String character = ChosenNames.ofAccountName(account);
        if (character != null && list.stream().anyMatch(character::equalsIgnoreCase)) cir.setReturnValue(true);
    }
}
