package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile_command.compat.CoreStores;
import com.cybersicilian.exile_command.role.DamageLedger;
import com.cybersicilian.exile_command.role.Task;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * Puts back what mobs and explosions took out of the town ({@link DamageLedger}): takes the block from the stores
 * near the gap, carries it there in hand and sets it as it was. A gap someone else has since filled is struck off.
 */
public final class Mender extends Work {
    /** How far a mender looks for gaps... */
    public static final int RANGE = 48;
    /** ...and how far round a gap it looks for the block to fill it. */
    public static final int STORES = 32;
    private static final int LOOK = 16;

    /** An item the stores lacked is not asked for again for 10 seconds. */
    private static final int LACK_RETRY = 200;
    private final java.util.Map<net.minecraft.world.item.Item, Long> lackedAt = new java.util.HashMap<>();
    private DamageLedger.Damage job;
    private ItemStack carried = ItemStack.EMPTY;
    private boolean lacking;

    public Mender(PathfinderMob mob) {
        super(mob);
    }

    @Override
    public boolean find() {
        ServerLevel level = (ServerLevel) mob.level();
        DamageLedger ledger = DamageLedger.get(level);
        List<DamageLedger.Damage> near = ledger.within(mob.blockPosition(), RANGE);
        lacking = false;
        for (DamageLedger.Damage d : near.subList(0, Math.min(LOOK, near.size()))) {
            BlockState now = level.getBlockState(d.pos());
            if (now.equals(d.state()) || !now.canBeReplaced()) {
                ledger.clear(d.pos()); // already back, or something else stands there now
                continue;
            }
            if (upperWaitingOnLower(ledger, d)) continue;
            if (d.cost() != Items.AIR) {
                Long lacked = lackedAt.get(d.cost());
                if (lacked != null && level.getGameTime() - lacked < LACK_RETRY) {
                    lacking = true;
                    continue;
                }
                ItemStack got = CoreStores.take(level, d.pos(), STORES, s -> s.is(d.cost()), 1);
                if (got.isEmpty()) {
                    lackedAt.put(d.cost(), level.getGameTime());
                    lacking = true;
                    continue;
                }
                carried = got;
                mob.setItemSlot(EquipmentSlot.MAINHAND, got.copyWithCount(1));
            }
            job = d;
            return true;
        }
        return false;
    }

    private static boolean upperWaitingOnLower(DamageLedger ledger, DamageLedger.Damage d) {
        return d.cost() == Items.AIR && ledger.at(d.pos().below()).isPresent();
    }

    @Override
    public boolean tick() {
        if (job == null) return false;
        if (!walk(job.pos(), 3.0)) return true;
        ServerLevel level = (ServerLevel) mob.level();
        place(level, job);
        BlockState s = job.state();
        if (s.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) && s.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER) {
            DamageLedger ledger = DamageLedger.get(level);
            ledger.at(job.pos().above()).ifPresent(o -> place(level, o));
        }
        carried = ItemStack.EMPTY;
        job = null;
        return false;
    }

    private void place(ServerLevel level, DamageLedger.Damage d) {
        if (level.getBlockState(d.pos()).canBeReplaced()) {
            level.setBlock(d.pos(), d.state(), 3);
            SoundType sound = d.state().getSoundType(level, d.pos(), mob);
            level.playSound(null, d.pos(), sound.getPlaceSound(), SoundSource.BLOCKS, sound.getVolume(), sound.getPitch());
            mob.swing(InteractionHand.MAIN_HAND);
        }
        DamageLedger.get(level).clear(d.pos());
    }

    @Override
    public void stop() {
        super.stop();
        if (!carried.isEmpty()) {
            ItemStack rest = CoreStores.put(mob.level(), job != null ? job.pos() : mob.blockPosition(), STORES, carried);
            if (!rest.isEmpty()) mob.spawnAtLocation(rest);
        }
        carried = ItemStack.EMPTY;
        job = null;
        mob.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
    }

    @Override
    public Task task() {
        return Task.REPAIRING; // it took the block from the stores when it set off
    }

    @Override
    public Task idleTask() {
        return lacking ? Task.WAITING_FOR_MATERIALS : Task.IDLE;
    }
}
