package com.cybersicilian.exile_core.defense;

import com.cybersicilian.exile_core.multiblock.form.SiteFrames;

import com.cybersicilian.exile_core.multiblock.panel.MachineHost;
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
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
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
 *
 * <p>What it keeps is its card's {@link Settings} (#1924), set from a Command Post: whom it shoots first, whether it
 * stands down, and whether the town's haulers keep its crate fed. They travel on the item, so a turret moved keeps them.
 */
public final class TurretBlockEntity extends BlockEntity implements Moves, KeepsState, MachineHost.Hosted, SiteFrames.Owner {
    private final SiteFrames.Binding frameSite=new SiteFrames.Binding(this);
    @Override public SiteFrames.Binding frameSite() { return frameSite; }
    @Override public void checkSiteSoon() { fort.refresh(); }
    public boolean supplyOpen() {
        return trap==null && !settings.stoodDown() && fort.online() && !fort.broken('M');
    }
    public boolean acceptsSupply(ItemStack offered) {
        if (!supplyOpen() || offered.isEmpty()) return false;
        var fuel=fort.plan().fuel();
        return fuel!=null ? fuel.accepts(offered) : launcher()!=null && launcher().accepts(offered);
    }
    public static final int YAW = 0, PITCH = 1, KICK = 2, LOADED = 3, ROUNDS = 4, READY = 5, LEVER = 6;

    /**
     * Exile Legends tags each invader's persistent data with its run's UUID under this key
     * ({@code InvasionSpawner.TAG}); read by name so Core needs no Legends classes.
     */
    static final String INVADER = "exile_legends_invasion";

    /** Rounds at which the dial and the hopper stand full. */
    static final int FULL = 64;

    /** A fed turret's crate is topped up to this many rounds, once it has fallen to {@link #FEED_BELOW}. */
    public static final int FEED_TO = 64, FEED_BELOW = 32;

    /**
     * A turret's card (#1924): whom it shoots first, whether it stands down (holds fire), and whether the town's haulers
     * keep the crate touching it stocked. A new turret is fed (fewer clicks: placing a turret with a crate beside it is
     * asking for it to be kept in rounds); the card switches it off.
     */
    public record Settings(Turrets.Priority priority, boolean stoodDown, boolean fed) {
        public static final Settings DEFAULT = new Settings(Turrets.Priority.RAIDERS, false, true);
    }

    private final Fortification fort = new Fortification();
    public Fortification fort() { return fort; }

    @Override public Optional<MachineHost> machineHost() {
        return trap==null ? fort.panel(this) : Optional.empty();
    }

    @Override public void setRemoved() {
        frameSite.close();
        if (level instanceof ServerLevel server) ListeningDrums.forget(server,worldPosition);
        super.setRemoved();
    }

    @Override public void onChunkUnloaded() {
        frameSite.close();
        if (level instanceof ServerLevel server) ListeningDrums.forget(server,worldPosition);
        super.onChunkUnloaded();
    }

    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    private final PartState parts = new PartState(7).rest(PITCH, 0.5f);
    private long last = Long.MIN_VALUE / 2;
    private Settings settings = Settings.DEFAULT;
    /** A spot a spotter called fire on (#2983), shelled until {@link #calledUntil}; not saved, a fire mission is short. */
    @javax.annotation.Nullable private Vec3 called;
    private long calledUntil;
    /** A structure's dart trap's mode (#1197), on trap blocks only; null on every base turret. */
    @javax.annotation.Nullable private final Trap trap;

    public TurretBlockEntity(BlockPos pos, BlockState state) {
        super(DefenseRegistry.TURRET_BE.get(), pos, state);
        this.trap = state.getBlock() instanceof TurretBlock t && t.trap() ? new Trap() : null;
    }

    /** The trap mode, when this is a structure's dart trap (#1197). */
    @javax.annotation.Nullable
    Trap trap() { return trap; }

