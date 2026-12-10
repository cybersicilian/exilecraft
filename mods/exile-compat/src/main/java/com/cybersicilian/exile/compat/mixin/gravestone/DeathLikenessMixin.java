package com.cybersicilian.exile.compat.mixin.gravestone;

import com.cybersicilian.exile.compat.gravestone.DeathLikeness;
import com.cybersicilian.exile_core.character.Likeness;
import de.maxhenkel.gravestone.corelib.death.Death;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A death keeps the character that died (docs/characters.md § Wherever you are shown) beside the account GraveStone
 * keys it by: its name, look and what it wore for looks, saved and sent with the death.
 */
@Mixin(value = Death.class, remap = false)
public abstract class DeathLikenessMixin implements DeathLikeness {
    @Unique private static final String EXILE_COMPAT$KEY = "ExileLikeness";
    @Unique private CompoundTag exile_compat$likeness = new CompoundTag();

    @Override
    public CompoundTag exile_compat$likeness() { return exile_compat$likeness; }

    @Override
    public void exile_compat$keep(CompoundTag likeness) { exile_compat$likeness = likeness; }

    @Inject(method = "fromPlayer", at = @At("RETURN"), remap = false)
    private static void exile_compat$died(Player player, CallbackInfoReturnable<Death> cir) {
        ((DeathLikeness) cir.getReturnValue()).exile_compat$keep(Likeness.of(player));
    }

    @Inject(method = "fromNBT", at = @At("RETURN"), remap = false)
    private static void exile_compat$load(HolderLookup.Provider provider, CompoundTag tag, CallbackInfoReturnable<Death> cir) {
        ((DeathLikeness) cir.getReturnValue()).exile_compat$keep(tag.getCompound(EXILE_COMPAT$KEY));
    }

    @Inject(method = "toNBT(Lnet/minecraft/core/HolderLookup$Provider;Z)Lnet/minecraft/nbt/CompoundTag;", at = @At("RETURN"),
            remap = false)
    private void exile_compat$save(HolderLookup.Provider provider, boolean withItems, CallbackInfoReturnable<CompoundTag> cir) {
        if (!exile_compat$likeness.isEmpty()) cir.getReturnValue().put(EXILE_COMPAT$KEY, exile_compat$likeness);
    }
}
