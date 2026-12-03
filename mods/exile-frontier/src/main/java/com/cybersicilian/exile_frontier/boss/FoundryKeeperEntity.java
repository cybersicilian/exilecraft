package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile.rules.boss.ThermalShock;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.parts.BossPartEntity;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.PartedBoss;
import com.cybersicilian.exile_frontier.boss.parts.WorldClockController;
import com.cybersicilian.exile_frontier.foundry.BoundCaptives;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The Foundry Keeper, the Sunken Foundry's warden: a hulking cast-iron caretaker the Archivist is bound to.
 *
 * <p>Phase one: it walks you down and slams its tongs on the floor ahead of it (the ring they will land on burns
 * for the 0.8 s they take to come down), and every few seconds it tips its crucible and pours a line of molten metal
 * across the floor toward you. The line glows for a second first, so you step off it. Phase two (half health): it
 * stamps, then dips its left tongs in the crucible for a copy of whatever you hold and throws it, straight at where
 * you stand as it lets go. It won't leave its hall; drag it more than 30 blocks and it walks back and cools, healing
 * a little. Its death sets
 * {@code boss/foundry_keeper}, which frees the Archivist and the Mechanist and unseals the Descent.
 *
 * <p>Its lever is thermal shock ({@link ThermalShock}, #1130): heat climbs as it works and pours, and at white heat
 * it takes half damage and pours faster. <b>It is quenched when water, or anything cold, reaches it while it glows
 * white</b> ({@link ColdContact}): a bucket, a sluice, a Create pipe, a water or frost spell, ice, a snowball. Then it
 * staggers and goes brittle. Left white-hot it plants and blows out. Cold below the glow only steams it.
 *
 * <p>In a Dissonant world ({@link Resonance}) a third phase starts at a quarter health: every pour is a cross,
 * the line toward you and a second line across it where you stand. In a Hollow world it also learns: stand
 * still and it pours a pool under you, keep away and it leaps at you.
 *
 * <p>Its look is a GeckoLib model ({@code geo/entity/foundry_keeper.geo.json}, {@code FoundryKeeperGeoModel}, built by
 * {@code tools/textures/boss_drafts/foundry_keeper_rig.py}) driven from here so every client sees a move on the same
 * tick: each attack and heat turn is an entity event (the {@code *_CUE} ids) that triggers its clip on the "action"
 * controller ({@link #CLIPS}), and the server plays the same clip on its part hitboxes ({@link BossParts#play}). Every
 * blow lands on its clip's impact frame. {@link #HEAT} lights the lamps on its belt and its molten glow. Its reveal
 * plays the summon clip on B06's beat (docs/score-and-scenes.md).
 */
public class FoundryKeeperEntity extends PartedBoss implements GeoEntity {
    public static final String FLAG = "boss/foundry_keeper";
    private static final double LEASH = 30.0;
    private static final int POUR_PERIOD = 110;
    /** Ticks from the pour's cue to the metal landing: its clip tips the crucible full over at 1.2 s. */
    private static final int POUR_TELEGRAPH = 24;
    private static final int POUR_LENGTH = 14;
    private static final int WHITE_HOT_POUR_PERIOD = 70;
    private static final double BLOWOUT_RADIUS = 6.0;
    /** Ticks between cast copies in phase two. */
    private static final int THROW_PERIOD = 60;
    /**
     * Ticks from a blow's cue to its landing, each its clip's impact frame (tools/textures/boss_drafts/
     * foundry_keeper_rig.py): the tongs come down at 0.8 s, the cast leaves the left tongs at 1.0 s.
     */
    static final int SLAM_IMPACT = 16;
    static final int THROW_RELEASE = 20;
    /** The slam's ring: this far ahead of the Keeper, this wide, both tongs' jaws inside it (the clip's mark). */
    private static final double SLAM_REACH = 2.5;
    private static final double SLAM_RADIUS = 1.6;
    public static final byte SLAM_CUE = 70;
    public static final byte POUR_CUE = 71;
    public static final byte THROW_CUE = 72;
    public static final byte QUENCH_CUE = 73;
    public static final byte BLOWOUT_CUE = 74;
    public static final byte STAMP_CUE = 75;
    public static final byte SUMMON_CUE = 76;
    /** Each cue's clip ({@code animation.foundry_keeper.<clip>}), by cue id less {@link #SLAM_CUE}. */
    private static final String[] CLIPS = {"tong_slam", "pour", "cast_throw", "quenched", "blowout", "stamp", "summon"};
    /** The summon clip's length in ticks (16 beats of B06 at 140 bpm); a shorter reveal plays the stamp. */
    private static final int SUMMON_TICKS = 137;
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.foundry_keeper.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.foundry_keeper.walk");
    /** The heat meter, synced for the belt's lamps and the molten glow (FoundryKeeperGeoModel). */
    private static final EntityDataAccessor<Integer> HEAT =
            SynchedEntityData.defineId(FoundryKeeperEntity.class, EntityDataSerializers.INT);

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private final BossArena arena = new BossArena(LEASH);
    private final ThermalShock heat = new ThermalShock();
    private int pourTimer;
    private final List<Vec3> pourLine = new ArrayList<>();
    private int castTimer;
    /** Hollow: where the target stood a few seconds ago, and how long it has been far away. */
    private Vec3 lastSeenAt = Vec3.ZERO;
    private int farTicks;

    public FoundryKeeperEntity(EntityType<? extends FoundryKeeperEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10, 32.0);
    }

    // Parts (BossParts): Monster Expansion's part hitboxes on the model's bones (Ian, 2026-12-03; #890).
    /**
     * Its body as hitboxes: the grate face a weak spot; the crucible behind its barred door, which takes 0.7 of a blow
     * until the door is beaten off and then 1.5, the molten bowl open to the blade; the left tongs, which break away
     * and end the cast throws, since that hand dips and throws them.
     */
    private static final BossParts.Spec PARTS = new BossParts.Spec(
            ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "foundry_keeper"), 1.0F,
            List.of(BossParts.Hitbox.of("head"), BossParts.Hitbox.of("crucible", "door_grate"),
                    BossParts.Hitbox.of("left_tongs")),
            List.of(BossParts.Zone.weak("head", 1.25F),
                    BossParts.Zone.breaks("door_grate", 0.7F, 0.06F, 1.5F).chips(Blocks.IRON_BARS.defaultBlockState()),
                    BossParts.Zone.breaks("left_tongs", 1.0F, 0.05F, 0.0F)),
            Blocks.ANVIL.defaultBlockState(), SoundEvents.IRON_GOLEM_DAMAGE, SoundEvents.ANVIL_DESTROY);

    @Override
    protected BossParts.Spec partSpec() {
        return PARTS;
    }

    /** The open bowl spits molten iron; the tongs fall away in sparks; the grate face goes out in smoke. */
    @Override
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {
        if (!(level() instanceof ServerLevel level)) return;
        switch (zone) {
            case "door_grate" -> {
                level.sendParticles(ParticleTypes.LAVA, at.x, at.y, at.z, 14, 0.4, 0.3, 0.4, 0.0);
                level.playSound(null, at.x, at.y, at.z, SoundEvents.LAVA_POP, getSoundSource(), 2.0F, 0.6F);
            }
            case "left_tongs" -> level.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 12, 0.3, 0.3, 0.3, 0.02);
            default -> level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 10, 0.3, 0.3, 0.3, 0.02);
        }
    }
    // End of Parts.

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 900.0)
                .add(Attributes.ARMOR, 10.0)
                .add(Attributes.ATTACK_DAMAGE, 12.0)
                .add(Attributes.ATTACK_KNOCKBACK, 1.5)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.26)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.STEP_HEIGHT, 1.5);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    public void setArena(BlockPos center) {
        arena.setCentre(center);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(HEAT, 0);
    }

    /** The heat as the client sees it, 0 to {@link ThermalShock#WHITE_HOT}. */
    public int heatLevel() {
        return entityData.get(HEAT);
    }

    /** The heat meter, for tests. */
    ThermalShock heat() {
        return heat;
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && ColdContact.touching(this)) {
            // Checked every tick, AI or not: whatever brought the cold, it counts.
            douse((ServerLevel) level());
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide && ColdContact.cold(source)) {
            douse((ServerLevel) level());
        }
        return super.hurt(source, (float) (amount * heat.damageTaken()));
    }

    /**
     * The melee goal's swing starts the tong slam: both tongs go up now and come down {@link #SLAM_IMPACT} ticks later
     * on the ring ahead of it, the Keeper facing as it did at the swing, so whoever reads the wind-up steps out.
     */
    @Override
    public boolean doHurtTarget(Entity target) {
        if (heat.stands() || windingUp()) {
            return false; // staggered, planted or mid-blow: it swings at nobody
        }
        Vec3 at = position().add(Vec3.directionFromRotation(0.0F, yBodyRot).scale(SLAM_REACH));
        cue(SLAM_CUE);
        windup(SLAM_IMPACT, new GroundMark(at, SLAM_RADIUS, ParticleTypes.FLAME), () -> slamLands(at));
        return true;
    }

    /** The tongs strike the floor: everyone in the marked ring is hit and thrown back. Quenched mid-swing, it fizzles. */
    private void slamLands(Vec3 at) {
        if (!(level() instanceof ServerLevel level) || heat.stands()) {
            return;
        }
        float damage = (float) getAttributeValue(Attributes.ATTACK_DAMAGE);
        AABB blow = new AABB(at, at).inflate(SLAM_RADIUS, 2.0, SLAM_RADIUS);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, blow, e -> e != this && e.isAlive()
                && !(e instanceof BossPartEntity) && !(e instanceof Player p && (p.isCreative() || p.isSpectator()))
                && Mth.square(e.getX() - at.x) + Mth.square(e.getZ() - at.z) <= SLAM_RADIUS * SLAM_RADIUS)) {
            if (e.hurt(damageSources().mobAttack(this), damage)) {
                Vec3 push = new Vec3(e.getX() - getX(), 0.0, e.getZ() - getZ()).normalize().scale(1.2);
                e.push(push.x, 0.4, push.z);
                e.hurtMarked = true;
            }
        }
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BLACKSTONE.defaultBlockState()),
                at.x, at.y + 0.1, at.z, 30, SLAM_RADIUS * 0.6, 0.1, SLAM_RADIUS * 0.6, 0.15);
        playSound(SoundEvents.ANVIL_LAND, 2.5F, 0.5F);
    }

    /** Server: plays a move's clip on every client, and on its part hitboxes. */
    void cue(byte cue) {
        level().broadcastEntityEvent(this, cue);
        parts().play(CLIPS[cue - SLAM_CUE]);
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id >= SLAM_CUE && id <= SUMMON_CUE) {
            triggerAnim("action", CLIPS[id - SLAM_CUE]);
            return;
        }
        if (id == EntityEvent.DEATH) {
            triggerAnim("action", "death");
        }
        super.handleEntityEvent(id);
    }

    /** The reveal: the summon clip when the scene plays whole, the stamp when it is short. */
    @Override
    protected void onReveal(int ticks) {
        cue(ticks >= SUMMON_TICKS ? SUMMON_CUE : STAMP_CUE);
    }

    @Override
    public boolean playSummon() {
        handleEntityEvent(SUMMON_CUE);
        return true;
    }

    @Override
    protected String musicTrack() {
        return "B06";
    }

    /** Its death clip plays out (2 s) before it goes. */
    @Override
    protected int deathTicks() {
        return 40;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        // As the Regent's: the action controller has no blend, so each clip's frame t shows t after its cue, when the
        // server lands the blow, and the world clock keeps the idle and walk in step with the part hitboxes.
        controllers.add(new WorldClockController<>(this, "move", 6,
                state -> state.setAndContinue(state.isMoving() && !revealing() ? WALK : IDLE)));
        AnimationController<FoundryKeeperEntity> action = new AnimationController<>(this, "action", 0, state -> PlayState.STOP);
        for (String clip : CLIPS) {
            action.triggerableAnim(clip, RawAnimation.begin().thenPlay("animation.foundry_keeper." + clip));
        }
        action.triggerableAnim("death", RawAnimation.begin().thenPlayAndHold("animation.foundry_keeper.death"));
        controllers.add(BossFx.on(action)); // smoke, slopped iron and foley: boss_drafts/foundry_keeper.effects.json
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();
        tickHeat(level);
        if (heat.stands()) {
            getNavigation().stop();
            pourLine.clear();
            return;
        }

        if (arena.pullHome(this)) {
            // Out of its hall: it goes home and cools.
            pourLine.clear();
            pourTimer = 0;
            return;
        }

        LivingEntity target = getTarget();
        if (target == null || !target.isAlive()) {
            pourLine.clear();
            return;
        }
        reveal(); // once: the Keeper wakes to the first player it turns on, to B06

        if (phase() == 1 && getHealth() <= getMaxHealth() / 2.0F) {
            setPhase(2);
            cue(STAMP_CUE);
            playSound(SoundEvents.ANVIL_USE, 3.0F, 0.4F);
            level.sendParticles(ParticleTypes.LAVA, getX(), getY() + 2, getZ(), 30, 1, 1, 1, 0.1);
        }
        if (phase() == 2 && getHealth() <= getMaxHealth() / 4.0F && Resonance.dissonant(level.getServer())) {
            // The third phase: the crucible cracks and it pours in crosses.
            setPhase(3);
            cue(STAMP_CUE);
            playSound(SoundEvents.ANVIL_DESTROY, 3.0F, 0.5F);
            level.sendParticles(ParticleTypes.LAVA, getX(), getY() + 2, getZ(), 50, 1.5, 1, 1.5, 0.15);
        }
        if (Resonance.hollow(level.getServer())) {
            learn(level, target);
        }

        if (!heat.canPour()) {
            pourLine.clear(); // brittle: the crucible is cold
            pourTimer = 0;
        }
        int period = pourPeriod();
        pourTimer++;
        if (pourTimer == period - POUR_TELEGRAPH) {
            if (pourLine.isEmpty()) {
                planPour(target);
            }
            if (!pourLine.isEmpty()) {
                cue(POUR_CUE); // it tips its crucible as the line glows
            }
        }
        if (!pourLine.isEmpty() && pourTimer < period && pourTimer % 4 == 0) {
            for (Vec3 p : pourLine) {
                level.sendParticles(ParticleTypes.FLAME, p.x, p.y + 0.1, p.z, 1, 0.2, 0.0, 0.2, 0.0);
            }
        }
        if (pourTimer >= period) {
            pour(level);
            pourTimer = 0;
        }

        if (phase() >= 2 && !parts().broken("left_tongs") && ++castTimer >= THROW_PERIOD && !windingUp()) {
            castTimer = 0;
            cue(THROW_CUE); // the left tongs dip into the crucible for the copy
            windup(THROW_RELEASE, this::releaseCast);
        }
    }

    private int pourPeriod() {
        return heat.whiteHot() ? WHITE_HOT_POUR_PERIOD : POUR_PERIOD;
    }

    /** The meter's tick, and the glow players read it by: flames at quench heat, white sparks and a whistle above. */
    private void tickHeat(ServerLevel level) {
        onHeat(level, heat.tick(phase()));
        entityData.set(HEAT, heat.heat());
        if (heat.state() == ThermalShock.State.BLOWING) {
            if (heat.stateTicks() % 4 == 0) {
                // The spark ring: where the blowout will reach.
                for (int i = 0; i < 24; i++) {
                    double a = i * Math.PI / 12.0;
                    level.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX() + Math.cos(a) * BLOWOUT_RADIUS, getY() + 0.1,
                            getZ() + Math.sin(a) * BLOWOUT_RADIUS, 1, 0, 0, 0, 0);
                }
            }
            if (heat.stateTicks() % 10 == 0) {
                playSound(SoundEvents.NOTE_BLOCK_FLUTE.value(), 3.0F, 1.0F + heat.stateTicks() / 40.0F);
            }
        } else if (heat.whiteHot()) {
            if (tickCount % 3 == 0) {
                level.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 2.5, getZ(), 2, 0.6, 0.6, 0.6, 0.02);
            }
            if (tickCount % 40 == 0) {
                playSound(SoundEvents.NOTE_BLOCK_FLUTE.value(), 2.0F, 1.8F); // the kettle whistle
            }
        } else if (heat.quenchable() && tickCount % 6 == 0) {
            level.sendParticles(ParticleTypes.FLAME, getX(), getY() + 2.0, getZ(), 3, 0.5, 0.8, 0.5, 0.01);
        } else if (heat.state() == ThermalShock.State.BRITTLE && tickCount % 10 == 0) {
            level.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 2.0, getZ(), 4, 0.5, 0.8, 0.5, 0.01);
        }
    }

    /** Cold reached it: it boils the cold off, and steams or cracks. */
    private void douse(ServerLevel level) {
        ThermalShock.Event event = heat.douse();
        if (event != ThermalShock.Event.NONE) {
            ColdContact.boilOff(this);
            entityData.set(HEAT, heat.heat());
            onHeat(level, event);
        }
    }

    private void onHeat(ServerLevel level, ThermalShock.Event event) {
        switch (event) {
            case WHITE_HOT -> {
                playSound(SoundEvents.FIRECHARGE_USE, 3.0F, 0.6F);
                level.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 2, getZ(), 30, 1, 1, 1, 0.05);
            }
            case BLOWOUT_TELL -> {
                pourLine.clear();
                cue(BLOWOUT_CUE); // it plants and its door swings open, bursting on the clip's 2.0 s
                playSound(SoundEvents.ANVIL_LAND, 3.0F, 0.5F);
            }
            case BLOWOUT -> blowout(level);
            case STEAMED -> {
                playSound(SoundEvents.FIRE_EXTINGUISH, 2.0F, 1.0F);
                level.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 1.5, getZ(), 15, 0.6, 1.0, 0.6, 0.02);
            }
            case QUENCHED -> {
                // A crack like a bell: the iron goes from white heat to cold all at once.
                pourLine.clear();
                cue(QUENCH_CUE); // it recoils and shudders through the stagger
                playSound(SoundEvents.FIRE_EXTINGUISH, 4.0F, 0.6F);
                playSound(SoundEvents.ANVIL_DESTROY, 3.0F, 0.6F);
                level.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 1.5, getZ(), 80, 1.5, 1.5, 1.5, 0.05);
            }
            case BRITTLE -> playSound(SoundEvents.IRON_GOLEM_DAMAGE, 2.0F, 0.5F);
            default -> {
            }
        }
    }

    /** Left white-hot, it blows out: a burst over the spark ring it showed for two seconds. */
    private void blowout(ServerLevel level) {
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 3.0F, 0.7F);
        level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 1, getZ(), 6, 2, 0.5, 2, 0.0);
        level.sendParticles(ParticleTypes.LAVA, getX(), getY() + 1, getZ(), 40, 2, 0.5, 2, 0.2);
        for (Player player : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(BLOWOUT_RADIUS, 2.0, BLOWOUT_RADIUS),
                pl -> !pl.isCreative() && !pl.isSpectator() && pl.distanceToSqr(this) <= BLOWOUT_RADIUS * BLOWOUT_RADIUS)) {
            player.hurt(damageSources().mobAttack(this), 14.0F);
            player.igniteForSeconds(3.0F);
        }
    }

    /** Marks out a straight line along the floor from the Keeper toward the target. */
    private void planPour(LivingEntity target) {
        pourLine.clear();
        Vec3 from = position();
        Vec3 dir = new Vec3(target.getX() - from.x, 0, target.getZ() - from.z);
        if (dir.lengthSqr() < 1.0E-4) {
            return;
        }
        dir = dir.normalize();
        for (int i = 1; i <= POUR_LENGTH; i++) {
            pourLine.add(from.add(dir.scale(i)));
        }
        if (phase() >= 3) {
            // A second line across the first, through where the target stands.
            Vec3 across = new Vec3(-dir.z, 0, dir.x);
            Vec3 at = new Vec3(target.getX(), from.y, target.getZ());
            for (int i = -POUR_LENGTH / 2; i <= POUR_LENGTH / 2; i++) {
                pourLine.add(at.add(across.scale(i)));
            }
        }
        playSound(SoundEvents.LAVA_AMBIENT, 2.0F, 0.6F);
    }

    private void pour(ServerLevel level) {
        if (pourLine.isEmpty()) {
            return;
        }
        playSound(SoundEvents.LAVA_POP, 3.0F, 0.5F);
        onHeat(level, heat.pour(ThermalShock.POUR_HEAT));
        float damage = phase() == 1 ? 9.0F : 12.0F; // the third phase adds lines, not damage
        for (Vec3 p : pourLine) {
            level.sendParticles(ParticleTypes.LAVA, p.x, p.y + 0.2, p.z, 2, 0.2, 0.0, 0.2, 0.0);
            for (Player player : level.getEntitiesOfClass(Player.class, new AABB(p, p).inflate(0.9, 1.0, 0.9),
                    pl -> !pl.isCreative() && !pl.isSpectator())) {
                if (player.invulnerableTime == 0) {
                    player.hurt(damageSources().mobAttack(this), damage);
                    player.igniteForSeconds(4.0F);
                }
            }
        }
        pourLine.clear();
    }

    /**
     * Hollow: the Keeper reads how you fight it. Every three seconds it checks the target. If they've barely
     * moved, it plans a pool under their feet for the next pour; if they've kept more than 14 blocks off for
     * three seconds, it leaps at them.
     */
    private void learn(ServerLevel level, LivingEntity target) {
        if (distanceToSqr(target) > 14.0 * 14.0) {
            if (++farTicks >= 60 && onGround()) {
                farTicks = 0;
                Vec3 toward = target.position().subtract(position());
                setDeltaMovement(toward.multiply(0.12, 0, 0.12).add(0, 0.9, 0));
                playSound(SoundEvents.IRON_GOLEM_ATTACK, 3.0F, 0.5F);
            }
        } else {
            farTicks = 0;
        }
        if (tickCount % 60 == 0) {
            if (lastSeenAt.distanceToSqr(target.position()) < 2.0 * 2.0 && pourLine.isEmpty()
                    && pourTimer < pourPeriod() - POUR_TELEGRAPH) {
                // Standing still: skip ahead to a pour around them.
                pourTimer = pourPeriod() - POUR_TELEGRAPH - 1;
                pourLine.clear();
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        pourLine.add(new Vec3(target.getX() + dx, target.getY(), target.getZ() + dz));
                    }
                }
                playSound(SoundEvents.LAVA_AMBIENT, 2.0F, 0.6F);
            }
            lastSeenAt = target.position();
        }
    }

    /**
     * The cast copy leaves the left tongs, where the throw clip draws them on its release frame, a copy of what the
     * target holds now, thrown with no spread at where they stand: the wind-up was the warning, and a strafe beats it.
     */
    private void releaseCast() {
        LivingEntity target = getTarget();
        if (!(level() instanceof ServerLevel level) || target == null || !target.isAlive() || heat.stands()
                || parts().broken("left_tongs")) {
            return;
        }
        Vec3 from = parts().boneAt(CLIPS[THROW_CUE - SLAM_CUE], THROW_RELEASE, "left_tongs");
        if (from == null) from = new Vec3(getX(), getEyeY() - 0.2, getZ());
        CastCopyProjectile cast = new CastCopyProjectile(level, this);
        ItemStack held = target.getMainHandItem();
        if (!held.isEmpty()) {
            cast.setItem(held.copyWithCount(1));
        }
        cast.setPos(from.x, from.y, from.z);
        double dx = target.getX() - from.x;
        double dy = target.getY(0.5) - from.y;
        double dz = target.getZ() - from.z;
        double flat = Math.sqrt(dx * dx + dz * dz);
        cast.shoot(dx, dy + flat * 0.15, dz, 1.3F, 0.0F);
        level.addFreshEntity(cast);
        playSound(SoundEvents.BLAZE_SHOOT, 1.5F, 0.6F);
    }

    @Override
    public boolean fireImmune() {
        return true;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel server) {
            FoundryData town = FoundryData.get(server.getServer());
            town.setFlag(FLAG);
            Resonance.bossFell(server.getServer());
            // Every Keeper's Seal in the Foundry breaks with it: the Deep level and the lower stair open.
            for (net.minecraft.core.BlockPos seal : town.takeSeals()) {
                if (server.getBlockState(seal).is(com.cybersicilian.exile_frontier.registry.FrontierRegistries.KEEPER_SEAL.get())) {
                    com.cybersicilian.exile_frontier.foundry.FoundryBarrierBlock.open(server, seal,
                            com.cybersicilian.exile_frontier.registry.FrontierRegistries.KEEPER_SEAL.get());
                }
            }
            // The Archivist's chains break with the Keeper; he'll move into town once there's a room.
            server.getEntitiesOfClass(TownspersonEntity.class, getBoundingBox().inflate(64.0),
                    r -> r.isBound() && r.residentId().map(id -> id.toString().equals(BoundCaptives.ARCHIVIST)).orElse(false))
                    .forEach(r -> {
                        server.sendParticles(ParticleTypes.CLOUD, r.getX(), r.getY() + 1, r.getZ(), 20, 0.3, 0.5, 0.3, 0.02);
                        r.discard();
                    });
            server.getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("exile_frontier.boss.foundry_keeper.defeated"), false);
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        arena.save(tag);
        tag.putInt("Heat", heat.heat());
        tag.putInt("HeatState", heat.state().ordinal());
        tag.putInt("HeatTicks", heat.stateTicks());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        arena.load(tag);
        heat.load(tag.getInt("Heat"), tag.getInt("HeatState"), tag.getInt("HeatTicks"));
    }
}