    /** A trap's hidden store never rides on its item, even broken in creative: a trap drops nothing (#1197). */
    @Override
    public java.util.Set<String> spilledKeys() {
        return trap == null ? java.util.Set.of("fortification") : Trap.SAVE_KEYS;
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
        fort.sync(tag);
        return tag;
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        fort.load(tag);
        if (tag.contains("parts")) parts.read(tag);
        Turrets.Priority p = Turrets.Priority.RAIDERS;
        try {
            if (tag.contains("priority")) p = Turrets.Priority.valueOf(tag.getString("priority"));
        } catch (IllegalArgumentException ignored) {
            // an unknown name from a later version reads as the default
        }
        settings = new Settings(p, tag.getBoolean("stood_down"), !tag.contains("fed") || tag.getBoolean("fed"));
        if (trap != null) trap.load(tag, registries);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        fort.save(tag);
        if (trap != null) trap.save(tag, registries);
        if (settings.equals(Settings.DEFAULT)) return; // a plain turret's item carries nothing, so it still stacks
        tag.putString("priority", settings.priority().name());
        tag.putBoolean("stood_down", settings.stoodDown());
        tag.putBoolean("fed", settings.fed());
    }

    public Settings settings() { return settings; }

    /** Sets the card's settings (from a Command Post); saved, and the head rests while it stands down. */
    public void configure(Settings next) {
        if (next.equals(settings)) return;
        settings = next;
        setChanged();
        if (level instanceof ServerLevel server && next.stoodDown()) {
            Launcher l = launcher();
            if (l != null) l.idle(server, worldPosition);
        }
    }

    private Launcher launcher() {
        return getBlockState().getBlock() instanceof TurretBlock t ? t.launcher() : null;
    }

    /**
     * A spotter's call (#2983): fire control shells {@code spot} for {@code ticks}, in place of picking a target, as long
     * as its cannon can reach it. Only fire control takes a call (the arrow turret shoots what it sees); a turret standing
     * down, with no cannon on it, or out of range of the spot refuses. No sight line is needed: the spotter sees for it.
     */
    public boolean call(Vec3 spot, int ticks) {
        if (!(level instanceof ServerLevel server) || settings.stoodDown() || trap != null) return false;
        Launcher launcher = launcher();
        if (!(launcher instanceof CannonFireControl)) return false;
        if (fort.commissioned() && (!fort.online() || fort.plan().job()!=FortPlan.Job.CANNON)) return false;
        Vec3 muzzle = launcher.muzzle(server, worldPosition);
        Turrets.Profile p = launcher.profile();
        double reach=fort.online()?fort.radius():p.range();
        if (muzzle == null || spot.distanceToSqr(muzzle) > reach * reach || aimAt(muzzle, spot, p) == null) return false;
        called = spot;
        calledUntil = server.getGameTime() + ticks;
        return true;
    }

    static void serverTick(net.minecraft.world.level.Level lvl, BlockPos pos, BlockState state, TurretBlockEntity be) {
        if (lvl instanceof ServerLevel level) be.tick(level, pos);
    }

    void tick(ServerLevel level, BlockPos pos) {
        Launcher launcher = launcher();
        if (launcher == null) return;
        if (trap != null) {
            trap.tick(this, level, pos, launcher);
            return;
        }
        Turrets.Profile p = launcher.profile();
        long now = level.getGameTime();
        if (fort.tick(this,level,launcher)) return;
        if (!fort.commissioned() && !Turrets.ready(now, last, p.interval())) return;
        if (fort.commissioned()) fort.retry(now);
        last = now;
        Vec3 muzzle = launcher.muzzle(level, pos);
        int rounds = rounds(level, pos, launcher);
        if (fort.commissioned()) fort.readings.load(muzzle!=null,launcher.drawsRounds()?rounds:-1);
        parts.set(this, READY, muzzle == null ? 0 : 1);
        parts.set(this, LOADED, rounds > 0 ? 1 : 0);
        parts.set(this, ROUNDS, rounds / (float) FULL);
        if (settings.stoodDown() || muzzle == null || launcher.drawsRounds() && !hasRound(level, pos, launcher)) {
            launcher.idle(level, pos);
            return;
        }
        if (called != null && (now >= calledUntil || fort.online() &&
                called.distanceToSqr(muzzle) > fort.radius()*fort.radius())) called = null;
        var zone=com.cybersicilian.exile_core.skills.SentryOrders.zone(level,this);
        if(zone!=null && called!=null && !zone.closerToCenterThan(called,8))called=null;
        LivingEntity target = called != null ? null : fort.online() ? fort.target(level,muzzle,this) : zone!=null ? target(level,muzzle,p.range(),settings.priority(),
                m->m.blockPosition().closerThan(zone,8))
                : target(level, muzzle, p.range(), settings.priority());
        Turrets.Aim aim = called != null ? aimAt(muzzle, called, p) : target == null ? null : aimAt(muzzle, target, p);
        if (aim == null) {
            launcher.idle(level, pos);
            return;
        }
        parts.set(this, YAW, Mth.positiveModulo((Turned.facing(getBlockState()).toYRot() - (float) aim.yaw()) / 360, 1));
        parts.set(this, PITCH, ((float) aim.elevation() + 90) / 180);
        ItemStack round = launcher.drawsRounds() ? draw(level, pos, launcher) : ItemStack.EMPTY;
        if (launcher.drawsRounds() && round.isEmpty()) return;
        if (launcher.fire(level, pos, muzzle, target, aim, round)) {
            parts.pulse(this, KICK);
            if (fort.online()) {
                fort.fired(now);
                fort.shot(this,now);
            }
            ItemStack kept = launcher.afterShot(round);   // a charge cell goes back, a shot lighter (#3237)
            if (!kept.isEmpty()) giveBack(level, pos, kept);
        } else if (!round.isEmpty()) giveBack(level, pos, round);
    }

