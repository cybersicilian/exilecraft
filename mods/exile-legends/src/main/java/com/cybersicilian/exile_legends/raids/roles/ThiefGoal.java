package com.cybersicilian.exile_legends.raids.roles;

import com.cybersicilian.exile_legends.raids.invasion.InvasionLeader;
import java.util.ArrayList;
import java.util.EnumSet;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * A thief (docs/invasions-and-defense.md: it goes for the stores, takes a stack and runs for the edge of town; carries it
 * until killed): it goes for the nearest store with anything in it, not a strongbox ({@link RaiderRoles#STRONGBOXES}),
 * lifts its biggest stack into its hand, where everyone can see it, and walks out away from the target. The Gleaning's
 * elder goes instead for the store holding the biggest stack round it ({@link #find}). Killed, it drops
 * the stack whole; past {@link #GONE} blocks out it is gone with it. It runs from a fight rather than stand in one: a thief
 * can be caught.
 */
final class ThiefGoal extends Goal {
    /** Persistent-data key: it carries a stolen stack. */
    static final String LOOT = "exile_legends.thief_loot";
    /** How far round it a thief looks for stores. */
    static final int STORES = 16;
    /** How often it looks (ticks). */
    static final int LOOK = 40;
    /** Within this many blocks of a store it lifts from it. */
    static final double TAKE = 2.5;
    /** A thief this far from the target is gone with what it took. */
    static final double GONE = 48;
    private final Mob mob;
    @Nullable
    private BlockPos store;
    private int look;

    ThiefGoal(Mob mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    boolean carrying() {
        return carrying(mob);
    }

    /** Whether {@code m} carries a stolen stack. */
    static boolean carrying(Mob m) {
        return m.getPersistentData().getBoolean(LOOT);
    }

    @Override
    public boolean canUse() {
        if (carrying()) return true;
        if (--look > 0) return false;
        look = LOOK;
        store = find();
        return store != null;
    }

    @Override
    public boolean canContinueToUse() {
        return carrying() || (store != null && mob.level() instanceof ServerLevel level && stocked(level, store));
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (!(mob.level() instanceof ServerLevel level)) return;
        if (carrying()) {
            run();
            return;
        }
        if (store == null) return;
        if (mob.distanceToSqr(Vec3.atCenterOf(store)) <= TAKE * TAKE) {
            take(level, store);
        } else if (mob.getNavigation().isDone() || mob.tickCount % 20 == 0) {
            mob.getNavigation().moveTo(store.getX() + 0.5, store.getY(), store.getZ() + 0.5, 1.1);
        }
    }

    /** Out along the line from the target through the thief, until it is gone. */
    private void run() {
        Vec3 from = RaiderRoles.goal(mob).map(Vec3::atCenterOf).orElse(mob.position());
        Vec3 away = new Vec3(mob.getX() - from.x, 0, mob.getZ() - from.z);
        if (away.length() > GONE) {
            // An ender thief blinks away with the stack (the Gleaning's elder, #1166): the puff says it is gone.
            if (mob instanceof EnderMan && mob.level() instanceof ServerLevel level) {
                level.sendParticles(ParticleTypes.PORTAL, mob.getX(), mob.getY() + mob.getBbHeight() / 2, mob.getZ(), 40, 0.4, 0.8, 0.4, 0.4);
                level.playSound(null, mob.blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.5F, 0.8F);
            }
            mob.discard();
            return;
        }
        if (!mob.getNavigation().isDone()) return;
        Vec3 dir = away.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : away.normalize();
        mob.getNavigation().moveTo(mob.getX() + dir.x * 16, mob.getY(), mob.getZ() + dir.z * 16, 1.2);
    }

    /** Lifts the biggest stack from the store into its hand; killed, it drops it whole. */
    private void take(ServerLevel level, BlockPos at) {
        IItemHandler h = level.getCapability(Capabilities.ItemHandler.BLOCK, at, null);
        store = null;
        if (h == null) return;
        int best = -1, most = 0;
        for (int i = 0; i < h.getSlots(); i++) {
            int n = h.getStackInSlot(i).getCount();
            if (n > most) {
                most = n;
                best = i;
            }
        }
        if (best < 0) return;
        ItemStack got = h.extractItem(best, most, false);
        if (got.isEmpty()) return;
        mob.setItemSlot(EquipmentSlot.MAINHAND, got);
        mob.setDropChance(EquipmentSlot.MAINHAND, 2.0F);
        mob.getPersistentData().putBoolean(LOOT, true);
        mob.swing(InteractionHand.MAIN_HAND);
        mob.getNavigation().stop();
        level.playSound(null, at, SoundEvents.ITEM_PICKUP, SoundSource.HOSTILE, 1F, 0.8F);
    }

    /**
     * The nearest store round it with anything in it that isn't a strongbox. The Gleaning's elder (an invasion leader,
     * #2994) is greedier: it passes the near stores by for the one holding the biggest stack, the nearer of two that tie.
     */
    @Nullable
    private BlockPos find() {
        if (!(mob.level() instanceof ServerLevel level)) return null;
        boolean greedy = InvasionLeader.leader(mob);
        BlockPos at = mob.blockPosition();
        BlockPos best = null;
        double near = STORES * STORES;
        int most = 0;
        int cx = at.getX() >> 4, cz = at.getZ() >> 4;
        for (int x = cx - 1; x <= cx + 1; x++) {
            for (int z = cz - 1; z <= cz + 1; z++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (BlockPos p : new ArrayList<>(chunk.getBlockEntities().keySet())) {
                    double d = p.distSqr(at);
                    if (d >= STORES * STORES || (!greedy && d >= near) || level.getBlockState(p).is(RaiderRoles.STRONGBOXES)) continue;
                    int n = biggest(level, p);
                    if (n == 0 || (greedy && (n < most || (n == most && d >= near)))) continue;
                    best = p.immutable();
                    near = d;
                    most = n;
                }
            }
        }
        return best;
    }

    private static boolean stocked(ServerLevel level, BlockPos p) {
        IItemHandler h = level.getCapability(Capabilities.ItemHandler.BLOCK, p, null);
        if (h == null) return false;
        for (int i = 0; i < h.getSlots(); i++) if (!h.getStackInSlot(i).isEmpty()) return true;
        return false;
    }

    /** The size of the biggest stack in the store at {@code p}; 0 if it holds nothing or isn't a store. */
    private static int biggest(ServerLevel level, BlockPos p) {
        IItemHandler h = level.getCapability(Capabilities.ItemHandler.BLOCK, p, null);
        if (h == null) return 0;
        int most = 0;
        for (int i = 0; i < h.getSlots(); i++) most = Math.max(most, h.getStackInSlot(i).getCount());
        return most;
    }
}
