package com.cybersicilian.exile_core.mixin.compat.ars;

import com.cybersicilian.exile_core.spellcraft.deck.Sentries;
import com.hollingsworth.arsnouveau.common.block.tile.BasicSpellTurretTile;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A sentry plays its deck (#3398): when a spell turret is set off (a redstone pulse, or the timer turret's beat) and
 * it holds cards, the deck's next cast goes off through {@link Sentries#fire} in place of Ars' one sentence. A turret
 * with no cards casts as Ars has it. The rotating turret overrides this method with its own aim and is left alone;
 * {@link Sentries} lays no cards on it. Not required: if Ars renames the method the turret keeps its own cast and the
 * GameTest ({@code aSentryFiresAHolyCard}) says so.
 */
@Mixin(value = BasicSpellTurretTile.class, remap = false)
abstract class SentryDeckMixin {
    @Inject(method = "shootSpell()V", at = @At("HEAD"), cancellable = true, require = 0)
    private void exile$playDeck(CallbackInfo ci) {
        var tile = (BasicSpellTurretTile) (Object) this;
        if (tile.getLevel() instanceof ServerLevel level && Sentries.is(tile.getBlockState())
                && Sentries.fire(level, tile.getBlockPos())) ci.cancel();
    }
}
