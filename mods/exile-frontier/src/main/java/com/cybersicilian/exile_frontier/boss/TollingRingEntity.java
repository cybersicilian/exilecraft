package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.PartedBoss;
import com.cybersicilian.exile_frontier.boss.parts.WorldClockController;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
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
 * The Tolling Ring, the first Frontier boss: a crown of cracked bronze bells on an iron hoop, a tenor bell under its
 * hub, that wakes on clear nights.
 *
 * <p>Phase one: it circles its target and tolls. A toll is telegraphed a second early (a low bell and sparks at
 * your feet); anyone standing on the ground when it lands takes a shockwave, so you jump it. Phase two (half
 * health): four bells break off and hunt you, and the ring takes a fifth of the damage while any of them still
 * ring. It passes through walls, so it can't be walled out, and it fades at dawn. Its death sets the
 * {@code boss/tolling_ring} world flag, which starts Starfall craters and lets the Verdant move in.
 *
 * <p>In a Dissonant world ({@link Resonance}) a third phase starts at a quarter health: two more bells break off,
 * and every toll rings twice, the echo landing just after you come down from the first. In a Hollow world it
 * learns your timing: after a toll everyone cleared, the next one lands a little late.
 *
 * <p>Its body is Monster Expansion's part hitboxes on its GeckoLib model ({@link #PARTS}): each bell on the hoop is a
 * hitbox, turning with the ring (its idle runs on the world clock, {@link WorldClockController}), and a hit on a bell
 * is a hit on the Ring. The six cracked bells break off at 7.5% of its health taken on them; one broken off before
 * its phase comes never rises as a loose bell, as the Gale Orrery's planets never fly once knocked off.
 *
 * <p>From the first phase its bells go out on sorties ({@link TollingRingSorties}, #2038): one hums, flies the line
 * its sparks drew, rests where it lands and flies home. Its frame is parts too: the eight hoop segments and four
 * spokes crack by their own hits and are destroyed at full damage, and bell N hangs on hoop segment N, so cutting a
 * segment grounds its bell, on the hoop or out on the wing.
 */
public class TollingRingEntity extends PartedBoss implements GeoEntity {
    /** The Ring's own particles (boss_particles/tolling_ring.json). */
    private static final BossParticles.Set FX = BossParticles.of("tolling_ring");
    public static final String FLAG = "boss/tolling_ring";
    private static final int TELEGRAPH_TICKS = 20;
    /** Dissonant: the echo toll lands this long after the first, about when a jump comes down. */
    private static final int ECHO_TICKS = 13;

    private int tollTimer;
    private int fadeTicks;
    /** Ticks until the echo toll, or 0 for none. */
    private int echoIn;
    /** Hollow: extra ticks the next toll waits, learned from a toll everyone jumped. */
    private int lateBy;
    /** Client: when the last toll's tell began, and the last bells began to fall. */
    private int tollAt = -100;
    private int breakAt = -100;

    /** Entity event: the telegraph, a second before the toll. Starts the swing. */
    private static final byte TOLL_EVENT = 70;
    /** Entity event: the reveal plays whole, so the summon clip runs on its beat. */
    private static final byte SUMMON_EVENT = 71;
    /** The summon clip's length in ticks: 16 beats of B01 at 138 bpm, its reveal scene's clock. */
    private static final int SUMMON_TICKS = 139;
    /** Ticks a beat of B01; the summon tolls on beats 4 and 12. */
    private static final float SUMMON_BEAT = 20.0F * 60.0F / 138.0F;
    private int summonAt = -1000;

    /** Bells out on a sortie and the humming bell, for the model ({@link TollingRingSorties#mask}). */
    private static final EntityDataAccessor<Integer> SORTIE = SynchedEntityData.defineId(TollingRingEntity.class,
            EntityDataSerializers.INT);
    private final TollingRingSorties sorties = new TollingRingSorties(this);

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.tolling_ring.idle");
    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

    /** Each bell's bone, and zone: {@code bell_0} to {@code bell_7}. */
    public static String bell(int index) {
        return "bell_" + index;
    }

    /** Each hoop segment's bone and zone, {@code hoop_0} to {@code hoop_7}; bell N hangs on segment N. */
    public static String hoop(int index) {
        return "hoop_" + index;
    }

    /** The spokes from the hub to the hoop, at 0, 90, 180 and 270 degrees. */
    private static final int SPOKES = 4;
    /**
     * A hoop segment's or spoke's health, as a share of the Ring's: the Slag Regent's plates' 6%, so a group can cut a
     * segment while its bell is out on one sortie.
     */
    private static final float FRAME_SHARE = 0.06F;

    public static String spoke(int index) {
        return "spoke_" + index;
    }

    /**
     * Its body as hitboxes: every bell on the hoop, plain (1.0), so a hit on one is a hit on the Ring. The six that ever
     * break off (cracked, their Resonance showing) break at 7.5% of its health taken on them; bells 3 and 7 never come
     * loose, but are destroyed at full damage like every part (20%, {@link BossParts#WEAK_SPAN}).
     */
    private static final BossParts.Spec PARTS = new BossParts.Spec(
            ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "tolling_ring"), 1.0F, hitboxes(), zones(),
            Blocks.RAW_COPPER_BLOCK.defaultBlockState(), SoundEvents.BELL_BLOCK, SoundEvents.ANVIL_DESTROY);

    private static List<BossParts.Hitbox> hitboxes() {
        List<BossParts.Hitbox> out = new ArrayList<>();
        for (int i = 0; i < TollingRingBells.COUNT; i++) out.add(BossParts.Hitbox.of(bell(i)));
        for (int i = 0; i < TollingRingBells.COUNT; i++) out.add(BossParts.Hitbox.of(hoop(i)));
        for (int i = 0; i < SPOKES; i++) out.add(BossParts.Hitbox.of(spoke(i)));
        return out;
    }

    private static List<BossParts.Zone> zones() {
        List<BossParts.Zone> out = new ArrayList<>();
        for (int i = 0; i < TollingRingBells.COUNT; i++) {
            boolean breaks = TollingRingBells.brokenAt(i) != Integer.MAX_VALUE;
            out.add(breaks ? BossParts.Zone.breaks(bell(i), 1.0F, 0.075F, 0.0F) : BossParts.Zone.weak(bell(i), 1.0F));
        }
        // The frame: plain iron (1.0), each bar destroyed once FRAME_SHARE of the Ring's health has landed on it.
        for (int i = 0; i < TollingRingBells.COUNT; i++) out.add(BossParts.Zone.breaks(hoop(i), 1.0F, FRAME_SHARE, 0.0F));
        for (int i = 0; i < SPOKES; i++) out.add(BossParts.Zone.breaks(spoke(i), 1.0F, FRAME_SHARE, 0.0F));
        return out;
    }

    public TollingRingEntity(EntityType<? extends TollingRingEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_10, 32.0);
        setNoGravity(true);
        noPhysics = true;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 320.0)
                .add(Attributes.ARMOR, 6.0)
                .add(Attributes.FOLLOW_RANGE, 64.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 8.0);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return PARTS;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SORTIE, 0);
    }

    /** Bell {@code i} is out on a sortie, so its hook hangs empty. */
    public boolean bellAway(int i) {
        return TollingRingSorties.away(entityData.get(SORTIE), i);
    }

    /** Bell {@code i} is humming, the tell before it goes out: it shivers and its lip lights. */
    public boolean bellHumming(int i) {
        return TollingRingSorties.humming(entityData.get(SORTIE), i);
    }

    /** Server: a bell out on a sortie is where its entity is, and has no hitbox on the hoop meanwhile. */
    @Override
    protected @Nullable Vec3 partAway(String bone) {
        return sorties.at(bone);
    }

    /** Server: where bell {@code i}'s hook is now, for a bell flying home (the middle of its hitbox there). */
    @Nullable Vec3 hookAt(int i) {
        return parts().restAt(bell(i));
    }

    /** Server: bell {@code i} is home, hanging from its hook again. */
    void rehang(int i) {
        sorties.rehang(i);
    }

    /** Server: a blow on bell {@code i} while it's out lands as a blow on that bell. */
    boolean hurtAway(int i, DamageSource source, float amount) {
        return parts().hurtAway(bell(i), source, amount);
    }

    void syncSortie() {
        entityData.set(SORTIE, sorties.mask());
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    /** Client: a bell broken off at this phase change is still seen falling ({@link TollingRingBells#BREAK_SECONDS}). */
    public boolean bellFalling(int bell) {
        return phase() == TollingRingBells.brokenAt(bell)
                && tickCount - breakAt < (int) (TollingRingBells.BREAK_SECONDS * 20.0F);
    }

    /** Client: a toll is being drawn, so the bells' mouths light (the summon's two tolls as well). */
    public boolean tollDrawing() {
        int since = tickCount - summonAt;
        for (int beat : new int[] {4, 12}) {
            float lands = beat * SUMMON_BEAT;
            if (since >= lands - TELEGRAPH_TICKS && since < lands) return true;
        }
        return tickCount - tollAt < TELEGRAPH_TICKS;
    }

    /** The reveal: it wakes out of its hang on the scene's beat when the scene plays whole, else it just tolls. */
    @Override
    protected void onReveal(int ticks) {
        boolean whole = ticks >= SUMMON_TICKS;
        level().broadcastEntityEvent(this, whole ? SUMMON_EVENT : TOLL_EVENT);
        parts().play(whole ? "summon" : "toll");
    }

    @Override
    public boolean playSummon() {
        handleEntityEvent(SUMMON_EVENT);
        return true;
    }

    @Override
    public void tick() {
        noPhysics = true;
        super.tick();
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        // A phase change after spawn snaps bells off; one loaded already broken just shows fewer.
        if (PHASE.equals(key) && level().isClientSide && tickCount > 0 && phase() >= 2) {
            breakAt = tickCount;
            triggerAnim("action", "break_" + Math.min(phase(), TollingRingBells.PHASES));
        }
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == TOLL_EVENT) {
            tollAt = tickCount;
            triggerAnim("action", "toll");
            return;
        }
        if (id == SUMMON_EVENT) {
            summonAt = tickCount;
            triggerAnim("action", "summon");
            return;
        }
        if (id == EntityEvent.DEATH) {
            triggerAnim("action", "death");
        }
        super.handleEntityEvent(id);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();

        if (level.isDay()) {
            // It fades with the dawn: rises and is gone, and has to be called again another night.
            setDeltaMovement(getDeltaMovement().scale(0.9).add(0, 0.06, 0));
            if (++fadeTicks > 100) {
                level.sendParticles(FX.get("peal"), getX(), getY(), getZ(), 60, 2, 1, 2, 0.05);
                discard();
            }
            return;
        }
        fadeTicks = 0;

        LivingEntity target = getTarget();
        if (target == null || !target.isAlive()) {
            setDeltaMovement(getDeltaMovement().scale(0.8));
            return;
        }

        double angle = tickCount * Math.PI / 90.0; // once around every 180 ticks
        double radius = phase() == 1 ? 9.0 : 6.0;
        Vec3 goal = target.position().add(Math.cos(angle) * radius, 7.0, Math.sin(angle) * radius);
        Vec3 toGoal = goal.subtract(position());
        setDeltaMovement(getDeltaMovement().scale(0.7)
                .add(toGoal.normalize().scale(Math.min(0.35, toGoal.length() * 0.1))));
        getLookControl().setLookAt(target, 30.0F, 30.0F);

        if (phase() == 1 && getHealth() <= getMaxHealth() / 2.0F) {
            setPhase(2);
            playSound(SoundEvents.BELL_RESONATE, 4.0F, 0.6F);
            spawnBells(level, target, loosen(2));
        }
        if (phase() == 2 && getHealth() <= getMaxHealth() / 4.0F && Resonance.dissonant(level.getServer())) {
            setPhase(3);
            playSound(SoundEvents.BELL_RESONATE, 5.0F, 0.4F);
            spawnBells(level, target, loosen(3));
        }

        int period = phase() == 1 ? 70 : 50;
        tollTimer++;
        if (tollTimer == period - TELEGRAPH_TICKS) {
            telegraph(level);
        }
        if (tollTimer >= period + lateBy) {
            sorties.tolled();
            boolean allCleared = toll(level);
            lateBy = Resonance.hollow(level.getServer()) && allCleared ? 4 + random.nextInt(8) : 0;
            tollTimer = 0;
            if (phase() >= 3) {
                echoIn = ECHO_TICKS;
            }
        }
        if (echoIn > 0 && --echoIn == 0) {
            toll(level);
        }
        sorties.tick(level, tollTimer);
    }

    /**
     * Breaks off the bells that go at {@code phase} and are still on the hoop (their fall is the break clip), and
     * returns how many: those are the loose bells that rise. A bell already knocked off by blows never rises.
     */
    private int loosen(int phase) {
        int count = 0;
        for (int i = 0; i < TollingRingBells.COUNT; i++) {
            if (TollingRingBells.brokenAt(i) == phase && !parts().broken(bell(i))) {
                parts().shatter(bell(i), true);
                if (!sorties.snap(i)) count++; // one out on a sortie hunts from where it is
            }
        }
        return count;
    }

    /**
     * A bell knocked off by blows rings out its Resonance and is gone (where it is, if out on a sortie): it won't rise
     * when its phase comes. A hoop segment cut grounds the bell hung on it.
     */
    @Override
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {
        int i = zone.indexOf('_') < 0 ? -1 : Integer.parseInt(zone.substring(zone.indexOf('_') + 1));
        if (zone.startsWith("hoop_")) {
            sorties.strand(i);
            return;
        }
        if (!zone.startsWith("bell_")) return;
        sorties.knockedOff(i);
        if (source != null && level() instanceof ServerLevel level) {
            level.sendParticles(FX.get("spark"), at.x, at.y, at.z, 30, 0.5, 0.6, 0.5, 0.2);
            level.playSound(null, at.x, at.y, at.z, SoundEvents.BELL_RESONATE, getSoundSource(), 2.0F, 0.5F);
        }
    }

    /** Everyone the Ring's tolls reach, and its sorties aim at. */
    List<Player> playersInReach() {
        return level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(18.0, 24.0, 18.0),
                p -> !p.isCreative() && !p.isSpectator());
    }

    private void telegraph(ServerLevel level) {
        playSound(SoundEvents.BELL_BLOCK, 3.0F, 0.5F);
        level.broadcastEntityEvent(this, TOLL_EVENT);
        parts().play("toll");
        for (Player p : playersInReach()) {
            for (int i = 0; i < 16; i++) {
                double a = i * Math.PI / 8.0;
                level.sendParticles(FX.get("mark"), p.getX() + Math.cos(a) * 1.5, p.getY() + 0.1,
                        p.getZ() + Math.sin(a) * 1.5, 1, 0, 0, 0, 0);
            }
        }
    }

    /** Rings a toll. Returns true if anyone was in reach and nobody was caught on the ground. */
    private boolean toll(ServerLevel level) {
        playSound(SoundEvents.BELL_BLOCK, 5.0F, 0.8F);
        float damage = phase() == 1 ? 6.0F : 8.0F;
        boolean anyone = false;
        boolean caught = false;
        for (Player p : playersInReach()) {
            anyone = true;
            if (p.onGround()) {
                caught = true;
                p.hurt(damageSources().mobAttack(this), damage);
                level.sendParticles(FX.get("peal"), p.getX(), p.getY() + 0.5, p.getZ(), 8, 0.5, 0.3, 0.5, 0.05);
            }
        }
        return anyone && !caught;
    }

    private void spawnBells(ServerLevel level, LivingEntity target, int count) {
        for (int i = 0; i < count; i++) {
            TollingBellEntity bell = FrontierRegistries.TOLLING_BELL.get().create(level);
            if (bell == null) {
                continue;
            }
            double a = i * Math.PI * 2.0 / count;
            bell.moveTo(getX() + Math.cos(a) * 3.0, getY(), getZ() + Math.sin(a) * 3.0, 0.0F, 0.0F);
            bell.setTarget(target);
            level.addFreshEntity(bell);
        }
    }

    private boolean bellsRinging() {
        return !level().getEntitiesOfClass(TollingBellEntity.class, getBoundingBox().inflate(48.0),
                TollingBellEntity::ringing).isEmpty();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (phase() >= 2 && !level().isClientSide && bellsRinging()) {
            amount *= 0.2F;
        }
        return super.hurt(source, amount);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel server) {
            FoundryData.get(server.getServer()).setFlag(FLAG);
            Resonance.bossFell(server.getServer());
            server.getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("exile_frontier.boss.tolling_ring.defeated"), false);
        }
    }

    /** Its death clip (3 s: the bells drop one by one, the hoop comes apart, the tenor falls) plays out first. */
    @Override
    protected int deathTicks() {
        return 60;
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        // A Ring saved past its Breaking before bells were parts: those bells are already gone.
        for (int i = 0; i < TollingRingBells.COUNT; i++) {
            if (TollingRingBells.brokenAt(i) <= phase()) parts().shatter(bell(i), true);
        }
    }

    /** The crown is 6 blocks across and 4 tall over a box the size of its hub and tenor: draw it while any shows. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(3.2, 1.6, 3.2);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new WorldClockController<>(this, "move", 6, state -> state.setAndContinue(IDLE)));
        AnimationController<TollingRingEntity> action = new AnimationController<>(this, "action", 0, state -> PlayState.STOP);
        action.triggerableAnim("toll", RawAnimation.begin().thenPlay("animation.tolling_ring.toll"));
        action.triggerableAnim("summon", RawAnimation.begin().thenPlay("animation.tolling_ring.summon"));
        for (int phase = 2; phase <= TollingRingBells.PHASES; phase++) {
            action.triggerableAnim("break_" + phase, RawAnimation.begin().thenPlay("animation.tolling_ring.break_" + phase));
        }
        action.triggerableAnim("death", RawAnimation.begin().thenPlayAndHold("animation.tolling_ring.death"));
        controllers.add(BossFx.on(action)); // the bells' charge, shock and fall: boss_drafts/tolling_ring.effects.json
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }
}
