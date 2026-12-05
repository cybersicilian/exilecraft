package com.cybersicilian.exile_core.defense;

import net.minecraft.util.Mth;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.HolderLookup;
import com.cybersicilian.exile_core.part.Turned;
import com.cybersicilian.exile_core.part.PartState;
import com.cybersicilian.exile_core.part.Moves;
import com.cybersicilian.exile_core.keep.KeepsState;

import com.cybersicilian.exile.rules.Turrets;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * A turret's brain: every {@link Turrets.Profile#interval()} ticks it looks for the hostile to shoot
 * ({@link Turrets#pick}: in range, in sight, raiders first), aims ({@link Turrets#aim}), draws one round from the
 * containers touching it and hands both to its {@link Launcher}. It keeps no ammo of its own. Its parts follow: the head's
 * turn and pitch, the shot's kick, whether a round is ready, how many there are, and the lever.
 */
@KeepsState.Exempt("saves nothing: rounds are drawn from the containers touching it")
public final class TurretBlockEntity extends BlockEntity implements Moves {
    public static final int YAW = 0, PITCH = 1, KICK = 2, LOADED = 3, ROUNDS = 4, READY = 5, LEVER = 6;

    /**
     * Exile Legends tags each invader's persistent data with its run's UUID under this key
     * ({@code InvasionSpawner.TAG}); read by name so Core needs no Legends classes.
     */
    static final String INVADER = "exile_legends_invasion";

    /** Rounds at which the dial and the hopper stand full. */
    static final int FULL = 64;

    private final PartState parts = new PartState(7).rest(PITCH, 0.5f);
    private long last = Long.MIN_VALUE / 2;

    public TurretBlockEntity(BlockPos pos, BlockState state) {
        super(DefenseRegistry.TURRET_BE.get(), pos, state);
    }

    @Override
    public PartState parts() { return parts; }

    @Override
    public float want(int part) {
        return part == LEVER ? getBlockState().getValue(TurretBlock.POWERED) ? 1 : 0 : parts.target(part);
    }

    @Override
    public boolean triggerEvent(int part, int value) { return parts.event(this, part, value) || super.triggerEvent(part, value); }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        parts.write(tag);
        return tag;
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("parts")) parts.read(tag);
    }

    private Launcher launcher() {
        return getBlockState().getBlock() instanceof TurretBlock t ? t.launcher() : null;
    }

    static void serverTick(net.minecraft.world.level.Level lvl, BlockPos pos, BlockState state, TurretBlockEntity be) {
        if (lvl instanceof ServerLevel level) be.tick(level, pos);
    }

    void tick(ServerLevel level, BlockPos pos) {
        Launcher launcher = launcher();
        if (launcher == null) return;
        Turrets.Profile p = launcher.profile();
        long now = level.getGameTime();
        if (!Turrets.ready(now, last, p.interval())) return;
        last = now;
        Vec3 muzzle = launcher.muzzle(level, pos);
        int rounds = rounds(level, pos, launcher);
        parts.set(this, READY, muzzle == null ? 0 : 1);
        parts.set(this, LOADED, rounds > 0 ? 1 : 0);
        parts.set(this, ROUNDS, rounds / (float) FULL);
        if (muzzle == null || launcher.drawsRounds() && !hasRound(level, pos, launcher)) {
            launcher.idle(level, pos);
            return;
        }
        LivingEntity target = target(level, muzzle, p.range());
        Turrets.Aim aim = target == null ? null : aimAt(muzzle, target, p);
        if (aim == null) {
            launcher.idle(level, pos);
            return;
        }
        parts.set(this, YAW, Mth.positiveModulo((Turned.facing(getBlockState()).toYRot() - (float) aim.yaw()) / 360, 1));
        parts.set(this, PITCH, ((float) aim.elevation() + 90) / 180);
        ItemStack round = launcher.drawsRounds() ? draw(level, pos, launcher) : ItemStack.EMPTY;
        if (launcher.drawsRounds() && round.isEmpty()) return;
        if (launcher.fire(level, pos, muzzle, target, aim, round)) parts.pulse(this, KICK);
        else if (!round.isEmpty()) giveBack(level, pos, round);
    }

    static Turrets.Aim aimAt(Vec3 muzzle, LivingEntity target, Turrets.Profile p) {
        Vec3 at = target.getBoundingBox().getCenter();
        return Turrets.aim(at.x - muzzle.x, at.y - muzzle.y, at.z - muzzle.z, p.speed(), p.gravity());
    }

    /** The hostile to shoot, or {@code null}. */
    static LivingEntity target(ServerLevel level, Vec3 muzzle, double range) {
        List<Mob> mobs = level.getEntitiesOfClass(Mob.class, AABB.ofSize(muzzle, range * 2, range * 2, range * 2),
                m -> m.isAlive() && m instanceof Enemy);
        List<Turrets.Candidate> candidates = new ArrayList<>(mobs.size());
        for (Mob m : mobs) {
            Vec3 at = m.getBoundingBox().getCenter();
            candidates.add(new Turrets.Candidate(at.x - muzzle.x, at.y - muzzle.y, at.z - muzzle.z, raider(m), inSight(level, muzzle, at)));
        }
        int i = Turrets.pick(candidates, range);
        return i < 0 ? null : mobs.get(i);
    }

    /** An invasion's army, or a vanilla raid's. */
    static boolean raider(Mob m) {
        return m.getPersistentData().hasUUID(INVADER) || m instanceof Raider r && r.hasActiveRaid();
    }

    static boolean inSight(ServerLevel level, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                net.minecraft.world.phys.shapes.CollisionContext.empty())).getType() == HitResult.Type.MISS;
    }

    // --- ammo from the containers touching the turret ---

    private static boolean hasRound(ServerLevel level, BlockPos pos, Launcher launcher) {
        for (IItemHandler h : neighbours(level, pos)) {
            for (int i = 0; i < h.getSlots(); i++) if (launcher.accepts(h.getStackInSlot(i)) && !h.extractItem(i, 1, true).isEmpty()) return true;
        }
        return false;
    }

    private static ItemStack draw(ServerLevel level, BlockPos pos, Launcher launcher) {
        for (IItemHandler h : neighbours(level, pos)) {
            for (int i = 0; i < h.getSlots(); i++) {
                if (!launcher.accepts(h.getStackInSlot(i))) continue;
                ItemStack got = h.extractItem(i, 1, false);
                if (!got.isEmpty()) return got;
            }
        }
        return ItemStack.EMPTY;
    }

    private static void giveBack(ServerLevel level, BlockPos pos, ItemStack round) {
        for (IItemHandler h : neighbours(level, pos)) {
            round = ItemHandlerHelper.insertItemStacked(h, round, false);
            if (round.isEmpty()) return;
        }
        net.minecraft.world.Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1, pos.getZ() + 0.5, round);
    }

    /** What the turret sees now, for a failing test's message. */
    static String explain(ServerLevel level, BlockPos pos) {
        Launcher launcher = level.getBlockEntity(pos) instanceof TurretBlockEntity be ? be.launcher() : null;
        if (launcher == null) return "no turret block entity";
        Vec3 muzzle = launcher.muzzle(level, pos);
        if (muzzle == null) return "no muzzle";
        List<Mob> mobs = level.getEntitiesOfClass(Mob.class, AABB.ofSize(muzzle, 32, 32, 32), m -> m.isAlive() && m instanceof Enemy);
        StringBuilder b = new StringBuilder("rounds=" + rounds(level, pos, launcher) + " hasRound=" + hasRound(level, pos, launcher)
                + " muzzle=" + muzzle + " hostiles=");
        for (Mob m : mobs) {
            Vec3 at = m.getBoundingBox().getCenter();
            b.append(m.getType().toShortString()).append('@').append(at).append(" sight=").append(inSight(level, muzzle, at)).append("; ");
        }
        return b.toString();
    }

    /** Rounds the containers touching the turret hold for its launcher (the block's use shows it). */
    static int rounds(ServerLevel level, BlockPos pos, Launcher launcher) {
        int n = 0;
        for (IItemHandler h : neighbours(level, pos)) {
            for (int i = 0; i < h.getSlots(); i++) {
                ItemStack s = h.getStackInSlot(i);
                if (launcher.accepts(s)) n += s.getCount();
            }
        }
        return n;
    }

    private static List<IItemHandler> neighbours(ServerLevel level, BlockPos pos) {
        List<IItemHandler> out = new ArrayList<>(6);
        for (Direction d : Direction.values()) {
            IItemHandler h = level.getCapability(Capabilities.ItemHandler.BLOCK, pos.relative(d), d.getOpposite());
            if (h != null) out.add(h);
        }
        return out;
    }
}