    static Turrets.Aim aimAt(Vec3 muzzle, LivingEntity target, Turrets.Profile p) {
        return aimAt(muzzle, target.getBoundingBox().getCenter(), p);
    }

    /** The aim at a point, or {@code null} when the round can't reach it. */
    static Turrets.Aim aimAt(Vec3 muzzle, Vec3 at, Turrets.Profile p) {
        return Turrets.aim(at.x - muzzle.x, at.y - muzzle.y, at.z - muzzle.z, p.speed(), p.gravity());
    }

    /** The hostile to shoot, or {@code null}. */
    static LivingEntity target(ServerLevel level, Vec3 muzzle, double range) {
        return target(level, muzzle, range, Turrets.Priority.RAIDERS);
    }

    /** The hostile to shoot first by {@code priority}, or {@code null}. */
    static LivingEntity target(ServerLevel level, Vec3 muzzle, double range, Turrets.Priority priority) {
        return target(level, muzzle, range, priority, m -> true);
    }

    /** Apply launcher exclusions before ranking so an ineligible target cannot shield a raid. */
    public static Mob target(ServerLevel level, Vec3 muzzle, double range, Turrets.Priority priority,
                             Predicate<Mob> allowed) {
        List<Mob> mobs = level.getEntitiesOfClass(Mob.class, AABB.ofSize(muzzle, range * 2, range * 2, range * 2),
                m -> m.isAlive() && m instanceof Enemy && allowed.test(m));
        List<Turrets.Candidate> candidates = new ArrayList<>(mobs.size());
        for (Mob m : mobs) {
            Vec3 at = m.getBoundingBox().getCenter();
            candidates.add(new Turrets.Candidate(at.x - muzzle.x, at.y - muzzle.y, at.z - muzzle.z, raider(m),
                    inSight(level, muzzle, at), flier(m), m.getHealth()));
        }
        int i = Turrets.pick(candidates, range, priority);
        return i < 0 ? null : mobs.get(i);
    }

    /** A mob that flies: a phantom or ghast, or anything that paths through the air. */
    static boolean flier(Mob m) {
        return m instanceof net.minecraft.world.entity.FlyingMob
                || m.getNavigation() instanceof net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
    }

    /** An invasion's army, or a vanilla raid's. */
    public static boolean raider(Mob m) {
        return m.getPersistentData().hasUUID(INVADER) || m instanceof Raider r && r.hasActiveRaid();
    }

