package com.cybersicilian.exile.compat.mixin.gravestone;

import com.cybersicilian.exile.compat.gravestone.DeathLikeness;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import de.maxhenkel.gravestone.corelib.death.Death;
import de.maxhenkel.gravestone.tileentity.GraveStoneTileEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/** A grave carries the name of the character in it. */
@Mixin(value = GraveStoneTileEntity.class, remap = false)
public abstract class GraveNameMixin implements com.cybersicilian.exile_core.skills.Undertaking.Grave {
    @Override public java.util.UUID buriedCharacter() {
        var who=memory().getCompound("character");
        return who.hasUUID("id") ? who.getUUID("id") : null;
    }

    @Override public java.util.UUID deathId() { return death==null ? null : death.getId(); }
    @Override public net.minecraft.nbt.CompoundTag memory() {
        return death==null ? new net.minecraft.nbt.CompoundTag() : DeathLikeness.of(death);
    }
    @Override public java.util.List<net.minecraft.world.item.ItemStack> goods() {
        return death==null ? java.util.List.of() : death.getAllItems();
    }

    @Override public void carve(String line) {
        ((GraveStoneTileEntity)(Object)this).setCustomName(net.minecraft.network.chat.Component.literal(line));
    }

    @org.spongepowered.asm.mixin.injection.Inject(method="getGraveName",at=@At("RETURN"),cancellable=true,remap=false)
    private void exile_compat$inscription(org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<net.minecraft.network.chat.Component> result) {
        var stone=(GraveStoneTileEntity)(Object)this;
        if (death==null || stone.getCustomName()==null || death.getPlayerName().isEmpty()) return;
        result.setReturnValue(net.minecraft.network.chat.Component.literal(DeathLikeness.name(death,death.getPlayerName()))
                .append(" · ").append(stone.getCustomName()));
    }

    @Shadow(remap = false)
    protected Death death;

    @ModifyExpressionValue(method = {"getGraveName", "getDefaultName"}, remap = false, at = @At(value = "INVOKE",
            target = "Lde/maxhenkel/gravestone/corelib/death/Death;getPlayerName()Ljava/lang/String;"))
    private String exile_compat$name(String account) { return DeathLikeness.name(death, account); }
}
