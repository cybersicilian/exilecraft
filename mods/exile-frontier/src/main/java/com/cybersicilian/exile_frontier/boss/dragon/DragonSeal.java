package com.cybersicilian.exile_frontier.boss.dragon;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.FightBlocks;
import com.cybersicilian.exile_frontier.boss.GroundLane;
import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.boss.layer.LayerFight;
import com.cybersicilian.exile_frontier.boss.layer.LayerFights;
import com.cybersicilian.exile_frontier.boss.layer.LayerRegistry;
import com.cybersicilian.exile_frontier.boss.layer.LayerShot;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.EndPodiumFeature;
import net.minecraft.world.level.levelgen.feature.SpikeFeature;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * The Ender Dragon's fight (docs/bosses/11-ender-dragon.md; #2295), laid over vanilla's {@link EnderDragon}
 * ({@link LayerFight}). Its verb is hauling it out of the sky: harpoon it from the four Seal winches and crank it down
 * together, because it takes full damage only pinned to the ground. The dragon stays vanilla's, in one phase of ours
 * ({@link SealPhase}), so its own strafes, landings and crystal healing are gone and this class says where it flies.
 * It is the fight's frame: the coil and the wake, the winches, chains and the haul meter ({@link Haul}), the crash,
 * the grounded window and the break free, the damage rule (×0.3 in the air, ×1 grounded, the head and tail, the
 * wings that tear, the 5% floor in the air), the Sky Breaks at 55% (six pillars fall into ridges), Dissonant's
 * Unbound, the Last Haul, the cylinder's rules (damage from outside refused, the ceiling, placed blocks, breath
 * pools and craters, endermen kept out) and the reset. {@link DragonAttacks} holds the attacks.
 */
public final class DragonSeal extends LayerFight {
    public static final String KIND = "ender_dragon";
    public static final String FLAG = "boss/ender_dragon";
    static final double ARENA = 64.0;
    static final int WINCH_OUT = 38, WAKE_WITHIN = 32, PLACED_FOR = 600, COUNTDOWN = 600;
    static final DustParticleOptions LIGHT = new DustParticleOptions(new Vector3f(0.75F, 0.88F, 1.0F), 1.5F);
    static final DustParticleOptions VIOLET = new DustParticleOptions(new Vector3f(0.6F, 0.25F, 0.85F), 1.5F);
    private static final ResourceLocation LOOT = ExileFrontier.id("entities/ender_dragon");
    private static final int[][] WINCH_AT = {{0, -WINCH_OUT}, {WINCH_OUT, 0}, {0, WINCH_OUT}, {-WINCH_OUT, 0}};
    /** The way from each winch to the portal: the face its crank is on. Its drum's back face is the other. */
    private static final Direction[] WINCH_IN = {Direction.SOUTH, Direction.WEST, Direction.NORTH, Direction.EAST};
    /** A Create shaft into a drum's back face counts as one cranker at this speed (RPM) or more. */
    static final float DRIVE_RPM = 128.0F;
    /** Ticks a drive's clutch stays thrown after a Thrash. */
    static final int CLUTCH = 100;

    enum State { COILED, WAKE, FLY, CRASH, GROUNDED, BREAK_FREE, SKY, PERCH, FLOOD, UNBOUND, LAST }

    /**
     * One Seal winch: where it stands, when it may fire, how long its chain holds and whose hands are on its crank.
     * It is 3 by 3 and 3 tall; {@code pos} is the middle of its lowest course.
     */
    static final class Winch {
        BlockPos pos = BlockPos.ZERO;
        /** The way to the portal: its crank's face. */
        Direction inner = Direction.SOUTH;
        long reloadAt, chainUntil, scorchedUntil;
        /** A Thrash threw its drive's clutch: the shaft counts for nothing until this game time. */
        long clutchUntil;
        int latches;
        final Map<UUID, Long> hands = new HashMap<>();

        boolean latched(long now) {
            return chainUntil > now;
        }

        /** Over its launcher, where the harpoon leaves and the chain runs from. */
        Vec3 top() {
            return new Vec3(pos.getX() + 0.5, pos.getY() + 3.6, pos.getZ() + 0.5);
        }

        /** Whether {@code p} is one of its 27 blocks. */
        boolean holds(BlockPos p) {
            int dy = p.getY() - pos.getY();
            return Math.abs(p.getX() - pos.getX()) <= 1 && Math.abs(p.getZ() - pos.getZ()) <= 1 && dy >= 0 && dy <= 2;
        }

        /** Where a shaft stands to turn its drum: against the middle of its back face. */
        BlockPos shaft() {
            return pos.above().relative(inner.getOpposite(), 2);
        }
    }

    /** A patch of ground that hurts whoever stands in it: a breath pool or a star's crater. */
    record Hazard(Vec3 at, double radius, long until, float share, String damage, boolean breath) {
    }

    State state = State.COILED;
    int stateTicks;
    final DragonAttacks attacks = new DragonAttacks(this);
    final Winch[] winches = {new Winch(), new Winch(), new Winch(), new Winch()};
    final Haul haul = new Haul();
    final List<Hazard> hazards = new ArrayList<>();
    final Set<UUID> fallen = new HashSet<>();
    private final ServerBossEvent haulBar = new ServerBossEvent(Component.translatable("exile_frontier.boss.dragon.haul"),
            BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.PROGRESS);
    private int ceiling = 140;
    private boolean woken, lastGround;
    private int groundLeft, guarded = -1;
    private double course;
    private Vec3 crashAt = Vec3.ZERO;
    private @Nullable GroundLane footprint;
    /** What each wing's membrane has taken since its last tear, and how many stages each is torn (two at most). */
    private final float[] wing = new float[2];
    private final int[] torn = new int[2];
    /** The pillars the Sky Breaks brought down, as they stood, and the ridges they became. */
    private final List<FightBlocks> toppled = new ArrayList<>();
    private final List<double[]> doomed = new ArrayList<>();
    final FightBlocks.Laid ridges = new FightBlocks.Laid((level, pos, early) -> {
        if (level.getBlockState(pos).is(Blocks.OBSIDIAN)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
    });
    /** Blocks players set down in the cylinder: each crumbles, sooner in a breath pool. */
    final FightBlocks.Laid placed = new FightBlocks.Laid((level, pos, early) -> level.destroyBlock(pos, false));

    private static @Nullable EnderDragonPart lastPart;
    private static long lastPartAt = Long.MIN_VALUE;

    public DragonSeal(UUID boss) {
        super(boss, BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS, ARENA);
    }

    /** Lays the fight over the End's dragon: it coils on the portal until someone comes near. */
    public static DragonSeal begin(ServerLevel level, EnderDragon dragon) {
        DragonSeal fight = new DragonSeal(dragon.getUUID());
        fight.centre = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                EndPodiumFeature.getLocation(dragon.getFightOrigin())).immutable();
        LayerFights.of(level).begin(fight);
        return fight;
    }

