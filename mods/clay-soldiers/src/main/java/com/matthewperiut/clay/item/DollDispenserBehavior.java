package com.matthewperiut.clay.item;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DispenseItemBehavior;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.gameevent.GameEvent;

/** A dispenser places one doll in front of it. Dispensed soldiers have no owner. */
public class DollDispenserBehavior implements DispenseItemBehavior {
    @Override
    public ItemStack dispense(BlockSource source, ItemStack stack) {
        if (stack.getItem() instanceof SpawnDollItem doll) {
            ServerLevel level = source.level();
            BlockPos pos = source.pos();
            Direction facing = source.state().getValue(DispenserBlock.FACING);
            BlockPos spawnPos = pos.relative(facing);
            Entity entity = doll.pickType(level.random).spawn(level, stack, null, spawnPos, MobSpawnType.DISPENSER, false, false);
            if (entity != null) {
                level.playSound(null, pos, SoundEvents.GRAVEL_BREAK, SoundSource.BLOCKS, 1.0F, 1.0F);
                level.gameEvent(GameEvent.ENTITY_PLACE, spawnPos, GameEvent.Context.of(entity));
                stack.shrink(1);
            }
        }
        return stack;
    }
}
