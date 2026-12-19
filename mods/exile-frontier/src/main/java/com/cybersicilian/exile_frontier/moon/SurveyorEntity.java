package com.cybersicilian.exile_frontier.moon;

import com.cybersicilian.exile_frontier.boss.selenarch.StarwatchDish;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The Surveyor (#1164; docs/progression/terraria/bosses.md, thin spot 2): the Starwatch's old survey craft, an Act 9
 * miniboss of the Moon's highlands, still mapping where stars fall. <b>Verb: run it down before it reports.</b>
 * <ul>
 *   <li><b>Survey.</b> It drifts high over the ground round where it came up. It comes up only within reach of a
 *   Starwatch observatory ({@link StarwatchDish}) and is gone where none stands.</li>
 *   <li><b>Run.</b> When it sees a player (or is struck) it chirps and flies for the observatory's dish, faster than a
 *   runner: shoot it down, outfly it with wings or jets, or get to the dish first.</li>
 *   <li><b>Send.</b> Once {@link SurveyorLink a live transmitter reaches the live dish} it holds still and sends for
 *   {@link #SEND_TICKS} ticks, chiming higher each second and sparking along the line. Any answer that breaks the
 *   link (a kill, its mast cut, the gimbal mined, a redstone jam, a block in the line) stops it; it tries again
 *   while it can.</li>
 *   <li><b>Report.</b> If it finishes, nobody dies: the dish booms and the observatory wakes
 *   ({@link StarwatchDish#WOKEN}), and Legends' Starwatch muster comes for the group's Moon base. It then goes back
 *   to its survey for a while.</li>
 *   <li><b>The mast.</b> Blows that land on its upper part (aimed high, or arrows that strike there) go to the mast
 *   as well as the body; after {@link #MAST_SHARE} of its health has landed there the mast snaps, it falls, and it
 *   can only crawl away from you. It never reports again.</li>
 * </ul>
 * Its mast and lamp follow the synced chase state. No XP (README rule: no XP).
 */
public class SurveyorEntity extends Monster implements GeoEntity {
    public enum Mode { SURVEY, RUN, SEND, DOWNED }

    /** How long a report takes to send, in ticks: the fair window at the dish. */
    public static final int SEND_TICKS = 100;
    /** Share of its health that, landed on the mast, cuts it. */
    public static final float MAST_SHARE = 0.2F;
    /** The mast is the part above this share of its height. */
    static final float MAST_LINE = 0.55F;
    /** How far it sees a player, how far it looks for an observatory (chunks), and how far apart two may come up. */
    static final double SIGHT = 40.0, LONE = 192.0;
    static final int SEARCH_CHUNKS = 10;
    static final double SURVEY_SPEED = 0.12, RUN_SPEED = 0.4, CRAWL = 0.05;
    /** Its survey height over the ground, how far it wanders from home, its perch over the dish, and its circle there. */
    static final double ALOFT = 9.0, WANDER = 24.0, PERCH = 6.0, CIRCLE = 5.0, CLEARANCE = 2.5;
    /** After a report, or giving up on a broken dish, it ignores players this long. */
    static final int REST = 2400;

    private static final EntityDataAccessor<Boolean> MAST = SynchedEntityData.defineId(SurveyorEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> SENDING = SynchedEntityData.defineId(SurveyorEntity.class, EntityDataSerializers.BOOLEAN);

    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "hover", 0,
                state -> state.setAndContinue(RawAnimation.begin().thenLoop("animation.surveyor.hover"))));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animationCache;
    }

    private Mode mode = Mode.SURVEY;
    private @Nullable BlockPos tether, dish, home;
    private boolean searched, natural;
    private int rest, sent, circle, reports;
    private float mastTaken;
    private @Nullable Vec3 wander;

    public SurveyorEntity(EntityType<? extends SurveyorEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
        xpReward = 0;
    }

    /** A miniboss on an Act 9 band: tough enough for a chase, no blow of its own. */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 80.0)
                .add(Attributes.ARMOR, 4.0)
                .add(Attributes.FLYING_SPEED, 0.6)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FOLLOW_RANGE, 48.0);
    }

    /** Natural spawns only, in any light, alone, and only where an observatory is near enough to report to. */
    public static boolean canSpawn(EntityType<SurveyorEntity> type, ServerLevelAccessor level, MobSpawnType why, BlockPos pos,
                                   RandomSource random) {
        if (why != MobSpawnType.NATURAL || !(level instanceof ServerLevel server)) return false;
        if (!Monster.checkAnyLightMonsterSpawnRules(type, level, why, pos, random)) return false;
        if (!server.getEntitiesOfClass(SurveyorEntity.class, new AABB(pos).inflate(LONE)).isEmpty()) return false;
        return StarwatchDish.tetherNear(server, pos, SEARCH_CHUNKS).isPresent();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(MAST, true);
        builder.define(SENDING, false);
    }

    /** Whether its mast stands (drawn, and able to send). */
    public boolean mastUp() {
        return entityData.get(MAST);
    }

    /** Whether it is sending a report now (its lamp lit). */
    public boolean sending() {
        return entityData.get(SENDING);
    }

    Mode mode() {
        return mode;
    }

    boolean reported() {
        return reports > 0;
    }

    /** GameTests: binds it to a dish without the structure search. */
    void post(BlockPos tether, @Nullable BlockPos dish) {
        this.tether = tether.immutable();
        this.dish = dish == null ? null : dish.immutable();
        searched = true;
    }

    /** It has seen someone: the chirp, and the run for the dish. */
    void spot() {
        if (mode != Mode.SURVEY || !mastUp() || tether == null) return;
        mode = Mode.RUN;
        playSound(SoundEvents.NOTE_BLOCK_BIT.value(), 3.0F, 1.8F);
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType why,
                                        @Nullable SpawnGroupData data) {
        natural = why == MobSpawnType.NATURAL;
        home = blockPosition();
        return super.finalizeSpawn(level, difficulty, why, data);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level)) return;
        if (mode == Mode.DOWNED) {
            crawl(level);
            return;
        }
        if (!searched) {
            searched = true;
            if (tether == null) tether = StarwatchDish.tetherNear(level, blockPosition(), SEARCH_CHUNKS).orElse(null);
            if (tether == null && natural) {
                discard(); // no observatory to report to: it was never here
                return;
            }
        }
        if (home == null) home = blockPosition();
        if (rest > 0) rest--;
        switch (mode) {
            case SURVEY -> survey(level);
            case RUN -> run(level);
            case SEND -> send(level);
            default -> {
            }
        }
    }

    private void survey(ServerLevel level) {
        if (rest == 0 && tickCount % 10 == 0 && spotted(level) != null) {
            spot();
            return;
        }
        if (wander == null || tickCount % 200 == 0 || position().distanceToSqr(wander) < 4.0) {
            BlockPos h = home == null ? blockPosition() : home;
            double a = random.nextDouble() * Math.PI * 2.0, r = random.nextDouble() * WANDER;
            int x = h.getX() + (int) (Math.cos(a) * r), z = h.getZ() + (int) (Math.sin(a) * r);
            wander = level.isLoaded(new BlockPos(x, h.getY(), z))
                    ? new Vec3(x + 0.5, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) + ALOFT, z + 0.5)
                    : Vec3.atCenterOf(h).add(0.0, ALOFT, 0.0);
        }
        fly(level, wander, SURVEY_SPEED);
    }

    private void run(ServerLevel level) {
        if (dish == null && tether != null && level.isLoaded(tether) && flat(Vec3.atCenterOf(tether)) < SurveyorLink.RANGE) {
            dish = StarwatchDish.dishAt(level, tether);
            if (dish == null) { // the gimbal is gone: nowhere to report to
                giveUp();
                return;
            }
        }
        Vec3 perch = perch();
        if (perch == null) {
            giveUp();
            return;
        }
        SurveyorLink.Link link = SurveyorLink.test(level, mastTip(), mastUp(), dish);
        if (link == SurveyorLink.Link.REACHES) {
            mode = Mode.SEND;
            sent = 0;
            entityData.set(SENDING, true);
            hold();
            return;
        }
        if (link == SurveyorLink.Link.BROKEN) {
            giveUp();
            return;
        }
        Vec3 goal = perch;
        if (position().distanceToSqr(perch) < 9.0) { // at its perch and still cut off (jammed or blocked): it circles for a line
            circle++;
            double a = circle * 0.05;
            goal = perch.add(Math.cos(a) * CIRCLE, 0.0, Math.sin(a) * CIRCLE);
        }
        fly(level, goal, RUN_SPEED);
    }

    private void send(ServerLevel level) {
        hold();
        SurveyorLink.Link link = SurveyorLink.test(level, mastTip(), mastUp(), dish);
        if (link != SurveyorLink.Link.REACHES) {
            entityData.set(SENDING, false);
            if (link == SurveyorLink.Link.BROKEN) giveUp();
            else mode = Mode.RUN;
            return;
        }
        sent++;
        if (dish != null && sent % 4 == 0) beam(level, dish);
        if (sent % 20 == 0) playSound(SoundEvents.NOTE_BLOCK_CHIME.value(), 3.0F, 0.6F + sent / (float) SEND_TICKS);
        if (sent >= SEND_TICKS) report(level);
    }

    /** The report lands: the dish booms, the observatory wakes. */
    private void report(ServerLevel level) {
        FoundryData.get(level.getServer()).setFlag(StarwatchDish.WOKEN);
        reports++;
        if (dish != null) {
            level.playSound(null, dish, SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 8.0F, 0.5F);
            level.sendParticles(ParticleTypes.END_ROD, dish.getX() + 0.5, dish.getY() + 4.0, dish.getZ() + 0.5, 40, 0.3, 4.0, 0.3, 0.05);
        }
        entityData.set(SENDING, false);
        mode = Mode.SURVEY;
        rest = REST;
    }

    private void giveUp() {
        entityData.set(SENDING, false);
        mode = Mode.SURVEY;
        rest = REST;
    }

    /** Sparks along the line from its mast to the dish: the report going out. */
    private void beam(ServerLevel level, BlockPos to) {
        Vec3 from = mastTip(), end = Vec3.atCenterOf(to);
        for (int i = 1; i < 8; i++) {
            Vec3 p = from.lerp(end, i / 8.0);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 1, 0.05, 0.05, 0.05, 0.0);
        }
    }

    /** The point over the dish it makes for: over the gimbal once known, else over the tether at the crown's height. */
    private @Nullable Vec3 perch() {
        if (dish != null) return Vec3.atCenterOf(dish).add(0.0, PERCH, 0.0);
        if (tether != null) return Vec3.atCenterOf(tether).add(0.0, StarwatchDish.CROWN + PERCH, 0.0);
        return null;
    }

    /** The tip of its mast, where the report leaves from. */
    Vec3 mastTip() {
        return position().add(0.0, getBbHeight() + 0.4, 0.0);
    }

    private double flat(Vec3 to) {
        double dx = to.x - getX(), dz = to.z - getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    private @Nullable Player spotted(ServerLevel level) {
        for (Player p : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(SIGHT))) {
            if (p.isCreative() || p.isSpectator() || p.isInvisible()) continue;
            if (distanceToSqr(p) <= SIGHT * SIGHT && hasLineOfSight(p)) return p;
        }
        return null;
    }

    /** Steers toward {@code goal} at {@code speed}, climbing clear of the ground and over what it bumps. */
    private void fly(ServerLevel level, Vec3 goal, double speed) {
        Vec3 to = goal.subtract(position());
        double length = to.length();
        Vec3 step = length < 1.0E-3 ? Vec3.ZERO : to.scale(Math.min(speed, length) / length);
        double ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING, getBlockX(), getBlockZ());
        if (getY() < ground + CLEARANCE || horizontalCollision) step = new Vec3(step.x, Math.max(step.y, speed), step.z);
        setDeltaMovement(getDeltaMovement().scale(0.5).add(step.scale(0.5)));
        face(goal);
    }

    private void hold() {
        setDeltaMovement(getDeltaMovement().scale(0.5));
    }

    /** Downed: on the ground, it drags itself away from the nearest player. */
    private void crawl(ServerLevel level) {
        Player near = level.getNearestPlayer(this, 12.0);
        if (near == null || !onGround()) return;
        Vec3 away = new Vec3(getX() - near.getX(), 0.0, getZ() - near.getZ());
        if (away.lengthSqr() < 1.0E-4) return;
        Vec3 v = away.normalize().scale(CRAWL);
        setDeltaMovement(v.x, getDeltaMovement().y, v.z);
        face(position().add(away));
    }

    private void face(Vec3 at) {
        double dx = at.x - getX(), dz = at.z - getZ();
        if (dx * dx + dz * dz < 1.0E-4) return;
        float yaw = (float) (Math.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean took = super.hurt(source, amount);
        if (!took || level().isClientSide || !isAlive()) return took;
        if (source.getEntity() instanceof Player) spot();
        if (mastUp() && onMast(source)) {
            mastTaken += amount;
            if (mastTaken >= getMaxHealth() * MAST_SHARE) cutMast();
        }
        return took;
    }

    /** Whether a blow landed on the mast: where the attacker's line (its look, or a shot's flight) meets its upper part. */
    private boolean onMast(DamageSource source) {
        Entity by = source.getEntity(), direct = source.getDirectEntity();
        Vec3 from, to, fallback = null;
        if (direct != null && direct != by) {
            from = direct.position();
            to = from.add(direct.getDeltaMovement().scale(3.0));
            fallback = direct.position();
        } else if (by instanceof LivingEntity l) {
            from = l.getEyePosition();
            to = from.add(l.getViewVector(1.0F).scale(8.0));
        } else {
            return false;
        }
        Vec3 at = getBoundingBox().inflate(0.3).clip(from, to).orElse(fallback);
        return at != null && at.y >= getY() + getBbHeight() * MAST_LINE;
    }

    /** The mast snaps: it falls and can no longer send. */
    private void cutMast() {
        entityData.set(MAST, false);
        entityData.set(SENDING, false);
        mode = Mode.DOWNED;
        setNoGravity(false);
        playSound(SoundEvents.CHAIN_BREAK, 2.0F, 0.6F);
        if (level() instanceof ServerLevel level) {
            Vec3 tip = mastTip();
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.LIGHTNING_ROD.defaultBlockState()),
                    tip.x, tip.y, tip.z, 30, 0.2, 0.3, 0.2, 0.1);
        }
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return mode == Mode.SURVEY && super.removeWhenFarAway(distance);
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.COPPER_HIT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.COPPER_BREAK;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("SurveyorMode", (mode == Mode.SEND ? Mode.RUN : mode).name());
        if (tether != null) tag.putLong("SurveyorTether", tether.asLong());
        if (dish != null) tag.putLong("SurveyorDish", dish.asLong());
        if (home != null) tag.putLong("SurveyorHome", home.asLong());
        tag.putBoolean("SurveyorSearched", searched);
        tag.putBoolean("SurveyorNatural", natural);
        tag.putInt("SurveyorRest", rest);
        tag.putInt("SurveyorReports", reports);
        tag.putFloat("SurveyorMastTaken", mastTaken);
        tag.putBoolean("SurveyorMast", mastUp());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        try {
            mode = Mode.valueOf(tag.getString("SurveyorMode"));
        } catch (IllegalArgumentException e) {
            mode = Mode.SURVEY;
        }
        tether = tag.contains("SurveyorTether") ? BlockPos.of(tag.getLong("SurveyorTether")) : null;
        dish = tag.contains("SurveyorDish") ? BlockPos.of(tag.getLong("SurveyorDish")) : null;
        home = tag.contains("SurveyorHome") ? BlockPos.of(tag.getLong("SurveyorHome")) : null;
        searched = tag.getBoolean("SurveyorSearched");
        natural = tag.getBoolean("SurveyorNatural");
        rest = tag.getInt("SurveyorRest");
        reports = tag.getInt("SurveyorReports");
        mastTaken = tag.getFloat("SurveyorMastTaken");
        entityData.set(MAST, !tag.contains("SurveyorMast") || tag.getBoolean("SurveyorMast"));
        if (!mastUp()) mode = Mode.DOWNED;
        setNoGravity(mode != Mode.DOWNED);
    }
}