    /** Called by {@code EnderDragonMixin}: the part a hit landed on, read when its damage comes through. */
    public static void struck(EnderDragon dragon, EnderDragonPart part) {
        if (dragon.level().isClientSide) return;
        lastPart = part;
        lastPartAt = dragon.level().getGameTime();
    }

    /** The fight whose winch stands at {@code pos}. */
    public static @Nullable DragonSeal ofWinch(ServerLevel level, BlockPos pos) {
        for (LayerFight fight : LayerFights.of(level).all()) {
            if (!(fight instanceof DragonSeal seal)) continue;
            for (Winch w : seal.winches) if (w.holds(pos)) return seal;
        }
        return null;
    }

    @Override
    public String kind() {
        return KIND;
    }

    @Override
    protected double reach() {
        return ARENA;
    }

    @Override
    protected int resetAfter() {
        return 600;
    }

    @Override
    protected boolean ownBar() {
        return false; // the End's own bar shows it
    }

    /** Whether the fight is under way (it has woken and not been put back). */
    boolean live() {
        return state != State.COILED;
    }

    boolean solo(List<ServerPlayer> in) {
        return in.size() <= 1;
    }

    boolean grounded() {
        return state == State.GROUNDED;
    }

    int tornStages() {
        return torn[0] + torn[1];
    }

    Vec3 crashAt() {
        return crashAt;
    }

    void addGround(int ticks) {
        if (!lastGround) groundLeft += ticks;
    }

    int chains(long now) {
        int n = 0;
        for (Winch w : winches) if (w.latched(now)) n++;
        return n;
    }

    /** The winch Hollow's dragon has learned (harpooned twice from it), or -1. */
    int guarded() {
        return guarded;
    }

    void go(State next) {
        state = next;
        stateTicks = 0;
    }

    SealPhase seal(EnderDragon dragon) {
        EnderDragonPhase<?> now = dragon.getPhaseManager().getCurrentPhase().getPhase();
        if (now != DragonRegistry.SEAL_PHASE && now != EnderDragonPhase.DYING) dragon.getPhaseManager().setPhase(DragonRegistry.SEAL_PHASE);
        return dragon.getPhaseManager().getPhase(DragonRegistry.SEAL_PHASE);
    }

    /** The way the dragon's nose points. */
    static Vec3 heading(EnderDragon dragon) {
        return Vec3.directionFromRotation(0.0F, dragon.getYRot() + 180.0F);
    }

    static void face(EnderDragon dragon, Vec3 along) {
        if (along.x * along.x + along.z * along.z < 1.0E-4) return;
        dragon.setYRot((float) Math.toDegrees(Math.atan2(along.x, -along.z)));
    }

    /** Sets it {@code speed} blocks nearer {@code to}, nose first; true once it is there. */
    boolean glide(EnderDragon dragon, Vec3 to, double speed) {
        seal(dragon).fly(null, 0.6F);
        dragon.setDeltaMovement(Vec3.ZERO);
        Vec3 d = to.subtract(dragon.position());
        if (d.lengthSqr() <= speed * speed) {
            dragon.setPos(to);
            return true;
        }
        face(dragon, d);
        dragon.setPos(dragon.position().add(d.normalize().scale(speed)));
        return false;
    }

    double ground(ServerLevel level, double x, double z) {
        return GroundTell.surface(level, x, centre.getY(), z);
    }

