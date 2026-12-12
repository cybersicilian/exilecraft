package com.cybersicilian.exile.compat.mixin.vitae;

import com.cybersicilian.exile_core.character.Characters;
import java.util.UUID;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * NeoVitae's other owners name the character (#2841, per character): a teleposer focus's and a demon lantern's
 * binding, and a master ritual stone's owner (whose network a running ritual drains, played or not). Each read
 * {@code Player.getUUID} for it; here it is {@link Characters#id}. A sanguine crafter keeps its account owner, which
 * its chunk loading matches on log-in; while that account plays, its drain reaches the character's network through
 * {@link VitaeNetworkMixin}.
 */
@Pseudo
@Mixin(targets = {
        "com.breakinblocks.neovitae.common.item.TeleposerFocusItem",
        "com.breakinblocks.neovitae.common.block.DemonLanternBlock",
        "com.breakinblocks.neovitae.common.blockentity.MasterRitualStoneBlockEntity"}, remap = false)
public abstract class VitaeOwnerIdMixin {
    @Redirect(method = {"useOn", "setPlacedBy", "activateRitual", "forceActivateRitual"}, require = 0,
            expect = 0, at = @At(value = "INVOKE", remap = false,
            target = "Lnet/minecraft/world/entity/player/Player;getUUID()Ljava/util/UUID;"))
    private UUID exile_compat$ownerCharacter(Player player) {
        return Characters.id(player);
    }
}
