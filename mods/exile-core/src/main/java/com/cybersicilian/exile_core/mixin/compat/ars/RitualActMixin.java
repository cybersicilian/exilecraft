package com.cybersicilian.exile_core.mixin.compat.ars;

import com.cybersicilian.exile_core.data.ActXpTable;
import com.hollingsworth.arsnouveau.common.block.tile.RitualBrazierTile;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** A player starting a ritual at the brazier trains Arcana ({@code ars_nouveau:ritual}, subject the ritual, #1030). */
@Mixin(value = RitualBrazierTile.class, remap = false)
abstract class RitualActMixin {
    @Unique
    private static final ResourceLocation exile$ACT = ResourceLocation.fromNamespaceAndPath("ars_nouveau", "ritual");

    @Inject(method = "startRitual(Lnet/minecraft/world/entity/player/Player;)V", at = @At(value = "INVOKE",
            target = "Lcom/hollingsworth/arsnouveau/api/ritual/AbstractRitual;onStart(Lnet/minecraft/world/entity/player/Player;)V"))
    private void exile$ritualAct(Player player, CallbackInfo ci) {
        RitualBrazierTile self = (RitualBrazierTile) (Object) this;
        if (player instanceof ServerPlayer p && self.ritual != null) ActXpTable.award(p, exile$ACT, self.ritual.getRegistryName(), 0);
    }
}
