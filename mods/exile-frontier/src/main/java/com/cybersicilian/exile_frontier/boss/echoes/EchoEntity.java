package com.cybersicilian.exile_frontier.boss.echoes;

import com.cybersicilian.exile_frontier.boss.BossFx;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.echoes.EchoesRig.Echo;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.PartedBoss;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import com.cybersicilian.exile_frontier.ExileFrontier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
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
 * An Echo (docs/bosses/21-echoes.md): one of the three stars the Hollow Star's hoard could not send home, risen from a
 * shard of its shell to be rung down again. One class for the three, by {@link Echo}: the Remembered Fall, the Broken
 * Chord and the First Voice share the Afterlight's rules, health band, death (Set in the Sky) and flags
 * ({@code boss/echo_<model>}), and differ in model, clips and parts. Its verb is the group's: <b>ring it down
 * properly</b>, answering each Echo's own pattern (the Fall: be somewhere else when the ghost lands; the Chord: stand
 * together on the call; the Voice: strike the first voice).
 *
 * <p>This class is the body: its parts (shell plates that crack off, the core), its three phases by health (65% and
 * 25%), its rise as summon and omen, its death and flag, and its clips by event ({@link #act}). Its ground is its
 * {@link EchoShard}, which rises under it and changes with each phase; the Afterlight's rules (who is in the fight, the
 * leash and rest, Nullium's placed blocks, the void catch, the hit grace) are its {@link EchoArena}. The Broken Chord's
 * notes and calls are in {@link ChordFight}, the First Voice's answers in {@link VoiceFight}, the Remembered Fall's
 * ghost in {@link FallFight}; each runs its own scene when a phase begins, and the shard changes when the scene ends.
 * Their finishers are in {@link EchoFinishers}, each let go by its Echo's verb.
 */
public class EchoEntity extends PartedBoss implements GeoEntity {
    /** Health shares where phases 2 and 3 begin. */
    static final float PHASE_2 = 0.65F, PHASE_3 = 0.25F;
    /** Hollow's seal: a dome of Nullium dark at this radius round the Echo. */
    static final double SEAL = 34.0;
    /** An on-band player's health, in attack damages: 40% of it is one full hit. */
    static final float BAND = 2.5F;

    private final Echo echo;
    /** The Broken Chord's notes and calls; null for the other two (#3111). */
    private final @Nullable ChordFight chord;
    /** The First Voice's answers and actions; null for the other two (#3111). */
    private final @Nullable VoiceFight voice;
    /** The Remembered Fall's ghost and its marks; null for the other two (#3111). */
    private final @Nullable FallFight fall;
    private final EchoShard shard = new EchoShard(this);
    private final EchoArena arena = new EchoArena(this);
    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

    public EchoEntity(EntityType<? extends EchoEntity> type, Level level, Echo echo) {
        super(type, level, BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_10, SEAL);
        this.echo = echo;
        this.chord = echo == Echo.CHORD ? new ChordFight(this) : null;
        this.voice = echo == Echo.VOICE ? new VoiceFight(this) : null;
        this.fall = echo == Echo.FALL ? new FallFight(this) : null;
        setNoGravity(true);
        if (!level.isClientSide) {
            getAttribute(Attributes.MAX_HEALTH).setBaseValue(health(echo));
            setHealth(getMaxHealth());
        }
    }

    /**
     * Each Echo's health for one player (the director scales it by the group). The Fall can always be struck; the Chord
     * loses 4% to every held unison and takes more while it staggers; only one figure in four or eight is the Voice, and
     * it folds away. First figures, to be set in play so four on-band players win in five to six minutes.
     */
    static double health(Echo echo) {
        return switch (echo) {
            case FALL -> 4000.0;
            case CHORD -> 3600.0;
            case VOICE -> 3000.0;
        };
    }

    public static EntityType.EntityFactory<EchoEntity> factory(Echo echo) {
        return (type, level) -> new EchoEntity(type, level, echo);
    }

    /** The Afterlight band, level 100; each Echo's own health is {@link #health}. */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 4000.0)
                .add(Attributes.ARMOR, 16.0)
                .add(Attributes.FOLLOW_RANGE, 64.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FLYING_SPEED, 0.4)
                .add(Attributes.ATTACK_DAMAGE, 20.0);
    }

    public Echo echo() {
        return echo;
    }

    EchoShard shard() {
        return shard;
    }

    EchoArena arena() {
        return arena;
    }

    /** The well it rose from: the middle of its shard's top. */
    Vec3 well() {
        return shard.well();
    }

    public String flag() {
        return "boss/echo_" + echo.model;
    }

    @Override
    protected BossParts.Spec partSpec() {
        return echo.parts;
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    /** Plays one of its own clips everywhere: on every client by its event, and on its hitboxes here. */
    void act(String clip) {
        level().broadcastEntityEvent(this, echo.event(clip));
        parts().play(clip);
    }

    // ---- its fight ----

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level)) return;
        if (!shard.raised()) shard.raise(level, position()); // its shard rises under it, before it has stood
        if (revealing()) return;
        shard.tick(level);
        if (!arena.tick(level)) return; // nobody in the fight: it rests in its well
        float share = getHealth() / getMaxHealth();
        if (phase() < 2 && share <= PHASE_2) setPhase(2);
        else if (phase() < 3 && share <= PHASE_3) setPhase(3);
        if (chord != null) chord.tick(level);
        if (voice != null) voice.tick(level);
        if (fall != null) fall.tick(level);
    }

    /** Nobody has been in the fight for {@link EchoArena#EMPTY} ticks: what it had begun is dropped. */
    void stoodDown() {
        if (chord != null) chord.standDown();
        if (voice != null) voice.standDown();
        if (fall != null) fall.standDown();
        finisher().free();
    }

    /** True through a scene that nothing lands in: the Fall's two, Hold the Chord and the Cracked Heart, a fold. */
    boolean untargetable() {
        return (fall != null && fall.untargetable()) || (chord != null && chord.untargetable())
                || (voice != null && voice.folded());
    }

    /** A player's blow rang hollow on one of the Voice's answers. */
    void answerStruck(ServerLevel level) {
        if (voice != null) voice.hollow(level);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level() instanceof ServerLevel level && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            if (untargetable()) return false;
            // only from inside the fight: a blow from past its reach never lands
            if (shard.raised() && source.getEntity() instanceof Player from && !EchoArena.holds(well(), from.position())) return false;
            if (chord != null) amount = chord.taken(amount);
            if (voice != null) amount = voice.taken(amount);
            boolean hit = super.hurt(source, amount);
            if (hit && voice != null && source.getEntity() instanceof Player by) voice.struckBy(level, by);
            return hit;
        }
        return super.hurt(source, amount);
    }

    @Override
    public void remove(RemovalReason reason) {
        if (chord != null) chord.clear();
        if (voice != null) voice.clear();
        if (fall != null) fall.clear();
        if (level() instanceof ServerLevel level) {
            arena.clear();
            if (reason.shouldDestroy() && !isDeadOrDying()) shard.clear(level); // discarded: its shard goes with it
        }
        super.remove(reason);
    }

    @Override
    public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        shard.save(tag);
        arena.save(tag);
    }

    @Override
    public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        shard.load(tag);
        arena.load(tag);
    }

    // ---- what its fights ask ----

    /**
     * A blow of {@code share} of an on-band player's health ({@link #BAND} attack damages: the Afterlight band's health
     * is two and a half of its hits), of damage type {@code exile_frontier:<type>}. One hit grace covers every Echo
     * blow ({@link EchoArena#graced}); false if it did not land.
     */
    boolean strike(Player p, String type, float share) {
        if (arena.graced(p)) return false;
        DamageSource source = new DamageSource(level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(ResourceKey.create(Registries.DAMAGE_TYPE, ExileFrontier.id(type))), this);
        return p.hurt(source, (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * BAND * share);
    }

    /** A held chord costs the heart {@code share} of its health, whatever its armour. */
    void hurtHeld(float share) {
        setHealth(Math.max(1.0F, getHealth() - getMaxHealth() * share));
    }

    @Override
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {
        if (!(level() instanceof ServerLevel level)) return;
        level.sendParticles(EchoesRig.fx(EchoesRig.P_SHARD), at.x, at.y, at.z, 24, 0.5, 0.5, 0.5, 0.12);
        level.sendParticles(EchoesRig.fx(EchoesRig.P_STARFIRE), at.x, at.y, at.z, 10, 0.3, 0.3, 0.3, 0.05);
        BossSound.play(level, at, echo.sound("crack"), 2.5F, 1.0F);
        act(EchoesRig.STAGGER); // every Echo reels from a broken plate (its hurt clip)
    }

    /** The reveal: it climbs out of its shard of the Star's shell. */
    @Override
    protected void onReveal(int ticks) {
        level().broadcastEntityEvent(this, EchoesRig.RISE_EVENT);
        parts().play(EchoesRig.RISE);
        if (level() instanceof ServerLevel level) BossSound.play(level, position(), echo.sound("rise"), 4.0F, 1.0F);
        if (ticks < EchoesRig.RISE_TICKS) windup(EchoesRig.RISE_TICKS, () -> {});
    }

    @Override
    public boolean playSummon() {
        handleEntityEvent(EchoesRig.RISE_EVENT);
        return true;
    }

    /** Set in the Sky: the shell drifts off, the core rises, and the Realm's black sky gets a fixed star. */
    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel server) {
            if (chord != null) chord.clear();
            if (voice != null) voice.clear();
            if (fall != null) fall.clear();
            arena.clear();
            shard.mend(server); // the shard is whole again, and stays
            BossSound.play(server, position(), echo.sound("set_in_sky"), 4.0F, 1.0F);
            FoundryData.get(server.getServer()).setFlag(flag());
            com.cybersicilian.exile_frontier.boss.hollowstar.HollowNet.echoStars(server.getServer()); // its star, in every sky (#3454)
            Resonance.bossFell(server.getServer());
            server.getServer().getPlayerList().broadcastSystemMessage(Component.translatable(echo.defeated()), false);
        }
    }

    @Override
    protected int deathTicks() {
        return EchoesRig.DEATH_TICKS;
    }

    @Override
    public void handleEntityEvent(byte id) {
        String clip = echo.clip(id);
        if (clip != null) triggerAnim("action", clip);
        else if (id == EntityEvent.DEATH) {
            triggerAnim("action", EchoesRig.SET_IN_SKY);
            super.handleEntityEvent(id);
        } else super.handleEntityEvent(id);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(echo == Echo.FALL ? 7.0 : 5.0, 2.0, echo == Echo.FALL ? 7.0 : 5.0);
    }

    // ---- controllers ----

    private String anim(String clip) {
        return "animation." + echo.model + "." + clip;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        RawAnimation idle = RawAnimation.begin().thenLoop(anim(EchoesRig.IDLE));
        RawAnimation move = RawAnimation.begin().thenLoop(anim(echo.move));
        controllers.add(new AnimationController<>(this, "move", 5,
                state -> state.setAndContinue(state.isMoving() ? move : idle))); // its flight, or the hover held still
        AnimationController<EchoEntity> action = new AnimationController<>(this, "action", 0, state -> PlayState.STOP);
        for (String clip : echo.clips) action.triggerableAnim(clip, RawAnimation.begin().thenPlay(anim(clip)));
        action.triggerableAnim(EchoesRig.RISE, RawAnimation.begin().thenPlay(anim(EchoesRig.RISE)));
        action.triggerableAnim(EchoesRig.SET_IN_SKY, RawAnimation.begin().thenPlayAndHold(anim(EchoesRig.SET_IN_SKY)));
        controllers.add(BossFx.on(action)); // starfire, shards, motes: boss_drafts/echoes.effects.json
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