    @Override
    protected void run(ServerLevel level, Mob mob, long now) {
        if (!(mob instanceof EnderDragon dragon)) return;
        if (dragon.getPhaseManager().getCurrentPhase().getPhase() == EnderDragonPhase.DYING) return;
        stateTicks++;
        SealPhase seal = seal(dragon);
        List<ServerPlayer> in = fighters(level);
        placed.tick(level);
        hazards(level, dragon, now, in);
        if (live()) {
            for (ServerPlayer p : in) { // the Seal's underside: nobody glides over its flight
                if (p.getY() > ceiling) {
                    p.setDeltaMovement(p.getDeltaMovement().x, -1.0, p.getDeltaMovement().z);
                    p.hurtMarked = true;
                }
            }
            if (age % 40 == 0) endermen(level, ARENA);
            chainsShown(level, dragon, now);
        }
        switch (state) {
            case COILED -> {
                glide(dragon, centreVec().add(0, 1.0, 0), 1.0);
                if (dragon.getHealth() < dragon.getMaxHealth()) dragon.heal(dragon.getMaxHealth() / 100.0F);
                for (ServerPlayer p : in) {
                    if (flat(p.position()) <= WAKE_WITHIN * WAKE_WITHIN) go(State.WAKE);
                }
            }
            case WAKE -> wake(level, dragon, now);
            case FLY -> fly(level, dragon, seal, now, in);
            case CRASH -> {
                if (footprint != null) footprint.draw(level, stateTicks / 30.0);
                double left = Math.max(1, 31 - stateTicks);
                glide(dragon, crashAt, dragon.position().distanceTo(crashAt) / left);
                if (stateTicks >= 30) {
                    BossSound.play(level, crashAt, "boss.dragon.crash", 6.0F, 1.0F);
                    for (ServerPlayer p : in) {
                        if (footprint != null && inLane(footprint, p.position())) strike(dragon, p, "dragon_crash", 0.25F, true);
                    }
                    for (Winch w : winches) if (w.latched(now)) w.chainUntil = Long.MAX_VALUE;
                    groundLeft = lastGround ? Integer.MAX_VALUE : (phase >= 3 ? 140 : phase == 2 ? 160 : 200) + 20 * tornStages();
                    attacks.groundedAt(now);
                    go(State.GROUNDED);
                }
            }
            case GROUNDED -> {
                glide(dragon, crashAt, 1.0);
                attacks.grounded(level, dragon, now, in);
                if (!lastGround && --groundLeft <= 0) go(State.BREAK_FREE);
            }
            case BREAK_FREE -> {
                glide(dragon, crashAt, 1.0);
                if (stateTicks == 1) BossSound.play(level, dragon.position(), "boss.dragon.break_free", 6.0F, 1.0F);
                if (stateTicks >= 30) {
                    for (ServerPlayer p : in) {
                        if (p.distanceToSqr(dragon) <= 64.0 + 16.0 && strike(dragon, p, "dragon_wingbeat", 0.08F, true)) {
                            shove(p, dragon.position(), 1.8, now);
                        }
                    }
                    snapChains(level, now, 100);
                    go(State.FLY);
                }
            }
            case SKY -> sky(level, dragon, seal, now, in);
            case PERCH, FLOOD -> attacks.flood(level, dragon, now, in);
            case UNBOUND -> {
                seal.fly(null, 0.6F);
                if (stateTicks == 1) BossSound.play(level, dragon.position(), "boss.dragon.unbound", 6.0F, 1.0F);
                if (stateTicks % 4 == 0) {
                    level.sendParticles(ParticleTypes.FLAME, dragon.getX(), dragon.getY() + 2.0, dragon.getZ(), 12, 3.0, 1.5, 3.0, 0.05);
                }
                if (stateTicks >= 100) {
                    phase = 3;
                    go(State.FLY);
                }
            }
            case LAST -> last(level, dragon, seal, now, in);
        }
        haulBar(level, now, in);
        attacks.always(level, dragon, now, in);
    }

    /** The wake: the crystals burst, the endermen leave, the winches stand, and it rises twenty blocks and roars. */
    private void wake(ServerLevel level, EnderDragon dragon, long now) {
        if (stateTicks == 1) {
            woken = true;
            AABB all = new AABB(centre).inflate(96.0, 256.0, 96.0);
            for (EndCrystal crystal : level.getEntitiesOfClass(EndCrystal.class, all)) {
                level.sendParticles(LIGHT, crystal.getX(), crystal.getY() + 1.0, crystal.getZ(), 40, 0.5, 6.0, 0.5, 0.0);
                crystal.discard();
            }
            endermen(level, 80.0);
            int tallest = 0;
            for (SpikeFeature.EndSpike spike : SpikeFeature.getSpikesForLevel(level)) tallest = Math.max(tallest, spike.getHeight());
            ceiling = Math.max(140, tallest + 12);
            for (int i = 0; i < 4; i++) standWinch(level, i);
            BossSound.play(level, dragon.position(), "boss.dragon.wake", 6.0F, 1.0F);
        }
        glide(dragon, centreVec().add(0, 21.0, 0), 0.25);
        if (stateTicks == 60) BossSound.play(level, dragon.position(), "boss.dragon.roar", 8.0F, 1.0F);
        if (stateTicks >= 100) {
            attacks.woke(now);
            go(State.FLY);
        }
    }

