package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.skills.NightPerks;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.ContainerOpenersCounter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Keep normal lids, comparators, ownership and inventory checks. Mute only this opening and its matching close. */
@Mixin(ContainerOpenersCounter.class)
abstract class LarderMixin {
    @Unique private boolean exile$quiet;

    @WrapOperation(method = "incrementOpeners", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/entity/ContainerOpenersCounter;onOpen(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V"))
    private void exile$open(ContainerOpenersCounter counter, Level level, BlockPos pos, BlockState state,
                            Operation<Void> call, Player player, Level world, BlockPos at, BlockState block) {
        exile$quiet = NightPerks.larder(player,level,pos);
        if (exile$quiet) NightPerks.silent(() -> call.call(counter,level,pos,state));
        else call.call(counter,level,pos,state);
    }

    @WrapOperation(method = {"decrementOpeners","recheckOpeners"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/entity/ContainerOpenersCounter;onClose(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V"))
    private void exile$close(ContainerOpenersCounter counter, Level level, BlockPos pos, BlockState state, Operation<Void> call) {
        if (exile$quiet) NightPerks.silent(() -> call.call(counter,level,pos,state));
        else call.call(counter,level,pos,state);
    }

    @WrapWithCondition(method = {"incrementOpeners","decrementOpeners","recheckOpeners"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;gameEvent(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/Holder;Lnet/minecraft/core/BlockPos;)V"))
    private boolean exile$noise(Level level, Entity source, Holder<GameEvent> event, BlockPos pos) {
        if (event == GameEvent.CONTAINER_OPEN && source == null) exile$quiet = false;
        boolean sound = !exile$quiet;
        if (event == GameEvent.CONTAINER_CLOSE) exile$quiet = false;
        return sound;
    }
}