    public static boolean inSight(ServerLevel level, Vec3 from, Vec3 to) {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                net.minecraft.world.phys.shapes.CollisionContext.empty())).getType() == HitResult.Type.MISS;
    }

    // --- ammo from the containers touching the turret ---

    static boolean hasRound(ServerLevel level, BlockPos pos, Launcher launcher) {
        for (IItemHandler h : neighbours(level, pos)) {
            for (int i = 0; i < h.getSlots(); i++) if (launcher.accepts(h.getStackInSlot(i)) && !h.extractItem(i, 1, true).isEmpty()) return true;
        }
        return false;
    }

    static ItemStack draw(ServerLevel level, BlockPos pos, Launcher launcher) {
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

    /** Rounds the containers touching the turret hold for its launcher, and a trap's own store (the block's use shows it). */
    static int rounds(ServerLevel level, BlockPos pos, Launcher launcher) {
        int n = level.getBlockEntity(pos) instanceof TurretBlockEntity be && be.trap != null ? be.trap.rounds(launcher) : 0;
        for (IItemHandler h : neighbours(level, pos)) {
            for (int i = 0; i < h.getSlots(); i++) {
                ItemStack s = h.getStackInSlot(i);
                if (launcher.accepts(s)) n += launcher.shotsIn(s);
            }
        }
        return n;
    }

    /**
     * A fed turret's crate (#1924): the first container touching it, what the launcher takes, the round it holds most of
     * (empty when it holds none, so the stores choose), and how many more it wants; empty when the turret isn't fed, has
     * no container beside it, or holds {@link #FEED_BELOW} rounds or more.
     */
    public record Feed(BlockPos crate, Predicate<ItemStack> accepts, ItemStack sample, int missing) {
    }

    /** Create depots (and the like) a turret takes rounds from first, so a belt can feed it (#2373). */
    static final TagKey<Block> DEPOTS = BlockTags.create(ResourceLocation.fromNamespaceAndPath("exile_core", "turret_depots"));
    /** Belt ends, funnels, chutes and arms: one beside a turret's crate means the belt feeds it and no hauler need. */
    static final TagKey<Block> FEEDERS = BlockTags.create(ResourceLocation.fromNamespaceAndPath("exile_core", "turret_feeders"));

    static Optional<Feed> feed(ServerLevel level, BlockPos pos, Launcher launcher) {
        if (!(level.getBlockEntity(pos) instanceof TurretBlockEntity be) || !be.settings.fed() || be.trap != null
                || !launcher.drawsRounds()) return Optional.empty();
        int rounds = rounds(level, pos, launcher);
        if (rounds >= FEED_BELOW) return Optional.empty();
        BlockPos crate = null;
        IItemHandler held = null;
        for (Direction d : Direction.values()) {
            BlockPos at = pos.relative(d);
            IItemHandler h = level.getCapability(Capabilities.ItemHandler.BLOCK, at, d.getOpposite());
            if (h == null || level.getBlockEntity(at) instanceof TurretBlockEntity) continue;
            boolean depot = level.getBlockState(at).is(DEPOTS);
            if (crate == null || depot) {
                crate = at.immutable();
                held = h;
            }
            if (depot) break;   // a depot is the crate when the turret has one
        }
        if (crate == null || beltFed(level, crate, pos)) return Optional.empty();
        ItemStack most = ItemStack.EMPTY;
        for (int i = 0; i < held.getSlots(); i++) {
            ItemStack st = held.getStackInSlot(i);
            if (launcher.accepts(st) && st.getCount() > most.getCount()) most = st;
        }
        return Optional.of(new Feed(crate, launcher::accepts, most.copyWithCount(1), FEED_TO - rounds));
    }

    /**
     * Only a live feeder can take over from the hauler. The old hopper still has a facing but cannot transfer.
     */
    static boolean beltFed(ServerLevel level, BlockPos crate, BlockPos turret) {
        for (Direction d : Direction.values()) {
            BlockPos at = crate.relative(d);
            if (at.equals(turret)) continue;
            BlockState s = level.getBlockState(at);
            if (!s.is(Blocks.HOPPER) && s.is(FEEDERS)) return true;
        }
        return false;
    }

    /** Check before block entity or capability lookups. A ticking weapon must never ticket a cold neighbour. */
    public static boolean loaded(ServerLevel level, BlockPos pos) {
        return level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null;
    }

    /** The stores touching the turret, then (Siegecraft's Ammo Chain) those touching the turrets chained to it, each once. */
    private static List<IItemHandler> neighbours(ServerLevel level, BlockPos pos) {
        List<IItemHandler> out = new ArrayList<>(6);
        java.util.Set<BlockPos> seen = new java.util.HashSet<>();
        List<BlockPos> turrets = new ArrayList<>();
        turrets.add(pos);
        turrets.addAll(com.cybersicilian.exile_core.skills.SiegePerks.chained(level, pos));
        for (BlockPos t : turrets) {
            for (Direction d : Direction.values()) {
                BlockPos at = t.relative(d);
                if (!seen.add(at) || !loaded(level, at) || level.getBlockEntity(at) instanceof TurretBlockEntity) continue;
                IItemHandler h = level.getCapability(Capabilities.ItemHandler.BLOCK, at, d.getOpposite());
                if (h != null) out.add(h);
            }
        }
        return out;
    }
}
