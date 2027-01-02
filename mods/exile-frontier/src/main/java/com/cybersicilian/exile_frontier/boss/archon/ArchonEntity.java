package com.cybersicilian.exile_frontier.boss.archon;

import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.archon.ArchonRig.Act;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.PartedBoss;
import com.cybersicilian.exile_frontier.foundry.ColdRoom;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The Archon, Eternal (docs/bosses/22-archon.md): the artificer who made the order's pattern and has never died,
 * wearing the twelfth pod's inner shell on his back, the Long Fork in his hand and the Count of fifteen lamps over his
 * head. His verb is the group's: <b>choose where the Count puts you back</b>, standing where you will want to be at
 * the Take, or breaking your own pattern to stay as you are.
 *
 * <p>Slice 1 (this class): the body, his parts (the shell, its glass wings, the breather), the synced Count (one lamp
 * out every second, the Take at five, the Put back at zero, then it lights again), his three phases by health (65%,
 * 30%; Iteration One takes the shell off), his wake as summon and omen, his death and flag, and his finisher (Counted
 * Out, {@link ArchonFinisher}), his limbs ({@link ArchonRig#LIMBS}: the left forearm and the Long Fork break, a shin
 * brought down at the knee keeps him on it). Slice 2 so far: the patterns and the put-back ({@link ArchonPatterns},
 * {@link ArchonPattern}), his own pattern in phase 2, Hollow's retake and Counted Out's free; the Count's periods by
 * phase (the lamps light over 60 ticks, then run down in 500, 420 and 360 ticks all told, the last five always a
 * second apiece); his attacks, the pods' vents, the room's rules and Dissonant's Over Again ({@link ArchonAttacks}).
 * In the Cold Room ({@link ColdRoom}) he knows its centre, lanes and pods ({@link #setRoom}); called anywhere else (an
 * operator's summon) the spot he woke on stands for the plinth, and the vents run without pods. The rest of slice 2
 * (#3112): the step back into phase 2 (60 ticks nothing lands on him while he walks to the plinth, the wings open
 * and the wall pods light with the sleepers' names), the Seal Arc ({@link ArchonSeals}), the Spent Iterations
 * ({@link SpentIterationEntity}), per-limb health in a pattern, the synced lanes ({@link #ventMask}, drawn by the
 * client in {@link #aiStep}, #3454) and his two sizes: 1.75 by 4.0 in the shell, 1.0 by 2.75 out of it.
 */
public class ArchonEntity extends PartedBoss implements GeoEntity {
    public static final String FLAG = "boss/archon";
    static final float PHASE_2 = 0.65F, PHASE_3 = 0.30F, PHASE_4 = 0.12F;
    static final double SEAL = 28.0;
    /** How far round him the Count takes players: the room. */
    static final double ROOM = 32.0;

    private static final EntityDataAccessor<Integer> COUNT =
            SynchedEntityData.defineId(ArchonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> SHELLED =
            SynchedEntityData.defineId(ArchonEntity.class, EntityDataSerializers.BOOLEAN);
    /** The shell's glass wings stand open (from phase 2). */
    private static final EntityDataAccessor<Boolean> WINGS =
            SynchedEntityData.defineId(ArchonEntity.class, EntityDataSerializers.BOOLEAN);
    /** The lanes in tell or venting: bit {@code i} for the pod at place {@code i} of the room's clock. */
    private static final EntityDataAccessor<Integer> VENT_MASK =
            SynchedEntityData.defineId(ArchonEntity.class, EntityDataSerializers.INT);
    /** The middle of his room on its floor, for the client: it draws the lanes of {@link #VENT_MASK} from here. */
    private static final EntityDataAccessor<org.joml.Vector3f> CENTRE =
            SynchedEntityData.defineId(ArchonEntity.class, EntityDataSerializers.VECTOR3);
    /** Ticks of the step back into phase 2, and his sizes in and out of the shell (the type's own is 1.2 by 2.75). */
    static final int STEP_BACK = 60;
    static final float TYPE_W = 1.2F, TYPE_H = 2.75F, SHELL_W = 1.75F, SHELL_H = 4.0F, BARE_W = 1.0F, BARE_H = 2.75F;

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private int countTick;
    /** The lamps are lighting, one every {@link ArchonRig#LIGHT_STEP} ticks, before the Count runs down again. */
    private boolean lighting;
    private final ArchonPatterns patterns = new ArchonPatterns(this);
    private final ArchonAttacks attacks = new ArchonAttacks(this);
    private final ArchonSeals seals = new ArchonSeals(this);
    /** Ticks left of the step back to the plinth. */
    private int stepBack;
    /** The wall pods whose panels bear a name (bit {@code i} for place {@code i}): a Spent Iteration walks out of these. */
    private int named;
    /** Mirrors {@link #SHELLED} for his size: read while the entity is still being built, before its synced data. */
    private boolean shellOn = true;
    /** The Cold Room's centre (its floor block under the plinth), when he woke there. */
    private @Nullable BlockPos room;
    /** Where he woke, when not in the Cold Room: it stands for the plinth. */
    private @Nullable Vec3 anchor;
    /** Ticks nothing can hurt him: Iteration One. */
    private int untouchable;

    public ArchonEntity(EntityType<? extends ArchonEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.NOTCHED_12, SEAL);
        refreshDimensions(); // the shell's box from the start: a new entity takes its type's size without asking
    }

    /** The Afterlight's last fight, level 100. */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 40500.0)
                .add(Attributes.ARMOR, 18.0)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.9)
                .add(Attributes.MOVEMENT_SPEED, 0.26)
                .add(Attributes.ATTACK_DAMAGE, 22.0);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return ArchonRig.PARTS;
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(COUNT, ArchonRig.LAMPS);
        builder.define(SHELLED, true);
        builder.define(WINGS, false);
        builder.define(VENT_MASK, 0);
        builder.define(CENTRE, new org.joml.Vector3f());
    }

    /** Client and server: the wings stand open (he opened them stepping back into phase 2). */
    public boolean wingsOpen() {
        return entityData.get(WINGS);
    }

    /** Client and server: the lanes in tell or venting, bit {@code i} for the pod at place {@code i}. */
    public int ventMask() {
        return entityData.get(VENT_MASK);
    }

    void ventMask(int mask) {
        if (mask != ventMask()) {
            entityData.set(CENTRE, centre().toVector3f()); // before the mask: a client draws from it at once
            entityData.set(VENT_MASK, mask);
        }
    }

    /** Client: the room's middle as last synced with the lanes. */
    public Vec3 syncedCentre() {
        return new Vec3(entityData.get(CENTRE));
    }

    /**
     * The spots along one lane's two edges, from the plinth's lip to the wall: where the frost creeps while its pod
     * is in tell or venting. Shared by the client's drawing and the tests.
     */
    static java.util.List<Vec3> laneEdges(Vec3 centre, int place, double step) {
        java.util.List<Vec3> out = new java.util.ArrayList<>();
        double[] u = ColdRoom.toward(place);
        for (double r = ColdRoom.LANE_FROM; r <= ColdRoom.R; r += step) {
            double x = centre.x + u[0] * r, z = centre.z + u[1] * r;
            for (int side = -1; side <= 1; side += 2) {
                out.add(new Vec3(x - u[1] * ColdRoom.LANE_HALF * side, centre.y + 0.1, z + u[0] * ColdRoom.LANE_HALF * side));
            }
        }
        return out;
    }

    /** The places whose bit is set in a vent mask, in clock order. */
    static java.util.List<Integer> ventPlaces(int mask) {
        java.util.List<Integer> out = new java.util.ArrayList<>();
        for (int i = 0; i < ColdRoom.PLACES; i++) {
            if ((mask >> i & 1) != 0) out.add(i);
        }
        return out;
    }

    /**
     * The client reads {@link #VENT_MASK} (#3454): every fourth tick it draws rime along the edges of each lane in
     * tell or venting, from the synced centre. The server no longer sends the tell's particles; the vapour of an
     * active lane is still the server's.
     */
    @Override
    public void aiStep() {
        super.aiStep();
        if (!level().isClientSide || tickCount % 4 != 0) return;
        int mask = ventMask();
        if (mask == 0) return;
        Vec3 c = syncedCentre();
        ParticleOptions rime = ArchonRig.fx(ArchonRig.P_RIME);
        for (int place : ventPlaces(mask)) {
            for (Vec3 at : laneEdges(c, place, 1.5)) {
                level().addParticle(rime, at.x + (random.nextDouble() - 0.5) * 0.1, at.y, at.z + (random.nextDouble() - 0.5) * 0.1,
                        0.0, 0.0, 0.0);
            }
        }
    }

    ArchonSeals seals() {
        return seals;
    }

    /** He is walking back to the plinth into phase 2: nothing lands on him and he starts nothing. */
    boolean steppingBack() {
        return stepBack > 0;
    }

    /** Whether the pod at place {@code i} bears a name on its panel (from phase 2). */
    boolean named(int place) {
        return (named >> place & 1) != 0;
    }

    /** His box: the shell's while he wears it, his own once Iteration One has taken it off; a knee still lowers it. */
    @Override
    protected net.minecraft.world.entity.EntityDimensions getDefaultDimensions(net.minecraft.world.entity.Pose pose) {
        return super.getDefaultDimensions(pose).scale((shellOn ? SHELL_W : BARE_W) / TYPE_W, (shellOn ? SHELL_H : BARE_H) / TYPE_H);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (SHELLED.equals(key)) {
            shellOn = entityData.get(SHELLED);
            refreshDimensions();
        }
    }

    /** Client and server: the Count's lamps still lit (15 to 0). */
    public int count() {
        return entityData.get(COUNT);
    }

    /** Client and server: he still wears the pod's shell (until Iteration One). */
    public boolean shelled() {
        return entityData.get(SHELLED);
    }

    /** He woke in the Cold Room whose centre block is {@code centre}: its lanes and pods are his. */
    public void setRoom(BlockPos centre) {
        room = centre;
    }

    @Nullable BlockPos room() {
        return room;
    }

    /** The middle of his room, on its floor: the plinth, or where he woke. */
    Vec3 centre() {
        if (room != null) return new Vec3(room.getX() + 0.5, room.getY() + 1.0, room.getZ() + 0.5);
        if (anchor == null) anchor = position();
        return anchor;
    }

    /** Where he stands at home: in front of his casing. */
    Vec3 threshold() {
        return room != null ? ColdRoom.threshold(room) : centre();
    }

    ArchonAttacks attacks() {
        return attacks;
    }

    /** Whether he still has the limb a clip is made with ({@link ArchonRig#LIMBS}). */
    boolean can(Act act) {
        return ArchonRig.LIMBS.can(parts(), act.clip);
    }

    /** Turns him to face a spot at once, body and head, and gives the yaw: a blow is aimed from it. */
    float face(Vec3 at) {
        float yaw = (float) (Mth.atan2(at.z - getZ(), at.x - getX()) * Mth.RAD_TO_DEG) - 90.0F;
        setYRot(yaw);
        yRotO = yaw;
        setYBodyRot(yaw);
        setYHeadRot(yaw);
        return yaw;
    }

    /** A fair blow of his ({@link #windup}), for his attacks. */
    void windUp(int ticks, @Nullable GroundTell mark, Runnable land) {
        windup(ticks, mark, land);
    }

    /** Ticks to the Count's zero once the Take has been made (100 at most), or -1 before the Take. */
    int toZero() {
        int lit = count();
        return lighting || lit > ArchonRig.TAKE_AT || lit <= 0 ? -1 : lit * ArchonRig.COUNT_STEP - countTick;
    }

    /** The Count starts over: the lamps go dark and light again. */
    void resetCount() {
        entityData.set(COUNT, 0);
        countTick = 0;
        lighting = true;
    }

    /** For the GameTests: the Count stands at {@code lit} lamps, running down (at {@link ArchonRig#TAKE_AT} the Take is just made). */
    void countForTest(int lit) {
        entityData.set(COUNT, lit);
        countTick = 0;
        lighting = false;
    }

    /** Plays one of his clips everywhere: on every client by its event, and on his hitboxes here. */
    void act(Act act) {
        level().broadcastEntityEvent(this, act.event);
        parts().play(act.clip);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level) || revealing()) return;
        if (untouchable > 0) untouchable--;
        if (stepBack > 0) walkBack(level);
        float share = getHealth() / getMaxHealth();
        if (phase() < 2 && share <= PHASE_2) setPhase(2);
        else if (phase() < 3 && share <= PHASE_3) setPhase(3);
        else if (phase() == 3 && share <= PHASE_4 && (Resonance.dissonant(level.getServer()) || com.cybersicilian.exile_frontier.boss.Recurrence.evolved(this))) setPhase(4);
        if (!attacks.atHome()) count(level); // the Count rests while he is home
        patterns.tick(level);
        attacks.tick(level);
        seals.tick(level);
    }

    /**
     * The step back into phase 2: he walks to the plinth's lip (set there at the end if something was in his way) and
     * turns to the door, while the pods light their panels.
     */
    private void walkBack(ServerLevel level) {
        Vec3 home = threshold();
        if (--stepBack > 0) {
            if (position().distanceToSqr(home) > 1.0) getNavigation().moveTo(home.x, home.y, home.z, 1.4);
            else getNavigation().stop();
            return;
        }
        getNavigation().stop();
        if (position().distanceToSqr(home) > 4.0) teleportTo(home.x, home.y, home.z);
        level.sendParticles(ArchonRig.fx(ArchonRig.P_RIME), getX(), getY() + 2.0, getZ(), 30, 1.2, 1.0, 1.2, 0.05);
    }

    /**
     * The players in his room, who the Count takes: anywhere inside the Cold Room, or within the seal's reach of him
     * when he was called somewhere else.
     */
    java.util.List<Player> players() {
        if (room == null) {
            return level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(ROOM, 12.0, ROOM),
                    p -> p.isAlive() && !p.isSpectator() && !p.isCreative());
        }
        Vec3 c = centre();
        double reach = ColdRoom.R + 0.5;
        return level().getEntitiesOfClass(Player.class,
                new AABB(c.x - reach, c.y - 1.0, c.z - reach, c.x + reach, c.y + ColdRoom.DOME_H + 2.0, c.z + reach),
                p -> p.isAlive() && !p.isSpectator() && !p.isCreative()
                        && (p.getX() - c.x) * (p.getX() - c.x) + (p.getZ() - c.z) * (p.getZ() - c.z) <= reach * reach);
    }

    ArchonPatterns patterns() {
        return patterns;
    }

    /**
     * Ticks between two lamps going out. From the Take on it is always a second, so the put-back comes 100 ticks after
     * it; before the Take the lamps run slower in the early phases, for a Count of 500, 420 and 360 ticks with its
     * lighting.
     */
    private int countStep() {
        if (count() <= ArchonRig.TAKE_AT) return ArchonRig.COUNT_STEP;
        return switch (Math.min(3, phase())) {
            case 1 -> 34;
            case 2 -> 26;
            default -> ArchonRig.COUNT_STEP;
        };
    }

    /**
     * The Count: the lamps light, then go out one by one; the Take at five lays the patterns ({@link ArchonPatterns}),
     * zero puts back, and the room's rules run at zero ({@link ArchonAttacks#zero}).
     */
    private void count(ServerLevel level) {
        if (lighting) {
            if (++countTick < ArchonRig.LIGHT_STEP) return;
            countTick = 0;
            int lit = Math.min(ArchonRig.LAMPS, count() + 1);
            entityData.set(COUNT, lit);
            BossSound.play(level, position(), ArchonRig.S_COUNT_LIGHT, 1.5F, 0.8F + 0.05F * lit);
            if (lit >= ArchonRig.LAMPS) lighting = false;
            return;
        }
        if (++countTick < countStep()) return;
        countTick = 0;
        int lit = Math.max(0, count() - 1);
        entityData.set(COUNT, lit);
        BossSound.play(level, position(), ArchonRig.S_RELAY, 2.0F, 0.8F + 0.04F * lit);
        if (lit == ArchonRig.TAKE_AT) {
            act(Act.TAKE);
            BossSound.play(level, position(), ArchonRig.S_TAKE, 3.0F, 1.0F);
            patterns.take(level, phase() == 2); // phase 2: his own pattern too
        } else if (lit == 0) {
            freeCountedOut();
            act(Act.PUT_BACK);
            BossSound.play(level, position(), ArchonRig.S_PUT_BACK, 3.0F, 1.0F);
            patterns.putBack(level);
            attacks.zero(level);
            lighting = true;
        }
    }

    /**
     * Counted Out's free (docs/bosses/finishers.md, row 22): someone standing on the held player's own mark when the
     * Count ends frees them, and the Count puts them back there instead.
     */
    private void freeCountedOut() {
        ServerPlayer held = finisher().held();
        Vec3 mark = held == null ? null : patterns.markOf(held.getUUID());
        if (mark == null) return;
        for (Player p : players()) {
            if (p != held && p.position().distanceToSqr(mark) <= 1.5 * 1.5) {
                finisher().free();
                return;
            }
        }
    }

    /** Nothing lands on him through Iteration One. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (untouchable > 0 && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        return super.hurt(source, amount);
    }

    /** Phase 3, Iteration One: he falls, the cradle takes him in, and he steps out without the shell. */
    @Override
    protected void phaseBeat(int from, int to) {
        if (!(level() instanceof ServerLevel level)) return;
        if (to == 4) {
            // Dissonant's Over Again: the casing's lamps run backward once.
            act(Act.OVER_AGAIN);
            windup(40, () -> {});
            return;
        }
        if (to == 2) {
            // He steps back to the plinth and opens the wings; each wall pod lights its panel with a sleeper's name.
            stepBack = STEP_BACK;
            untouchable = STEP_BACK;
            dropBlows();
            attacks.pause(STEP_BACK + 20);
            entityData.set(WINGS, true);
            // Called outside the Cold Room, or with nobody in the Wake Hall's ledger, every place stands for a named pod.
            named = room != null ? ColdRoom.namePods(level, room) : 0;
            if (named == 0) named = (1 << ColdRoom.PLACES) - 1 & ~(1 << ColdRoom.DOOR);
            BossSound.play(level, position(), ArchonRig.S_WINGS, 3.0F, 1.0F);
            return;
        }
        if (to != 3) return;
        // Every pattern shatters without putting anyone back and all hazards end: the group's breather.
        patterns.clear();
        attacks.breather(level, ArchonRig.ITERATION_TICKS);
        seals.clear();
        SpentIterationEntity.crumbleAll(level, this); // the Spent Iterations crumble with the shell
        stepBack = 0;
        untouchable = ArchonRig.ITERATION_TICKS;
        var speed = getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.setBaseValue(0.30); // out of the shell he is quicker
        act(Act.ITERATION_ONE);
        windup(ArchonRig.ITERATION_TICKS, () -> {
            entityData.set(SHELLED, false);
            parts().shatter(ArchonRig.SHELL, true);
        });
    }

    @Override
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {
        if (!(level() instanceof ServerLevel level)) return;
        if (!ArchonRig.SHELL.equals(zone)) act(Act.FLINCH); // he rocks back off the blow (the shell goes by script)
        level.sendParticles(ArchonRig.fx(ArchonRig.P_RIME), at.x, at.y, at.z, 20, 0.4, 0.5, 0.4, 0.08);
        level.sendParticles(ArchonRig.fx(ArchonRig.P_DUST), at.x, at.y, at.z, 16, 0.4, 0.5, 0.4, 0.06);
    }

    /** The reveal: the pod opens and he steps out, the visor lighting last. */
    @Override
    protected void onReveal(int ticks) {
        act(Act.WAKE);
        resetCount(); // the fifteen lamps light one by one once he has stepped out
        if (level() instanceof ServerLevel level) BossSound.play(level, position(), ArchonRig.S_WAKE, 3.0F, 1.0F);
        if (ticks < ArchonRig.WAKE_TICKS) windup(ArchonRig.WAKE_TICKS, () -> {});
    }

    /** S6 The Twelfth Pod is his reveal, and he says its one line himself (#1257). */
    @Override
    protected boolean revealFollows() {
        return true;
    }

    @Override
    public boolean playSummon() {
        handleEntityEvent(Act.WAKE.event);
        return true;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        patterns.clear();
        seals.clear();
        if (level() instanceof ServerLevel server) {
            attacks.clear(server);
            SpentIterationEntity.crumbleAll(server, this);
            BossSound.play(server, position(), ArchonRig.S_DEATH, 4.0F, 1.0F);
            FoundryData.get(server.getServer()).setFlag(FLAG);
            com.cybersicilian.exile_frontier.foundry.PodLog.refresh(server.getServer()); // the Pod Log's last entry (#3454)
            Resonance.bossFell(server.getServer());
            server.getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("exile_frontier.boss.archon.defeated"), false);
        }
    }

    @Override
    protected int deathTicks() {
        return ArchonRig.DEATH_TICKS;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (!ArchonRig.play(this, id)) super.handleEntityEvent(id);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(1.5, 1.5, 1.5);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Count", count());
        tag.putBoolean("Shelled", shelled());
        tag.putBoolean("Lighting", lighting);
        if (room != null) tag.putLong("Room", room.asLong());
        tag.putBoolean("Wings", wingsOpen());
        tag.putInt("Named", named);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Count")) entityData.set(COUNT, tag.getInt("Count"));
        if (tag.contains("Shelled")) entityData.set(SHELLED, tag.getBoolean("Shelled"));
        lighting = tag.getBoolean("Lighting");
        room = tag.contains("Room") ? BlockPos.of(tag.getLong("Room")) : null;
        entityData.set(WINGS, tag.getBoolean("Wings"));
        named = tag.getInt("Named");
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        ArchonRig.register(this, controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
