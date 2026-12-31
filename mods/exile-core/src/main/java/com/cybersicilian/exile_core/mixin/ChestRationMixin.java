package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.OffMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Join the actual loot roll. Simply clicking a container or reopening an emptied chest never runs this. */
@Mixin(LootTable.class)
abstract class ChestRationMixin {
    @Inject(method = "fill", at = @At("TAIL"))
    private void exile$provisions(Container container, LootParams params, long seed, CallbackInfo ci) {
        if (container instanceof ChestBlockEntity chest
                && params.getOptionalParameter(LootContextParams.THIS_ENTITY) instanceof ServerPlayer p
                && chest.getLevel() == params.getLevel() && chest.getBlockPos().getCenter().equals(params.getOptionalParameter(LootContextParams.ORIGIN)))
            OffMap.ration(p,chest);
    }
}
