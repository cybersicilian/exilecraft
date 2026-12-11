package com.cybersicilian.exile_frontier.boss.archon;

import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.archon.ArchonRig.Act;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.PartedBoss;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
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
 * {@link ArchonPattern}), his own pattern in phase 2. Still to come (#3112): the pods and their vents, the attacks and
 * their scheduler, and Dissonant's Over Again; they call {@link #act}.
 */
public class ArchonEntity extends PartedBoss implements GeoEntity {
    public static final String FLAG = "boss/archon";
    static final float PHASE_2 = 0.65F, PHASE_3 = 0.30F;
    static final double SEAL = 28.0;
    /** How far round him the Count takes players: the room. */
    static final double ROOM = 32.0;

    private static final EntityDataAccessor<Integer> COUNT =
            SynchedEntityData.defineId(ArchonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> SHELLED =
            SynchedEntityData.defineId(ArchonEntity.class, EntityDataSerializers.BOOLEAN);

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private int countTick;
    private final ArchonPatterns patterns = new ArchonPatterns(this);

    public ArchonEntity(EntityType<? extends ArchonEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.NOTCHED_12, SEAL);
    }

    /** The Afterlight's last fight, level 100. */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 5000.0)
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
    }

    /** Client and server: the Count's lamps still lit (15 to 0). */
    public int count() {
        return entityData.get(COUNT);
    }

    /** Client and server: he still wears the pod's shell (until Iteration One). */
    public boolean shelled() {
        return entityData.get(SHELLED);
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
        float share = getHealth() / getMaxHealth();
        if (phase() < 2 && share <= PHASE_2) setPhase(2);
        else if (phase() < 3 && share <= PHASE_3) setPhase(3);
        count(level);
        patterns.tick(level);
    }

    /** The players in his room (within the seal's reach), who the Count takes. */
    java.util.List<Player> players() {
        return level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(ROOM, 12.0, ROOM),
                p -> p.isAlive() && !p.isSpectator() && !p.isCreative());
    }

    ArchonPatterns patterns() {
        return patterns;
    }

    /** The Count: one lamp out a second; the Take at five lays the patterns ({@link ArchonPatterns}), zero puts back. */
    private void count(ServerLevel level) {
        if (++countTick < ArchonRig.COUNT_STEP) return;
        countTick = 0;
        int lit = count() - 1;
        if (lit < 0) lit = ArchonRig.LAMPS;
        entityData.set(COUNT, lit);
        BossSound.play(level, position(), ArchonRig.S_RELAY, 2.0F, 0.8F + 0.04F * lit);
        if (lit == ArchonRig.TAKE_AT) {
            act(Act.TAKE);
            BossSound.play(level, position(), ArchonRig.S_TAKE, 3.0F, 1.0F);
            patterns.take(level, phase() == 2); // phase 2: his own pattern too
        } else if (lit == 0) {
            act(Act.PUT_BACK);
            BossSound.play(level, position(), ArchonRig.S_PUT_BACK, 3.0F, 1.0F);
            patterns.putBack(level);
        }
    }

    /** Phase 3, Iteration One: he falls, the cradle takes him in, and he steps out without the shell. */
    @Override
    protected void phaseBeat(int from, int to) {
        if (to != 3 || !(level() instanceof ServerLevel)) return;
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
        if (level() instanceof ServerLevel server) {
            BossSound.play(server, position(), ArchonRig.S_DEATH, 4.0F, 1.0F);
            FoundryData.get(server.getServer()).setFlag(FLAG);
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
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("Count")) entityData.set(COUNT, tag.getInt("Count"));
        if (tag.contains("Shelled")) entityData.set(SHELLED, tag.getBoolean("Shelled"));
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
