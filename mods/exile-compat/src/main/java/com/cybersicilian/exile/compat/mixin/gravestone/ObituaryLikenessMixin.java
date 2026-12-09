package com.cybersicilian.exile.compat.mixin.gravestone;

import com.cybersicilian.exile.compat.gravestone.DeathLikeness;
import com.cybersicilian.exile_core.character.Likeness;
import com.cybersicilian.exile_core.character.client.KnownFaces;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import de.maxhenkel.gravestone.corelib.death.Death;
import de.maxhenkel.gravestone.entity.DummyPlayer;
import de.maxhenkel.gravestone.gui.ObituaryScreen;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The obituary names and draws the character that died, as it looked then. A death from before that was kept shows the
 * account's character now.
 */
@Mixin(value = ObituaryScreen.class, remap = false)
public abstract class ObituaryLikenessMixin {
    @Shadow(remap = false)
    private Death death;

    @ModifyExpressionValue(method = "drawFirstPage", remap = false, at = @At(value = "INVOKE", ordinal = 0,
            target = "Lde/maxhenkel/gravestone/corelib/death/Death;getPlayerName()Ljava/lang/String;"))
    private String exile_compat$name(String account) {
        return DeathLikeness.name(death, KnownFaces.name(death.getPlayerUUID(), account));
    }

    @ModifyExpressionValue(method = "drawFirstPage", remap = false, at = @At(value = "NEW",
            target = "de/maxhenkel/gravestone/entity/DummyPlayer"))
    private DummyPlayer exile_compat$likeness(DummyPlayer standIn) {
        CompoundTag likeness = DeathLikeness.of(death);
        if (!likeness.isEmpty()) Likeness.wear(likeness, standIn);
        return standIn;
    }
}
