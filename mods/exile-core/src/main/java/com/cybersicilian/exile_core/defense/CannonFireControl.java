package com.cybersicilian.exile_core.defense;

import com.cybersicilian.exile.rules.Turrets;
import com.cybersicilian.exile_core.compat.cbc.CbcMounts;
import com.cybersicilian.exile_core.storage.StorageRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Fire control for a Create Big Cannons mount (Act 3): placed on the mount's firing side, it points the mounted
 * cannon at the target ({@link CbcMounts#aim}) and powers the mount while it has one, so an autocannon keeps firing
 * and a big cannon fires once per signal. It feeds the mount from the munitions racks (or any container) touching it,
 * through the mount's own item handler, so loading stays CBC's: whatever the cannon accepts goes in. CBC remains the
 * pack's one mounted-gun family; this only lays and triggers it.
 */
public final class CannonFireControl implements Launcher {
    @Override
    public Turrets.Profile profile() { return Turrets.CANNON; }

    @Override
    public boolean accepts(ItemStack stack) { return stack.is(StorageRegistry.ammoTag("munitions")); }

    @Override
    public boolean drawsRounds() { return false; }

    @Override
    public Vec3 muzzle(ServerLevel level, BlockPos pos) {
        Direction d = CbcMounts.mountNextTo(level, pos);
        if (d == null) return null;
        BlockPos mount = pos.relative(d);
        return CbcMounts.running(level, mount) ? Vec3.atCenterOf(mount).add(0, 1.5, 0) : null;
    }

    @Override
    public boolean fire(ServerLevel level, BlockPos pos, Vec3 muzzle, LivingEntity target, Turrets.Aim aim, ItemStack round) {
        Direction d = CbcMounts.mountNextTo(level, pos);
        if (d == null) return false;
        BlockPos mount = pos.relative(d);
        load(level, pos, mount, d);
        if (!CbcMounts.aim(level, mount, aim.yaw(), aim.elevation())) return false;
        power(level, pos, true);
        return true;
    }

    @Override
    public void idle(ServerLevel level, BlockPos pos) { power(level, pos, false); }

    private static void power(ServerLevel level, BlockPos pos, boolean on) {
        BlockState s = level.getBlockState(pos);
        if (!s.hasProperty(TurretBlock.POWERED) || s.getValue(TurretBlock.POWERED) == on) return;
        level.setBlock(pos, s.setValue(TurretBlock.POWERED, on), 3);
        level.updateNeighborsAt(pos, s.getBlock());
    }

    /** Moves munitions from the containers touching fire control into the mount, as much as the cannon takes. */
    private void load(ServerLevel level, BlockPos pos, BlockPos mount, Direction toMount) {
        IItemHandler into = level.getCapability(Capabilities.ItemHandler.BLOCK, mount, toMount.getOpposite());
        if (into == null) return;
        for (Direction d : Direction.values()) {
            if (d == toMount) continue;
            IItemHandler from = level.getCapability(Capabilities.ItemHandler.BLOCK, pos.relative(d), d.getOpposite());
            if (from == null) continue;
            for (int i = 0; i < from.getSlots(); i++) {
                ItemStack s = from.getStackInSlot(i);
                if (s.isEmpty() || !accepts(s)) continue;
                ItemStack offer = from.extractItem(i, s.getCount(), true);
                ItemStack left = net.neoforged.neoforge.items.ItemHandlerHelper.insertItemStacked(into, offer, true);
                int n = offer.getCount() - left.getCount();
                if (n <= 0) continue;
                ItemStack moved = from.extractItem(i, n, false);
                ItemStack back = net.neoforged.neoforge.items.ItemHandlerHelper.insertItemStacked(into, moved, false);
                if (!back.isEmpty()) net.neoforged.neoforge.items.ItemHandlerHelper.insertItemStacked(from, back, false);
            }
        }
    }
}