    /**
     * Stands winch {@code i} on the ground 38 blocks out, on a 3×3 foot where the island falls short: 3 by 3 and 3
     * tall, its crank toward the portal, its drum through to the back face, its launcher on top.
     */
    private void standWinch(ServerLevel level, int i) {
        int x = centre.getX() + WINCH_AT[i][0], z = centre.getZ() + WINCH_AT[i][1];
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        // A winch that stands already (one block from before, or three courses) is stood again where it is.
        for (int k = 0; k < 3 && top > level.getMinBuildHeight()
                && level.getBlockState(new BlockPos(x, top - 1, z)).is(DragonRegistry.SEAL_WINCH.get()); k++) top--;
        if (top <= level.getMinBuildHeight() + 1) top = centre.getY();
        BlockPos at = new BlockPos(x, top, z);
        for (BlockPos foot : BlockPos.betweenClosed(at.offset(-1, -1, -1), at.offset(1, -1, 1))) {
            if (level.getBlockState(foot).canBeReplaced()) level.setBlock(foot, Blocks.OBSIDIAN.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        Winch w = winches[i];
        w.pos = at;
        w.inner = WINCH_IN[i];
        w.clutchUntil = 0;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-1, 0, -1), at.offset(1, 2, 1))) {
            level.setBlock(p, DragonRegistry.SEAL_WINCH.get().defaultBlockState().setValue(SealWinchBlock.PART, part(w, p)), Block.UPDATE_ALL);
        }
        w.reloadAt = 0;
        w.chainUntil = 0;
        w.scorchedUntil = 0;
        w.latches = 0;
        w.hands.clear();
    }

    private void endermen(ServerLevel level, double radius) {
        AABB box = new AABB(centre).inflate(radius, 128.0, radius);
        for (EnderMan man : level.getEntitiesOfClass(EnderMan.class, box, e -> flat(e.position()) <= radius * radius)) {
            level.sendParticles(ParticleTypes.PORTAL, man.getX(), man.getY() + 1.5, man.getZ(), 20, 0.3, 0.8, 0.3, 0.2);
            man.discard();
        }
    }

    private void fly(ServerLevel level, EnderDragon dragon, SealPhase seal, long now, List<ServerPlayer> in) {
        float health = health(dragon);
        if (phase == 1 && health <= 0.55F) {
            snapChains(level, now, 100);
            doomed.clear();
            go(State.SKY);
            return;
        }
        if (phase == 2 && dissonant(level) && health <= 0.25F) {
            snapChains(level, now, 100);
            go(State.UNBOUND);
            return;
        }
        if (health <= 0.0501F) {
            snapChains(level, now, 0);
            BossSound.play(level, dragon.position(), "boss.dragon.break_free", 6.0F, 1.0F);
            go(State.LAST);
            return;
        }
        for (Winch w : winches) {
            if (w.chainUntil != 0 && !w.latched(now)) {
                w.chainUntil = 0;
                w.reloadAt = now + 160;
                BossSound.play(level, w.top(), "boss.dragon.chain_snap", 3.0F, 1.0F);
            }
        }
        int chains = chains(now);
        if (chains == 0) haul.drop();
        if (attacks.diving(now)) {
            attacks.tick(level, dragon, now, in);
            return;
        }
        course(dragon, seal, chains, now);
        if (chains > 0 && haul.crank(hands(level, now), chains, solo(in), Haul.target(in.size(), phase))) {
            crash(level, dragon, now);
            return;
        }
        attacks.tick(level, dragon, now, in);
    }

    /** Where it flies when nothing else moves it: its circle about the portal, or the arc a chain holds it to. */
    private void course(EnderDragon dragon, SealPhase seal, int chains, long now) {
        double high = centre.getY() + (phase >= 2 ? 26.0 : 30.0);
        Vec3 to;
        if (chains == 0) {
            double r = phase >= 2 ? 40.0 : 44.0;
            Vec3 mid = centreVec();
            if (guarded >= 0) { // Hollow: its circle bends away from the winch it has learned
                Vec3 away = mid.subtract(Vec3.atCenterOf(winches[guarded].pos)).multiply(1, 0, 1).normalize();
                mid = mid.add(away.scale(10.0));
                r = Math.min(r, 34.0);
            }
            to = new Vec3(mid.x + Math.cos(course) * r, high, mid.z + Math.sin(course) * r);
            if (flatBetween(dragon.position(), to) < 14.0 * 14.0) course += 0.5;
        } else {
            Vec3 hold = Vec3.ZERO;
            for (Winch w : winches) if (w.latched(now)) hold = hold.add(Vec3.atCenterOf(w.pos));
            hold = hold.scale(1.0 / chains);
            Vec3 inward = centreVec().subtract(hold).multiply(1, 0, 1).normalize();
            double swing = Math.sin(course) >= 0 ? 0.9 : -0.9;
            Vec3 arm = new Vec3(inward.x * Math.cos(swing) - inward.z * Math.sin(swing), 0, inward.x * Math.sin(swing) + inward.z * Math.cos(swing));
            double low = high - 18.0 * haul.value() / 100.0;
            to = new Vec3(hold.x + arm.x * 34.0, low, hold.z + arm.z * 34.0);
            if (flatBetween(dragon.position(), to) < 12.0 * 12.0) course += Math.PI;
            // a chain slows it; torn wings slow it more
            dragon.setDeltaMovement(dragon.getDeltaMovement().multiply(0.93, 1.0, 0.93));
        }
        if (tornStages() > 0) {
            double drag = 1.0 - 0.02 * tornStages();
            dragon.setDeltaMovement(dragon.getDeltaMovement().multiply(drag, 1.0, drag));
        }
        seal.fly(to, 0.6F);
    }

    static double flatBetween(Vec3 a, Vec3 b) {
        double dx = a.x - b.x, dz = a.z - b.z;
        return dx * dx + dz * dz;
    }

    /** What the block at {@code p} of winch {@code w} is: the launcher on top, the crank inside, the drum through to the back. */
    static SealWinchBlock.Part part(Winch w, BlockPos p) {
        int dx = p.getX() - w.pos.getX(), dy = p.getY() - w.pos.getY(), dz = p.getZ() - w.pos.getZ();
        if (dx == 0 && dz == 0) return dy == 2 ? SealWinchBlock.Part.LAUNCHER : dy == 1 ? SealWinchBlock.Part.DRUM : SealWinchBlock.Part.FRAME;
        if (dy != 1) return SealWinchBlock.Part.FRAME;
        if (dx == w.inner.getStepX() && dz == w.inner.getStepZ()) return SealWinchBlock.Part.CRANK;
        if (dx == -w.inner.getStepX() && dz == -w.inner.getStepZ()) return SealWinchBlock.Part.DRUM;
        return SealWinchBlock.Part.FRAME;
    }

    /**
     * Whether a Create shaft turns winch {@code w}'s drum now (docs/bosses/11-ender-dragon.md § The haul, Create
     * drive): a block against the middle of its back face, its axis into the face, turning at {@link #DRIVE_RPM} or
     * more, with its clutch not thrown by a Thrash. Read through Exile Core's {@code KineticSpeed}, so Frontier names
     * no Create class; without Create nothing turns.
     */
    boolean driven(ServerLevel level, Winch w, long now) {
        if (now < w.clutchUntil) return false;
        BlockPos shaft = w.shaft();
        if (!level.isLoaded(shaft)) return false;
        net.minecraft.world.level.block.state.BlockState state = level.getBlockState(shaft);
        var axis = net.minecraft.world.level.block.state.properties.BlockStateProperties.AXIS;
        if (!state.hasProperty(axis) || state.getValue(axis) != w.inner.getAxis()) return false;
        return com.cybersicilian.exile_core.compat.KineticSpeed.at(level, shaft) >= DRIVE_RPM;
    }

    /**
     * The hands on latched cranks this tick: two a winch at most, each held within the last eight ticks; a turning
     * shaft is one of the two ({@link Haul#hands}).
     */
    private int hands(ServerLevel level, long now) {
        int hands = 0;
        for (Winch w : winches) {
            if (!w.latched(now)) continue;
            int here = 0;
            Iterator<Map.Entry<UUID, Long>> it = w.hands.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<UUID, Long> e = it.next();
                Entity who = level.getEntity(e.getKey());
                if (now - e.getValue() > 8 || !(who instanceof Player p) || !p.isAlive() || p.distanceToSqr(w.top()) > 36.0) it.remove();
                else here++;
            }
            hands += Haul.hands(here, driven(level, w, now));
        }
        return hands;
    }

    /** Whether {@code player} is on a latched winch's crank now. */
    boolean cranking(Winch w, Player player, long now) {
        return w.latched(now) && now - w.hands.getOrDefault(player.getUUID(), Long.MIN_VALUE / 2) <= 8;
    }

    /** The haul is full: the chains pull it down between its winches, ten blocks toward the portal. */
    private void crash(ServerLevel level, EnderDragon dragon, long now) {
        Vec3 hold = Vec3.ZERO;
        int chains = 0;
        for (Winch w : winches) {
            if (!w.latched(now)) continue;
            hold = hold.add(Vec3.atCenterOf(w.pos));
            chains++;
        }
        hold = chains == 0 ? centreVec().add(20, 0, 0) : hold.scale(1.0 / chains);
        Vec3 inward = centreVec().subtract(hold).multiply(1, 0, 1);
        Vec3 dir = inward.lengthSqr() < 1.0 ? new Vec3(1, 0, 0) : inward.normalize();
        Vec3 at = hold.add(dir.scale(chains >= 2 ? 10.0 : 14.0));
        crashAt = new Vec3(at.x, ground(level, at.x, at.z) + 1.0, at.z);
        Vec3 floor = new Vec3(crashAt.x, crashAt.y - 1.0, crashAt.z);
        footprint = new GroundLane(floor.subtract(dir.scale(7.5)), floor.add(dir.scale(7.5)), 3.0, LIGHT);
        dropBlows();
        attacks.cancel();
        haul.drop();
        BossSound.play(level, dragon.position(), "boss.dragon.haul_down", 6.0F, 1.0F);
        go(State.CRASH);
    }

    void shove(ServerPlayer player, Vec3 from, double strength, long now) {
        if (director.inGrace(player.getUUID(), now)) return;
        player.knockback(strength, from.x - player.getX(), from.z - player.getZ());
        player.hurtMarked = true;
        director.grace(player.getUUID(), now);
    }

    private void snapChains(ServerLevel level, long now, int reload) {
        for (Winch w : winches) {
            if (w.chainUntil != 0) BossSound.play(level, w.top(), "boss.dragon.chain_snap", 3.0F, 1.0F);
            w.chainUntil = 0;
            w.reloadAt = now + reload;
            w.hands.clear();
        }
        haul.drop();
    }

    private void chainsShown(ServerLevel level, EnderDragon dragon, long now) {
        if (age % 4 != 0) return;
        for (Winch w : winches) {
            if (!w.latched(now)) continue;
            Vec3 a = w.top(), b = dragon.position().add(0, 1.5, 0);
            int links = (int) (a.distanceTo(b) / 2.0);
            for (int k = 0; k <= links; k++) {
                Vec3 at = a.lerp(b, k / (double) Math.max(1, links));
                level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
            }
        }
    }

    private void haulBar(ServerLevel level, long now, List<ServerPlayer> in) {
        boolean show = live() && (chains(now) > 0 || state == State.LAST);
        if (!show) {
            haulBar.removeAllPlayers();
            return;
        }
        int target = Haul.target(in.size(), phase);
        if (state == State.LAST) {
            haulBar.setName(Component.translatable("exile_frontier.boss.dragon.last_haul", Math.max(0, (COUNTDOWN - stateTicks) / 20)));
        } else {
            haulBar.setName(Component.translatable("exile_frontier.boss.dragon.haul"));
        }
        haulBar.setProgress(Math.max(0.0F, Math.min(1.0F, haul.value() / target)));
        for (ServerPlayer p : level.players()) {
            if (holds(p.position())) haulBar.addPlayer(p);
            else haulBar.removePlayer(p);
        }
    }

    /** A hand on a winch: its harpoon if it is loaded, its crank if its chain is on the dragon. */
    void use(ServerLevel level, BlockPos pos, ServerPlayer player) {
        long now = level.getGameTime();
        Winch winch = null;
        int index = -1;
        for (int i = 0; i < 4; i++) {
            if (winches[i].holds(pos)) {
                winch = winches[i];
                index = i;
            }
        }
        if (winch == null) return;
        if (winch.latched(now)) {
            winch.hands.put(player.getUUID(), now);
            if (age % 10 == 0) BossSound.play(level, winch.top(), "boss.dragon.crank", 1.0F, 1.0F);
            return;
        }
        boolean idle = state == State.COILED || state == State.WAKE || state == State.SKY || state == State.UNBOUND;
        if (idle || now < winch.reloadAt || now < winch.scorchedUntil) {
            if (now % 10 == 0) Cue.no(player, pos, Why.TIME);
            return;
        }
        winch.reloadAt = now + 80;
        int from = index;
        BossSound.play(level, winch.top(), "boss.dragon.harpoon", 2.0F, 1.0F);
        LayerShot.fire(level, LayerRegistry.SEAL_HARPOON.get(), winch.top().add(0, 0.6, 0), player.getLookAngle().scale(3.0), 19)
                .gravity(0.02).reach(0.8).trail(ParticleTypes.CRIT)
                .strikes(e -> e instanceof EnderDragonPart part && part.parentMob.getUUID().equals(boss)
                        && (phase < 3 || "wing".equals(part.name)), (shot, hit) -> latch(level, from));
    }

    /** A harpoon is on it: winch {@code i}'s chain holds for 300 ticks (240, then 200), or until it is down. */
    void latch(ServerLevel level, int i) {
        long now = level.getGameTime();
        Winch w = winches[i];
        boolean held = state == State.LAST || state == State.CRASH || state == State.GROUNDED;
        w.chainUntil = held ? Long.MAX_VALUE : now + (phase >= 3 ? 200 : phase == 2 ? 240 : 300);
        if (++w.latches >= 2 && hollow(level)) guarded = i;
        BossSound.play(level, w.top(), "boss.dragon.latch", 4.0F, 1.0F);
    }

    /** Hollow: the winch it has learned is scorched with violet frost and cannot fire for 300 ticks. */
    void scorch(ServerLevel level, int i, long now) {
        Winch w = winches[i];
        w.scorchedUntil = now + 300;
        w.latches = 0;
        guarded = -1;
        level.sendParticles(VIOLET, w.top().x, w.top().y, w.top().z, 40, 1.0, 1.0, 1.0, 0.0);
    }

    /** A breath pool or a crater, laid on the lowest ground under {@code at}; placed blocks in a pool dissolve. */
    void hazard(ServerLevel level, Vec3 at, double radius, int ticks, float share, String damage, boolean breath) {
        long now = level.getGameTime();
        Vec3 on = new Vec3(at.x, ground(level, at.x, at.z), at.z);
        hazards.add(new Hazard(on, radius, now + ticks, share, damage, breath));
        if (!breath) return;
        for (BlockPos p : new ArrayList<>(placed.positions())) {
            if (flatBetween(Vec3.atCenterOf(p), on) <= radius * radius) placed.lay(p, now + 40);
        }
    }

    private void hazards(ServerLevel level, EnderDragon dragon, long now, List<ServerPlayer> in) {
        if (hazards.isEmpty()) return;
        hazards.removeIf(h -> h.until() <= now);
        for (Hazard h : hazards) {
            if (age % 5 == 0) {
                level.sendParticles(h.breath() ? ParticleTypes.DRAGON_BREATH : ParticleTypes.FLAME, h.at().x, h.at().y + 0.2, h.at().z,
                        (int) (h.radius() * 4), h.radius() * 0.5, 0.1, h.radius() * 0.5, 0.0);
            }
            for (ServerPlayer p : in) {
                if (Math.abs(p.getY() - h.at().y) > 2.5) continue;
                double d = flatBetween(p.position(), h.at());
                if (d <= h.radius() * h.radius() && age % 10 == 0) strike(dragon, p, h.damage(), h.share(), false);
                if (phase >= 3 && h.breath() && d <= 16.0 && d > 0.04) { // Undertow: pools pull
                    Vec3 pull = h.at().subtract(p.position()).multiply(1, 0, 1).normalize().scale(0.08);
                    p.push(pull.x, 0.0, pull.z);
                    p.hurtMarked = true;
                }
            }
        }
    }

    /**
     * The Sky Breaks: every chain has snapped; it climbs to the Seal and butts it twice, and six stars come through
     * the crack, each on a pillar that holds no winch. Each pillar's fall is drawn 80 ticks ahead and it comes down as
     * a ridge of obsidian, the cover phase two's Flood is fought from.
     */
    private void sky(ServerLevel level, EnderDragon dragon, SealPhase seal, long now, List<ServerPlayer> in) {
        seal.fly(new Vec3(centre.getX() + 0.5, ceiling - 10.0, centre.getZ() + 0.5), 1.5F);
        if (stateTicks == 1) {
            doomed.clear();
            List<SpikeFeature.EndSpike> spikes = new ArrayList<>(SpikeFeature.getSpikesForLevel(level));
            for (Winch w : winches) { // the pillar nearest each winch stands
                SpikeFeature.EndSpike near = null;
                for (SpikeFeature.EndSpike s : spikes) {
                    if (near == null || w.pos.distToCenterSqr(s.getCenterX(), w.pos.getY(), s.getCenterZ())
                            < w.pos.distToCenterSqr(near.getCenterX(), w.pos.getY(), near.getCenterZ())) near = s;
                }
                spikes.remove(near);
            }
            for (int i = 0; i < Math.min(6, spikes.size()); i++) {
                SpikeFeature.EndSpike s = spikes.get(i);
                doomed.add(new double[] {s.getCenterX(), s.getCenterZ(), s.getRadius(), s.getHeight()});
            }
        }
        if (stateTicks == 30 || stateTicks == 50) {
            BossSound.play(level, dragon.position(), "boss.dragon.seal_crack", 16.0F, 1.0F);
            level.sendParticles(LIGHT, dragon.getX(), ceiling, dragon.getZ(), 200, 20.0, 0.5, 20.0, 0.0);
        }
        for (int i = 0; i < doomed.size(); i++) {
            double[] pillar = doomed.get(i);
            int falls = 80 + 20 * i, since = stateTicks - 20 * i;
            GroundLane line = ridgeLine(level, pillar);
            if (since >= 0 && stateTicks < falls) line.draw(level, since / 80.0);
            if (stateTicks == falls - 20) {
                LayerShot.fire(level, LayerRegistry.FALLING_STAR.get(), new Vec3(pillar[0] + 0.5, pillar[3] + 60.0, pillar[1] + 0.5),
                        new Vec3(0, -3.0, 0), 20).trail(ParticleTypes.END_ROD);
            }
            if (stateTicks == falls) topple(level, dragon, pillar, line, in);
        }
        if (stateTicks >= 200) {
            phase = 2;
            attacks.woke(now);
            BossSound.play(level, dragon.position(), "boss.dragon.roar", 8.0F, 1.0F);
            go(State.FLY);
        }
    }

    /**
     * Where a pillar's ridge lies: across the way to the portal, six blocks in from the pillar's foot, 24 long. The
     * plan fans the ridges outward; a wall that runs out from the portal hides nobody from a breath that sweeps round
     * it, so they lie across it instead (DESIGN-CALLS, "The Dragon's layer").
     */
    private GroundLane ridgeLine(ServerLevel level, double[] pillar) {
        Vec3 foot = new Vec3(pillar[0] + 0.5, 0, pillar[1] + 0.5);
        Vec3 inward = new Vec3(centre.getX() + 0.5 - foot.x, 0, centre.getZ() + 0.5 - foot.z).normalize();
        Vec3 mid = foot.add(inward.scale(pillar[2] + 6.0));
        Vec3 across = new Vec3(-inward.z, 0, inward.x);
        double y = ground(level, mid.x, mid.z);
        return new GroundLane(new Vec3(mid.x - across.x * 12.0, y, mid.z - across.z * 12.0),
                new Vec3(mid.x + across.x * 12.0, y, mid.z + across.z * 12.0), 2.5, LIGHT);
    }

    private void topple(ServerLevel level, EnderDragon dragon, double[] pillar, GroundLane line, List<ServerPlayer> in) {
        int cx = (int) pillar[0], cz = (int) pillar[1], r = (int) pillar[2] + 1, top = (int) pillar[3] + 6;
        int base = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx + r + 2, cz);
        if (base <= level.getMinBuildHeight() + 1) base = centre.getY();
        FightBlocks column = new FightBlocks(new BoundingBox(cx - r, base, cz - r, cx + r, top, cz + r));
        column.take(level);
        column.clear(level);
        toppled.add(column);
        for (ServerPlayer p : in) {
            boolean onTop = Math.abs(p.getX() - cx) <= r + 1 && Math.abs(p.getZ() - cz) <= r + 1 && p.getY() > base + 6;
            if (onTop) p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60));
            else if (inLane(line, p.position())) strike(dragon, p, "dragon_pillar", 0.35F, false);
        }
        Vec3 along = line.to().subtract(line.from()).normalize();
        Vec3 side = new Vec3(-along.z, 0, along.x);
        for (int k = 0; k <= 24; k++) {
            for (int s = -1; s <= 1; s++) {
                double x = line.from().x + along.x * k + side.x * s, z = line.from().z + along.z * k + side.z * s;
                int ground = (int) Math.floor(ground(level, x, z));
                for (int h = 0; h < 3; h++) {
                    BlockPos at = BlockPos.containing(x, ground + h, z);
                    if (level.getBlockState(at).canBeReplaced()) ridges.place(level, at, Blocks.OBSIDIAN.defaultBlockState(), Long.MAX_VALUE);
                }
            }
        }
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, cx + 0.5, base + 2.0, cz + 0.5, 3, 2.0, 2.0, 2.0, 0.0);
        BossSound.play(level, new Vec3(cx, base, cz), "boss.dragon.pillar_fall", 8.0F, 1.0F);
    }

    /**
     * The Last Haul: at 5% it climbs to the crack and claws at it. Every winch reloads, chains hold until it is down,
     * and the bar counts 600 ticks. Haul it to the ground and it stays there until it dies; let the count run out and
     * it tears free and comes back at 20%.
     */
    private void last(ServerLevel level, EnderDragon dragon, SealPhase seal, long now, List<ServerPlayer> in) {
        int chains = chains(now);
        double high = ceiling - 10.0, low = centre.getY() + 22.0;
        double y = high - (high - low) * Math.min(1.0, haul.value() / Haul.target(in.size(), phase));
        seal.fly(new Vec3(centre.getX() + 0.5 + Math.cos(course) * 12.0, y, centre.getZ() + 0.5 + Math.sin(course) * 12.0), 1.0F);
        if (flat(dragon.position()) > 8.0 * 8.0 && stateTicks % 60 == 0) course += 2.0;
        if (stateTicks % 60 == 0 && !in.isEmpty()) attacks.boltAtACranker(level, dragon, now, in);
        if (chains > 0 && haul.crank(hands(level, now), chains, solo(in), Haul.target(in.size(), phase))) {
            lastGround = true;
            crash(level, dragon, now);
            return;
        }
        if (stateTicks >= COUNTDOWN + 30) {
            snapChains(level, now, 100);
            dragon.setHealth(dragon.getMaxHealth() * 0.2F);
            go(State.FLY);
        }
    }

    @Override
    protected void emptied(ServerLevel level, Mob mob) {
        if (!live()) return;
        // A wipe: it coils again, the pillars stand, the ridges and pools are gone.
        dropBlows();
        attacks.cancel();
        restore(level);
        for (Winch w : winches) {
            w.chainUntil = 0;
            w.reloadAt = 0;
            w.scorchedUntil = 0;
            w.latches = 0;
            w.hands.clear();
        }
        haul.drop();
        phase = 1;
        lastGround = false;
        guarded = -1;
        wing[0] = wing[1] = 0;
        torn[0] = torn[1] = 0;
        fallen.clear();
        go(State.COILED);
    }

    private void restore(ServerLevel level) {
        ridges.undoAll(level);
        for (FightBlocks column : toppled) column.restore(level);
        toppled.clear();
        placed.undoAll(level);
        hazards.clear();
        haulBar.removeAllPlayers();
    }

    @Override
    public float bossHurt(ServerLevel level, Mob mob, DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !(mob instanceof EnderDragon dragon)) return amount;
        long now = level.getGameTime();
        EnderDragonPart part = lastPartAt == now ? lastPart : null;
        lastPart = null;
        Entity by = source.getEntity();
        if (by != null && flat(by.position()) > ARENA * ARENA) {
            BossSound.play(level, mob.position(), "boss.dragon.curtain_ping", 2.0F, 1.0F);
            return 0.0F;
        }
        if (state == State.COILED) {
            go(State.WAKE);
            return 0.0F;
        }
        if (state == State.WAKE || state == State.SKY || state == State.UNBOUND) return 0.0F;
        float out = amount;
        if (source.is(DamageTypes.BAD_RESPAWN_POINT) || source.getDirectEntity() instanceof EndCrystal) return 0.0F;
        if (source.is(DamageTypeTags.IS_EXPLOSION)) out *= 0.25F;
        if (part != null) {
            // vanilla quarters a hit off the head; undo it, then weigh the part
            if (part != dragon.head) out = out >= 1.25F ? (out - 1.0F) * 4.0F : out / 1.25F;
            if (part == dragon.head) out *= 1.5F;
            else if ("tail".equals(part.name)) out *= 0.6F;
        }
        boolean down = state == State.GROUNDED || state == State.BREAK_FREE;
        out *= down ? (lastGround ? 1.5F : 1.0F) : 0.3F;
        if (!down) { // it cannot die in the air
            float floor = mob.getMaxHealth() * 0.05F;
            if (mob.getHealth() - out < floor) out = mob.getHealth() - floor;
            if (out <= 0.0F) return 0.0F;
        } else if (part != null && "wing".equals(part.name)) {
            EnderDragonPart[] parts = dragon.getSubEntities();
            int side = parts.length > 7 && part == parts[7] ? 1 : 0;
            wing[side] += out;
            if (torn[side] < 2 && wing[side] >= mob.getMaxHealth() * 0.06F) {
                wing[side] = 0;
                torn[side]++;
                BossSound.play(level, part.position(), "boss.dragon.wing_tear", 4.0F, 1.0F);
            }
        }
        return out;
    }

    @Override
    public float playerHurt(ServerLevel level, ServerPlayer player, DamageSource source, float amount) {
        // No passive contact damage: only an attack in progress hurts.
        if (source.is(DamageTypes.MOB_ATTACK) && source.getEntity() != null && source.getEntity().getUUID().equals(boss)) return 0.0F;
        return amount;
    }

    @Override
    public void bossDied(ServerLevel level, Mob mob, DamageSource source) {
        Vec3 at = centreVec().add(0, 1.0, 0);
        drop(level, mob, source, LOOT, at);
        if (tornStages() > 0) {
            ItemEntity more = new ItemEntity(level, at.x, at.y + 0.5, at.z, new ItemStack(DragonRegistry.DRAGON_MEMBRANE.get(), tornStages()));
            more.setGlowingTag(true);
            level.addFreshEntity(more);
        }
        Resonance.bossFell(level.getServer(), FLAG);
    }

    @Override
    public void ended(ServerLevel level) {
        super.ended(level);
        attacks.cancel();
        restore(level);
        fallen.clear();
    }

    @Override
    public void placed(ServerLevel level, BlockPos pos, @Nullable Entity by) {
        if (!live() || !(by instanceof Player) || !holds(Vec3.atCenterOf(pos))) return;
        placed.lay(pos, level.getGameTime() + PLACED_FOR);
    }

    @Override
    public boolean mayBreak(ServerLevel level, BlockPos pos, Player by) {
        if (by.isCreative()) return true;
        if (ridges.has(pos)) return false;
        placed.forget(pos);
        return true;
    }

    @Override
    public CompoundTag save(HolderLookup.Provider registries) {
        CompoundTag tag = super.save(registries);
        tag.putString("State", state.name());
        tag.putInt("StateTicks", stateTicks);
        tag.putInt("Ceiling", ceiling);
        tag.putBoolean("Woken", woken);
        tag.putBoolean("LastGround", lastGround);
        tag.putInt("GroundLeft", groundLeft);
        tag.putFloat("Haul", haul.value());
        tag.putIntArray("Torn", torn);
        tag.putDouble("CrashX", crashAt.x);
        tag.putDouble("CrashY", crashAt.y);
        tag.putDouble("CrashZ", crashAt.z);
        ListTag list = new ListTag();
        for (Winch w : winches) {
            CompoundTag one = new CompoundTag();
            one.putLong("Pos", w.pos.asLong());
            one.putLong("Reload", w.reloadAt);
            one.putLong("Chain", w.chainUntil);
            one.putLong("Scorched", w.scorchedUntil);
            one.putInt("Latches", w.latches);
            one.putLong("Clutch", w.clutchUntil);
            list.add(one);
        }
        tag.put("Winches", list);
        ListTag columns = new ListTag();
        for (FightBlocks column : toppled) {
            CompoundTag one = column.save();
            BoundingBox b = column.box();
            one.putIntArray("Box", new int[] {b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ()});
            columns.add(one);
        }
        tag.put("Toppled", columns);
        ridges.save(tag, "Ridges");
        placed.save(tag, "Placed");
        return tag;
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        super.load(tag, registries);
        try {
            state = State.valueOf(tag.getString("State"));
        } catch (IllegalArgumentException e) {
            state = State.COILED;
        }
        // a set piece is not picked up half way: it flies on, and the fight's own checks start it again
        if (state == State.CRASH || state == State.SKY || state == State.PERCH || state == State.FLOOD || state == State.UNBOUND) state = State.FLY;
        stateTicks = tag.getInt("StateTicks");
        ceiling = Math.max(140, tag.getInt("Ceiling"));
        woken = tag.getBoolean("Woken");
        lastGround = tag.getBoolean("LastGround");
        groundLeft = tag.getInt("GroundLeft");
        haul.set(tag.getFloat("Haul"));
        int[] stages = tag.getIntArray("Torn");
        for (int i = 0; i < 2; i++) torn[i] = i < stages.length ? stages[i] : 0;
        crashAt = new Vec3(tag.getDouble("CrashX"), tag.getDouble("CrashY"), tag.getDouble("CrashZ"));
        ListTag list = tag.getList("Winches", Tag.TAG_COMPOUND);
        for (int i = 0; i < Math.min(4, list.size()); i++) {
            CompoundTag one = list.getCompound(i);
            Winch w = winches[i];
            w.pos = BlockPos.of(one.getLong("Pos"));
            w.reloadAt = one.getLong("Reload");
            w.chainUntil = one.getLong("Chain");
            w.scorchedUntil = one.getLong("Scorched");
            w.latches = one.getInt("Latches");
            w.clutchUntil = one.getLong("Clutch");
            w.inner = WINCH_IN[i];
        }
        for (Tag t : tag.getList("Toppled", Tag.TAG_COMPOUND)) {
            CompoundTag one = (CompoundTag) t;
            int[] b = one.getIntArray("Box");
            if (b.length != 6) continue;
            FightBlocks column = new FightBlocks(new BoundingBox(b[0], b[1], b[2], b[3], b[4], b[5]));
            column.load(one, registries.lookupOrThrow(Registries.BLOCK));
            toppled.add(column);
        }
        ridges.load(tag, "Ridges");
        placed.load(tag, "Placed");
    }
}
