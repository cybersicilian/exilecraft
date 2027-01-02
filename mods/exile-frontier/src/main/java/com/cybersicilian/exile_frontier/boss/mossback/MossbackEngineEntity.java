package com.cybersicilian.exile_frontier.boss.mossback;

import com.cybersicilian.exile.rules.boss.Tempered;
import com.cybersicilian.exile_frontier.boss.BossArena;
import com.cybersicilian.exile_frontier.boss.BossDamage;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.Tempering;
import com.cybersicilian.exile_frontier.boss.mossback.MossbackRig.Act;
import com.cybersicilian.exile_frontier.boss.parts.BossPartEntity;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.PartedBoss;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import net.saksolm.monsterexpansion.entity.custom.MonsterPartEntity;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The Mossback Engine, the First Heresy (docs/bosses/05-mossback-engine.md): Act 3's boss, a woodlouse the size of a
 * cart cased in brass by the order, still keeping the copper terraces clear. Its verb is the group's: <b>lead its
 * burrow</b> ({@link MossbackBurrow}), so it ploughs the cogvines ({@link MossbackVines}) out by the root and breaks
 * itself on a pier's footing, flipped with its heart to the sky.
 *
 * <p>Phases: Moss-backed (to {@link #BURN_OFF}), the Burn-off, Burned clean; Dissonant adds "Thrown gear" at
 * {@link #THROWN_GEAR}, with its Gyre ({@link MossbackGyre}) and two rolling plates ({@link MossbackPlate}, #3100). Attacks in
 * {@link MossbackAttacks}; rig, parts and clips in {@link MossbackRig}. Its legs are limbs ({@link MossbackRig#LIMBS}):
 * each one lost slows it and lists it, and with three gone it lies on its belly, where it neither stamps nor slams and
 * burrows the more. Its finisher is Rolled ({@link MossbackFinisher}).
 *
 * <p>Its home is the Mossback shrine (#2578): the heart plinth ({@link MossbackPlinthBlockEntity}) wakes it out of its
 * mound and is the arena's centre, and a reset puts it back to sleep in the mound ({@link #fromShrine}). A spawn egg
 * still wakes one anywhere, the arena's centre where it woke and its piers any column of shrine stone
 * ({@link MossbackBurrow#FOOTINGS}); that one resets where it stands.
 *
 * <p>It is the first boss to return (#3380, {@link Tempering}): once the Seal is broken, a world that has beaten it
 * finds it <b>Starborn</b> at its shrine ({@link #temper}). It is the same fight at the Seal's level with one move
 * more, the Lodestar ({@link MossbackLodestar}), and every part broken off it drops a Starborn Plate, once a part.
 */
public class MossbackEngineEntity extends PartedBoss implements GeoEntity {
    public static final String FLAG = "boss/mossback_engine";
    /** Set when the world first beats its Starborn form (#3380). */
    public static final String STARBORN_FLAG = FLAG + "/starborn";
    /** Its own act (README § Boss ladder): where its level stands before it returns. */
    static final int HOME_ACT = 3;
    static final float BURN_OFF = 0.5F, THROWN_GEAR = 0.25F;
    /** The wall's radius (its lane stops there), its leash, how far players count, and the Hollow seal. */
    static final double WALL = 19.0, LEASH = 28.0, PRESENT = 30.0, SEAL = 21.0;
    static final int RESET = 200;
    static final float WALK = 0.24F, WALK_HOT = 0.3F;
    private static final float TURN = 5.0F;
    private static final double CLOSE = 3.0;

    /** What its body is doing, for the client's pose (the plan's {@code STANCE}). */
    public enum Stance { DORMANT, WALK, DIGGING, LOCKED, TUNNELLING, FLIPPED, DOCKING, GYRE }

    private static final EntityDataAccessor<Byte> STANCE =
            SynchedEntityData.defineId(MossbackEngineEntity.class, EntityDataSerializers.BYTE);
    /** Returned Starborn (#3380): synced, so its name reads so on every client. */
    private static final EntityDataAccessor<Boolean> TEMPERED =
            SynchedEntityData.defineId(MossbackEngineEntity.class, EntityDataSerializers.BOOLEAN);

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private final BossArena arena = new BossArena(LEASH);
    private final MossbackVines vines = new MossbackVines(this);
    private final MossbackBurrow burrow = new MossbackBurrow(this);
    private final MossbackAttacks attacks = new MossbackAttacks(this);
    private final MossbackGuard guard = new MossbackGuard(this);
    private int empty;
    /** The tick its last wound-up blow lands by: a flinch waits for it. */
    private int blowUntil;
    /** Damage its soft body has taken through this hold of its finisher ({@link MossbackFinisher#UNDERSIDE}). */
    private float struckUnder;
    /** The heart plinth that woke it, or null for one a spawn egg made. */
    private @Nullable BlockPos plinth;
    /** The parts that have dropped their Starborn Plate: a leg that regrows and breaks again pays nothing. */
    private final Set<String> platesPaid = new HashSet<>();

    public MossbackEngineEntity(EntityType<? extends MossbackEngineEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.NOTCHED_10, SEAL);
    }

    /**
     * Act 3's boss, between the Matriarch (1150) and the Keeper (1650), solo base (README § Boss health); the plan's
     * 222 predates the yardstick. Its attack damage is the burrow's blow, 40% of an on-band player at level 24.
     */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 2300.0)
                .add(Attributes.ARMOR, 6.0) // 8 until 2026-12-16 (Ian's Q5: fight time on plain gear climbed act on act)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, WALK)
                .add(Attributes.STEP_HEIGHT, 1.0)
                .add(Attributes.ATTACK_DAMAGE, 9.0);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return MossbackRig.PARTS;
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STANCE, (byte) Stance.DORMANT.ordinal());
        builder.define(TEMPERED, false);
    }

    // ---- returned Starborn (#3380) ----

    /** Whether this is the Starborn form: the Engine come back after the Seal, with its Lodestar. */
    public boolean tempered() {
        return entityData.get(TEMPERED);
    }

    @Override
    public Tempered.Form form() {
        return tempered() ? Tempered.Form.STARBORN : Tempered.Form.BASE;
    }

    /**
     * Makes this Engine the Starborn form, before it wakes: its level moves up to the Seal's band
     * ({@link Tempering#raise}), its name and bar say so, and from here it has the Lodestar and its broken parts drop
     * Starborn Plates. The heart plinth calls it once the Seal is broken and the world has beaten the Engine;
     * {@code /exile boss mossback_engine_starborn} calls it for a trial.
     */
    public void temper() {
        if (tempered()) return;
        entityData.set(TEMPERED, true);
        Tempering.raise(this, HOME_ACT);
        bossEvent.setName(Resonance.barName(this));
    }

    @Override
    protected Component getTypeName() {
        return tempered() ? Component.translatable("entity.exile_frontier.mossback_engine.starborn") : super.getTypeName();
    }

    // ---- what its parts ask ----

    MossbackVines vines() {
        return vines;
    }

    MossbackBurrow burrow() {
        return burrow;
    }

    MossbackAttacks attacks() {
        return attacks;
    }

    MossbackGuard guard() {
        return guard;
    }

    /** Woken at a shrine's plinth (the arena rules hold), not by a spawn egg. */
    boolean shrine() {
        return plinth != null;
    }

    public Stance stance() {
        return Stance.values()[Mth.clamp(entityData.get(STANCE), 0, Stance.values().length - 1)];
    }

    /** Burned clean: the moss is gone and the seams glow (phase 2 on, once the dock is over). */
    public boolean burned() {
        return phase() >= 2 && stance() != Stance.DOCKING;
    }

    public void setCentre(BlockPos centre) {
        arena.setCentre(centre);
    }

    Vec3 centre() {
        BlockPos c = arena.centre();
        return c.equals(BlockPos.ZERO) ? position() : Vec3.atBottomCenterOf(c);
    }

    boolean nearCentre(Vec3 at, double radius) {
        Vec3 c = centre();
        return Math.hypot(at.x - c.x, at.z - c.z) <= radius;
    }

    boolean busy() {
        return windingUp() || burrow.running() || attacks.docking() || attacks.gyre().running();
    }

    /** Woken by the heart plinth at {@code at}: the plinth is the arena's centre, and a reset puts it back to sleep. */
    void fromShrine(BlockPos at) {
        plinth = at.immutable();
        arena.setCentre(plinth);
    }

    boolean hollow() {
        return level() instanceof ServerLevel s && Resonance.hollow(s.getServer());
    }

    void face(Vec3 at) {
        double dx = at.x - getX(), dz = at.z - getZ();
        if (dx * dx + dz * dz < 1.0E-4) return;
        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    void windUp(int ticks, @Nullable GroundTell mark, Runnable land) {
        blowUntil = Math.max(blowUntil, tickCount + ticks);
        windup(ticks, mark, land);
    }

    void windUp(int ticks, Runnable land) {
        blowUntil = Math.max(blowUntil, tickCount + ticks);
        windup(ticks, land);
    }

    /** On its belly: three legs or more are stumps ({@link MossbackRig#grounded}). */
    boolean grounded() {
        return MossbackRig.grounded(parts());
    }

    void act(Act act) {
        level().broadcastEntityEvent(this, act.event);
        parts().play(act.clip);
    }

    List<Player> players(double radius) {
        return level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(radius, 8.0, radius),
                p -> p.isAlive() && !p.isSpectator() && !p.isCreative());
    }

    boolean solo() {
        return players(PRESENT).size() <= 1;
    }

    /** A blow on {@code victim}: its share of the burrow's damage, and a throw along {@code away}. True when it landed. */
    boolean strike(LivingEntity victim, float weight, Vec3 away, double strength) {
        return strike(victim, "mossback_engine", weight, away, strength);
    }

    /** As {@link #strike(LivingEntity, float, Vec3, double)}, as the named blow {@code blow} (its damage type, #1483). */
    boolean strike(LivingEntity victim, String blow, float weight, Vec3 away, double strength) {
        if (!victim.hurt(BossDamage.blow(this, blow), (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * weight)) return false;
        Vec3 flat = new Vec3(away.x, 0.0, away.z);
        if (strength > 0.0 && flat.lengthSqr() > 1.0E-4) {
            victim.knockback(strength, -flat.x, -flat.z);
            victim.hurtMarked = true;
        }
        return true;
    }

    /** GameTests: wakes it with no one near (its wake waits for players), so its burrow can be run by hand. */
    void wakeForTest() {
        setStance(Stance.WALK);
    }

    /** GameTests: Dissonant's phase 3 without the fight before it. */
    void thrownGearForTest() {
        setPhase(3);
    }

    // ---- its fight ----

    /** Under the floor nothing reaches it; only its whistles show. */
    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return burrow.buried() || attacks.gyre().buried() || super.isInvulnerableTo(source);
    }

    /** No Rolled while it is under the floor, on its back, docked, in its Gyre or still waking. */
    @Override
    protected boolean canFinish() {
        return stance() == Stance.WALK && !burrow.running() && !attacks.docking() && !attacks.gyre().running()
                && !revealing() && super.canFinish();
    }

    /**
     * While it holds someone rolled up, blows on its soft body count toward springing it open
     * ({@link MossbackFinisher#UNDERSIDE}): the held player's all do (they are inside the curl), anyone else's that
     * meet its flesh or its heart.
     */
    @Override
    public boolean hurtPart(MonsterPartEntity<?> part, DamageSource source, float amount) {
        ServerPlayer held = finisher().held();
        if (held == null || !com.cybersicilian.exile_frontier.boss.BossFinisher.pinned(held)) {
            struckUnder = 0.0F;
            return super.hurtPart(part, source, amount);
        }
        float before = getHealth();
        boolean hit = super.hurtPart(part, source, amount);
        boolean under = source.getEntity() == held
                || part instanceof BossPartEntity<?> box && MossbackRig.soft(box.bone());
        if (hit && under) {
            struckUnder += Math.max(0.0F, before - getHealth());
            if (struckUnder >= getMaxHealth() * MossbackFinisher.UNDERSIDE) {
                struckUnder = 0.0F;
                finisher().free();
            }
        }
        return hit;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level)) return;
        if (arena.centre().equals(BlockPos.ZERO)) arena.setCentre(blockPosition()); // where it woke
        if (stance() == Stance.DORMANT) {
            if (!players(PRESENT).isEmpty()) reveal();
            if (!revealing() && tickCount > 5 && !players(PRESENT).isEmpty()) setStance(Stance.WALK);
            if (revealing() || stance() == Stance.DORMANT) return;
        }
        if (revealing()) return;
        // Starborn: motes of starlight lift off its seams, so the form reads before its first Lodestar.
        if (tempered() && tickCount % 10 == 0) {
            level.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 1.6, getZ(), 2, 1.2, 0.5, 1.2, 0.01);
        }
        vines.tick(level);
        burrow.tick(level);
        attacks.gyre().tick(level);
        guard.tick(level);
        if (resetIfEmpty(level)) return;
        if (!busy()) phases(level);
        attacks.tick(level);
        setStance(stanceNow());
        if (busy()) return;
        if (arena.pullHome(this)) return;
        LivingEntity target = getTarget();
        if (target != null && target.isAlive()) approach(target);
    }

    private Stance stanceNow() {
        if (attacks.docking()) return Stance.DOCKING;
        Stance g = attacks.gyre().stance();
        if (g != null) return g;
        Stance s = burrow.stance();
        return s != null ? s : Stance.WALK;
    }

    private void setStance(Stance stance) {
        entityData.set(STANCE, (byte) stance.ordinal());
    }

    private void approach(LivingEntity target) {
        float want = (float) (Mth.atan2(target.getZ() - getZ(), target.getX() - getX()) * Mth.RAD_TO_DEG) - 90.0F;
        float yaw = Mth.approachDegrees(getYRot(), want, TURN);
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
        if (distanceTo(target) <= CLOSE) getNavigation().stop();
        else if (tickCount % 10 == 0) getNavigation().moveTo(target, 1.0);
    }

    private void phases(ServerLevel level) {
        float share = getHealth() / getMaxHealth();
        if (phase() < 2 && share <= BURN_OFF) setPhase(2);
        else if (phase() < 3 && share <= THROWN_GEAR && (Resonance.dissonant(level.getServer()) || com.cybersicilian.exile_frontier.boss.Recurrence.evolved(this))) setPhase(3);
    }

    @Override
    protected void phaseBeat(int from, int to) {
        if (!(level() instanceof ServerLevel level)) return;
        BossImpact.shake(level, position(), 40.0, 0.6F, 20);
        if (to == 2) {
            attacks.burnOff(level);
            var speed = getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null) speed.setBaseValue(WALK_HOT);
        }
        if (to == 3) shedPlates(level);
    }

    /**
     * "Thrown gear" begins (Dissonant): a 20-tick lift with a shriek of metal, and plates 1 and 5 come off as rolling
     * plates ({@link MossbackPlate}), one off each flank.
     */
    private void shedPlates(ServerLevel level) {
        act(Act.SHED_PLATES);
        MossbackRig.sound(level, position(), "brake", 3.0F, 1.6F);
        windup(20, () -> {
            Vec3 side = Vec3.directionFromRotation(0.0F, getYRot() + 90.0F).scale(3.0);
            for (Vec3 at : new Vec3[]{position().add(side), position().subtract(side)}) MossbackPlate.shed(level, this, at);
        });
    }

    private boolean resetIfEmpty(ServerLevel level) {
        // A blow under way finishes first: the count runs only while it stands idle with nobody near.
        if (!players(PRESENT).isEmpty()) empty = 0;
        else if (!busy()) empty++;
        if (empty < RESET) return false;
        empty = 0;
        burrow.stop();
        attacks.gyre().stop();
        attacks.lodestar().stop();
        burrow.restore(level);
        vines.clear(level);
        guard.end(level);
        director().clear();
        if (plinth != null) {
            discard(); // back to sleep: the plinth heaps its mound again and the crank wakes it anew
            return true;
        }
        setHealth(getMaxHealth());
        MossbackRig.LIMBS.regrow(this, parts());
        Vec3 c = centre();
        setPos(c.x, c.y, c.z);
        setStance(Stance.DORMANT);
        return true;
    }

    @Override
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {
        if (level() instanceof ServerLevel level) {
            level.sendParticles(MossbackRig.fx(MossbackRig.P_CHIPS), at.x, at.y, at.z, 24, 0.5, 0.5, 0.5, 0.1);
            Tempering.partBroke(this, platesPaid, zone, at); // Starborn: the part's plate, once (#3380)
            reel(10);
            // A leg off while it stands and no blow is winding: it flinches off the stump.
            if (MossbackRig.LIMBS.loss(zone) != null && stance() == Stance.WALK && tickCount >= blowUntil
                    && !finisher().busy()) {
                act(Act.STAGGER);
            }
        }
    }

    /** The wake: the mossy mound raises its whistles, heaves out of the ground and unrolls. */
    @Override
    protected void onReveal(int ticks) {
        act(Act.SUMMON);
        if (level() instanceof ServerLevel level) MossbackRig.sound(level, position(), "wake", 3.0F, 0.6F);
        if (ticks < MossbackRig.SUMMON_TICKS) windup(MossbackRig.SUMMON_TICKS, null, () -> {});
    }

    @Override
    public boolean playSummon() {
        handleEntityEvent(Act.SUMMON.event);
        return true;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        burrow.stop();
        attacks.gyre().stop();
        attacks.lodestar().stop();
        if (level() instanceof ServerLevel server) {
            vines.clear(server);
            burrow.restore(server);
            guard.end(server);
            MossbackRig.sound(server, position(), "death", 3.0F, 0.6F);
            FoundryData.get(server.getServer()).setFlag(FLAG);
            if (tempered()) FoundryData.get(server.getServer()).setFlag(STARBORN_FLAG);
            Resonance.bossFell(server.getServer());
            server.getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("exile_frontier.boss.mossback_engine.defeated"), false);
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (level() instanceof ServerLevel server) {
            guard.open(server); // the arch walls come down when it is unloaded too, and go up again with it
            if (reason.shouldDestroy()) {
                vines.clear(server);
                burrow.restore(server);
                guard.end(server);
            }
        }
        super.remove(reason);
    }

    @Override
    protected int deathTicks() {
        return MossbackRig.DEATH_TICKS;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (!MossbackRig.play(this, id)) super.handleEntityEvent(id);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(4.0, 2.0, 4.0);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        arena.save(tag);
        vines.save(tag);
        attacks.save(tag);
        guard.save(tag);
        if (plinth != null) tag.putLong("Plinth", plinth.asLong());
        tag.putBoolean("Tempered", tempered());
        ListTag paid = new ListTag();
        for (String zone : platesPaid) paid.add(StringTag.valueOf(zone));
        tag.put("PlatesPaid", paid);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        arena.load(tag);
        vines.load(tag);
        attacks.load(tag);
        guard.load(tag);
        plinth = tag.contains("Plinth") ? BlockPos.of(tag.getLong("Plinth")) : null;
        entityData.set(TEMPERED, tag.getBoolean("Tempered"));
        platesPaid.clear();
        for (Tag zone : tag.getList("PlatesPaid", Tag.TAG_STRING)) platesPaid.add(zone.getAsString());
        setNoGravity(false); // a burrow is not saved: it surfaces on load
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        MossbackRig.register(this, controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    /** Its passives: its row of docs/bosses/wreck-and-passives.md (#2717). */
    @Override
    protected List<com.cybersicilian.exile_frontier.boss.passive.Passive> passiveList() {
        return com.cybersicilian.exile_frontier.boss.passive.PassiveRows.mossbackEngine(this, this::burned);
    }
}
