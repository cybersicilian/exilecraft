package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.FeatKit;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.LeadItem;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(LeadItem.class)
abstract class TieKnotMixin {
    @Redirect(method = "bindPlayerMobs", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Leashable;setLeashedTo(Lnet/minecraft/world/entity/Entity;Z)V"))
    private static void exile$tie(Leashable leash, Entity knot, boolean sync, Player player, Level level, BlockPos at) {
        leash.setLeashedTo(knot, sync);
        if (player instanceof ServerPlayer p && leash instanceof Entity mob && leash.getLeashHolder() == knot) {
            if (FeatKit.feat(p, "knot_master")) mob.getPersistentData().putLong("exile_firm_knot", at.asLong());
            else mob.getPersistentData().remove("exile_firm_knot");
        }
    }
}
