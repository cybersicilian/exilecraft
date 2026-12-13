package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.parts.BossPartEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Tapping and the tap run (docs/bosses/07-slag-regent.md § The memorable moment, #3095), in the Regent's built
 * court ({@link RegentCourt}).
 *
 * <p><b>The Tapping</b>, at half health, {@link #LENGTH} ticks: the furnace roars, the Regent crouches
 * ({@link #TAKEOFF} ticks, its landing marked on the floor) and leaps to the tap hole, and strikes the plug at ticks 40,
 * 60 and 80. The third bursts it, and a front of molten slag runs south down the court at half a block a tick, three
 * wide, with three seconds to step out of it. Through the scene it can be hit but not brought under
 * {@link #FLOOR} of its health, so a burst can't skip what follows. On its knees or fallen it can't leap: it calls from
 * where it is and the furnace taps itself on the same count.
 *
 * <p><b>The tap run</b> is then the court's spine for the rest of the fight: the Regent's own slag
 * ({@link RegentSlag}), kept molten from the tap hole to the south wall, which burns whoever stands in it and lets them
 * walk straight out. Three bridges of polished blackstone rise across it as the front passes, three wide and a block
 * proud of the floor with stair ends, and stay dry. Every {@link #SURGE_PERIOD} ticks a <b>Tap Surge</b> swells it: the
 * floor two blocks either side glows for {@link #SURGE_TELL} ticks, then the run is seven wide for
 * {@link #SURGE_TICKS}. In the Overpour it stays seven wide and the bridges are the only crossing.
 *
 * <p>The plan's sunk channel and sump are the court's to build; until then the run lies on the floor. The bridges and
 * the burst plug are put back when the Regent dies or is sent away.
 */
final class RegentTap {
    /** The Regent's own particles (boss_particles/slag_regent.json). */
    private static final BossParticles.Set FX = BossParticles.of("slag_regent");
    static final String CLIP = "tapping";
    /** Ticks from the scene's cue (the clip's marks, boss_drafts/slag_regent_plan07.py). */
    static final int TAKEOFF = 20;
    static final int LANDS = 32;
    static final int[] STRIKES = {40, 60, 80};
    static final int LENGTH = 100;
    /** Through the scene (and from the start of phase one in the court) its health can't fall below this share. */
    static final float FLOOR = 0.45F;
    private static final double RISE = 3.5;
    /** It lands this many blocks before the furnace's face, the plug within its maul's reach. */
    private static final int STAND_OFF = 4;
    private static final double LANDING_RING = 2.5;
    /** The run's half width in cells either side of the axis: three wide, seven in a surge. */
    static final int HALF = 1;
    static final int SURGE_HALF = 3;
    private static final double FRONT_SPEED = 0.5;
    /** Ticks between relaying the run, inside the slag's molten look (40 ticks) so it never cools. */
    private static final int RELAY = 30;
    static final int SURGE_PERIOD = 400;
    static final int SURGE_TELL = 40;
    static final int SURGE_TICKS = 60;
    /** Where the bridges cross, z from the court's centre: the plan's -10, 0 and 10, drawn in one so the north one clears the furnace's face. */
    static final int[] BRIDGES = {-9, 0, 9};
    private static final int[][] CELL = {{0, 0}};

    private final SlagRegentEntity regent;
    private final BossArena arena;
    private boolean scene;
    private long sceneAt;
    private @Nullable Leap arc;
    private int flown;
    /** The plug has burst and the run runs, this many blocks south of the tap hole so far. */
    private boolean open;
    private double front;
    private boolean wide;
    /** Which bridges stand (a bit each of {@link #BRIDGES}). */
    private int bridged;
    private int surgeTimer;
    private long surgeAt = -1L;
    /** The bridges it raised, taken down with it. */
    private final FightBlocks.Laid bridges = new FightBlocks.Laid((level, pos, early) -> {
        BlockState there = level.getBlockState(pos);
        if (there.is(Blocks.POLISHED_BLACKSTONE) || there.is(Blocks.POLISHED_BLACKSTONE_STAIRS)) level.removeBlock(pos, false);
    });

    RegentTap(SlagRegentEntity regent, BossArena arena) {
        this.regent = regent;
        this.arena = arena;
    }

    /** Whether it fights in its built court, where the furnace has a tap hole. */
    boolean court(ServerLevel level) {
        return level.dimension() == Level.NETHER && RegentCourt.built(level.getServer())
                && RegentCourt.centre(level).equals(arena.centre());
    }

    /** Whether the Tapping is playing. */
    boolean playing() {
        return scene;
    }

    /** Whether the run runs. */
    boolean open() {
        return open;
    }

    /** The Overpour: the run stays seven wide from now on. */
    void setWide(boolean on) {
        wide = on;
    }

    /** Whether {@code at} is within {@code margin} blocks of the run (seen from above), once it runs. */
    boolean near(Vec3 at, double margin) {
        if (!open) return false;
        BlockPos c = arena.centre();
        double dz = at.z - (c.getZ() + RegentCourt.FURNACE_FACE + 1);
        return Math.abs(at.x - (c.getX() + 0.5)) <= (wide ? SURGE_HALF : HALF) + 0.5 + margin && dz >= -margin && dz <= front + margin;
    }

    private BlockPos plug() {
        BlockPos c = arena.centre();
        return new BlockPos(c.getX(), c.getY(), c.getZ() + RegentCourt.FURNACE_FACE);
    }

    // ---- the scene ----------------------------------------------------------------------------------------------

    /** The Tapping starts. Call when nothing else of its own is playing. */
    void begin(ServerLevel level) {
        BlockPos c = arena.centre();
        scene = true;
        sceneAt = level.getGameTime();
        Vec3 to = new Vec3(c.getX() + 0.5, c.getY(), c.getZ() + RegentCourt.FURNACE_FACE + STAND_OFF + 0.5);
        Leap planned = new Leap(regent.position(), to, LANDS - TAKEOFF, RISE);
        boolean leaps = !regent.gait().prone() && regent.onGround()
                && SlagRegentEntity.LIMBS.can(regent.parts(), RegentLeap.CLIP) && clear(level, planned);
        regent.getNavigation().stop();
        if (leaps) {
            float yaw = (float) (Mth.atan2(to.z - regent.getZ(), to.x - regent.getX()) * Mth.RAD_TO_DEG) - 90.0F;
            if (regent.position().distanceToSqr(to) < 1.0) yaw = 180.0F; // already there: it faces the furnace
            regent.setYBodyRot(yaw);
            regent.setYRot(yaw);
            regent.setYHeadRot(yaw);
            regent.cue(SlagRegentEntity.TAPPING_CUE);
            regent.windup(TAKEOFF, new GroundMark(to, LANDING_RING, FX.get("slagfire")), () -> {
                arc = new Leap(regent.position(), to, LANDS - TAKEOFF, RISE);
                flown = 0;
            });
            regent.windup(LANDS, this::touchDown); // then tick() turns it on the plug and holds it there
        } else {
            regent.cue(SlagRegentEntity.STOKE_CUE); // it can't leap: it calls, and the furnace taps itself
            regent.windup(LENGTH, () -> {});
        }
        Vec3 mouth = Vec3.atCenterOf(plug());
        level.playSound(null, mouth.x, mouth.y, mouth.z, SoundEvents.BLAZE_AMBIENT, SoundSource.HOSTILE, 5.0F, 0.3F);
        level.playSound(null, mouth.x, mouth.y, mouth.z, SoundEvents.LAVA_AMBIENT, SoundSource.HOSTILE, 5.0F, 0.4F);
        BossImpact.shake(level, mouth, 40.0, 0.6F, 10); // the furnace answers
    }

    /** Whether its body passes the whole arc without meeting a block. */
    private boolean clear(ServerLevel level, Leap leap) {
        AABB body = regent.getBoundingBox();
        Vec3 home = regent.position();
        for (int t = 1; t <= leap.ticks(); t++) {
            if (!level.noCollision(regent, body.move(leap.at(t).subtract(home)))) return false;
        }
        return true;
    }

    /** Server, first thing each tick: carries it along its leap to the tap hole. */
    void fly() {
        if (arc == null) return;
        arc.carry(regent, ++flown);
        if (flown >= arc.ticks()) touchDown();
    }

    /** Back on the world's physics: landed, killed in the air, or loaded mid-leap. */
    void touchDown() {
        if (arc == null) return;
        arc = null;
        Leap.release(regent);
    }

    /** Server, each tick: the scene's strikes. True while it plays; the tick it returns false after playing, phase two begins. */
    boolean tick(ServerLevel level) {
        if (!scene) return false;
        int t = (int) (level.getGameTime() - sceneAt);
        if (t >= LENGTH || t < 0) {
            scene = false;
            touchDown();
            return false;
        }
        if (arc == null && !regent.windingUp()) { // landed: it turns on the plug and stands there to the scene's end
            regent.setYBodyRot(180.0F);
            regent.setYRot(180.0F);
            regent.setYHeadRot(180.0F);
            regent.windup(LENGTH - t, () -> {});
        }
        for (int i = 0; i < STRIKES.length; i++) {
            if (t == STRIKES[i]) strike(level, i);
        }
        return true;
    }

    /** A strike on the plug: a clang across the court, the plug cracking more each time; the third bursts it. */
    private void strike(ServerLevel level, int i) {
        BlockPos plug = plug();
        Vec3 at = Vec3.atCenterOf(plug);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 5.0F, 0.5F - 0.08F * i);
        level.sendParticles(FX.get("clinker"), at.x, at.y, at.z + 0.7, 20 + 12 * i, 0.4, 0.4, 0.2, 0.15);
        level.sendParticles(FX.get("spatter"), at.x, at.y, at.z + 0.7, 6 + 6 * i, 0.3, 0.3, 0.2, 0.05);
        BossImpact.shake(level, at, 40.0, 0.4F + 0.15F * i, 10);
        if (i < STRIKES.length - 1) return;
        if (level.getBlockState(plug).is(Blocks.IRON_BLOCK)) level.destroyBlock(plug, false);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 4.0F, 0.5F);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.LAVA_EXTINGUISH, SoundSource.HOSTILE, 5.0F, 0.4F);
        level.sendParticles(FX.get("blast"), at.x, at.y, at.z + 1.0, 4, 0.5, 0.3, 0.5, 0.0);
        if (!open) {
            open = true;
            front = 0.0;
        }
    }

    // ---- the run ------------------------------------------------------------------------------------------------

    /** Server, each tick, whatever the Regent is doing: the front runs, the run is kept molten, the surge swells. */
    void run(ServerLevel level) {
        if (!open) return;
        BlockPos c = arena.centre();
        long now = level.getGameTime();
        int z0 = c.getZ() + RegentCourt.FURNACE_FACE + 1;
        int length = c.getZ() + RegentCourt.RADIUS - 1 - z0 + 1;
        int reached = (int) Math.min(length, front);
        if (front < length) {
            front += FRONT_SPEED;
            int next = (int) Math.min(length, front);
            for (int r = reached; r < next; r++) {
                row(level, c, z0 + r, 0, wide ? SURGE_HALF : HALF);
                level.sendParticles(FX.get("spatter"), c.getX() + 0.5, c.getY() + 0.3, z0 + r + 0.5, 6, 1.0, 0.2, 0.3, 0.05);
            }
            if (next > reached && now % 4 == 0) {
                level.playSound(null, c.getX() + 0.5, c.getY(), z0 + next, SoundEvents.LAVA_POP, SoundSource.HOSTILE, 3.0F, 0.5F);
            }
            reached = next;
        }
        for (int b = 0; b < BRIDGES.length; b++) { // each bridge rises once the front has passed it
            if ((bridged & 1 << b) == 0 && c.getZ() + BRIDGES[b] + 1 < z0 + reached && raise(level, c, BRIDGES[b])) bridged |= 1 << b;
        }
        if (now % RELAY == 0) {
            for (int r = 0; r < reached; r++) row(level, c, z0 + r, 0, wide ? SURGE_HALF : HALF);
        }
        surge(level, now, c, z0, reached);
    }

    /** Lays the run's row at {@code z}, the cells from {@code from} to {@code to} either side of the axis, bridges left dry. */
    private void row(ServerLevel level, BlockPos c, int z, int from, int to) {
        boolean bridge = false;
        for (int b : BRIDGES) bridge |= Math.abs(z - (c.getZ() + b)) <= 1;
        for (int x = -to; x <= to; x++) {
            if (Math.abs(x) < from || bridge && Math.abs(x) <= HALF + 1) continue;
            BlockPos at = new BlockPos(c.getX() + x, c.getY(), z);
            for (BlockPos laid : RegentSlag.splash(level, at, CELL)) regent.rememberFire(laid);
        }
    }

    /**
     * Raises the bridge at {@code z}: a deck over the run, three wide, with a stair at each end. Not while the Regent
     * stands in its way; anyone else on the spot is lifted onto it.
     */
    private boolean raise(ServerLevel level, BlockPos c, int z) {
        AABB span = new AABB(c.getX() - HALF - 1, c.getY(), c.getZ() + z - 1, c.getX() + HALF + 2, c.getY() + 1, c.getZ() + z + 2);
        if (regent.getBoundingBox().intersects(span)) return false;
        for (int dz = -1; dz <= 1; dz++) {
            for (int x = -HALF - 1; x <= HALF + 1; x++) {
                BlockPos pos = new BlockPos(c.getX() + x, c.getY(), c.getZ() + z + dz);
                BlockState there = level.getBlockState(pos);
                if (!there.canBeReplaced()) continue; // something of the players' stands here: left alone
                BlockState state = Math.abs(x) <= HALF ? Blocks.POLISHED_BLACKSTONE.defaultBlockState()
                        : Blocks.POLISHED_BLACKSTONE_STAIRS.defaultBlockState()
                                .setValue(StairBlock.FACING, x < 0 ? Direction.EAST : Direction.WEST);
                bridges.place(level, pos, state, Long.MAX_VALUE);
            }
        }
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, span, e -> e != regent && !(e instanceof BossPartEntity))) {
            e.teleportTo(e.getX(), c.getY() + 1.0, e.getZ());
        }
        level.playSound(null, c.getX() + 0.5, c.getY(), c.getZ() + z + 0.5, SoundEvents.DEEPSLATE_PLACE, SoundSource.BLOCKS, 3.0F, 0.5F);
        return true;
    }

    /** The Tap Surge: every {@link #SURGE_PERIOD} ticks of phase two the run swells to seven wide for a while. */
    private void surge(ServerLevel level, long now, BlockPos c, int z0, int reached) {
        if (wide || scene || regent.phase() != 2) return;
        if (surgeAt < 0) {
            if (regent.stands() || ++surgeTimer < SURGE_PERIOD) return; // never on top of a gutter or its backdraft
            surgeTimer = SURGE_PERIOD;
            if (!regent.director.admit(null, now, SURGE_TELL)) return;
            surgeTimer = 0;
            surgeAt = now;
            Vec3 mouth = Vec3.atCenterOf(plug());
            level.playSound(null, mouth.x, mouth.y, mouth.z, SoundEvents.BLAZE_AMBIENT, SoundSource.HOSTILE, 5.0F, 0.3F);
            level.playSound(null, mouth.x, mouth.y, mouth.z, SoundEvents.LAVA_AMBIENT, SoundSource.HOSTILE, 5.0F, 0.6F);
            return;
        }
        long t = now - surgeAt;
        if (t < SURGE_TELL) { // the floor either side glows, and the run bubbles
            if (t % 4 == 0) {
                for (int r = 0; r < reached; r++) {
                    for (int x = HALF + 1; x <= SURGE_HALF; x++) {
                        level.sendParticles(FX.get("slagfire"), c.getX() + 0.5 + x, c.getY() + 0.1, z0 + r + 0.5, 1, 0.2, 0.0, 0.2, 0.0);
                        level.sendParticles(FX.get("slagfire"), c.getX() + 0.5 - x, c.getY() + 0.1, z0 + r + 0.5, 1, 0.2, 0.0, 0.2, 0.0);
                    }
                    if (r % 3 == 0) level.sendParticles(FX.get("spatter"), c.getX() + 0.5, c.getY() + 0.3, z0 + r + 0.5, 1, 1.0, 0.1, 0.3, 0.0);
                }
            }
            return;
        }
        if (t >= SURGE_TELL + SURGE_TICKS) { // it draws back: what spilled crusts over at once
            for (int r = 0; r < reached; r++) {
                for (int x = HALF + 1; x <= SURGE_HALF; x++) {
                    for (int side = -1; side <= 1; side += 2) {
                        BlockPos at = new BlockPos(c.getX() + side * x, c.getY(), z0 + r);
                        RegentSlag.quench(level, at);
                        RegentSlag.quench(level, at.above());
                        RegentSlag.quench(level, at.below());
                    }
                }
            }
            surgeAt = -1L;
            return;
        }
        if ((t - SURGE_TELL) % 20 == 0) {
            for (int r = 0; r < reached; r++) row(level, c, z0 + r, HALF + 1, SURGE_HALF);
        }
    }

    // ---- its end ------------------------------------------------------------------------------------------------

    /** The Regent died or was sent away: the bridges come down and the tap hole is plugged again, for the next fight. */
    void end(ServerLevel level) {
        touchDown();
        scene = false;
        bridges.undoAll(level);
        bridged = 0;
        if (open && court(level)) {
            BlockPos plug = plug();
            if (level.isLoaded(plug) && level.getBlockState(plug).canBeReplaced()) {
                level.setBlock(plug, Blocks.IRON_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        open = false;
        surgeAt = -1L;
    }

    void save(CompoundTag tag) {
        tag.putBoolean("TapOpen", open);
        tag.putDouble("TapFront", front);
        tag.putInt("TapBridged", bridged);
        bridges.save(tag, "TapBridge");
    }

    void load(CompoundTag tag) {
        open = tag.getBoolean("TapOpen");
        front = tag.getDouble("TapFront");
        bridged = tag.getInt("TapBridged");
        bridges.load(tag, "TapBridge");
    }
}
