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
 * <p>Slice 1 (this class): the body, its parts (shell plates that crack off, the core), its three phases by health
 * (65% and 25%), its rise as summon and omen, its death and flag, and its clips by event ({@link #act}). The Fall's
 * ghost, the Chord's four notes, the Voice's answers, movement and every attack are slice 2. Their finishers are in
 * {@link EchoFinishers}.
 */
public class EchoEntity extends PartedBoss implements GeoEntity {
    /** Health shares where phases 2 and 3 begin. */
    static final float PHASE_2 = 0.65F, PHASE_3 = 0.25F;
    /** The shard's arena: Hollow's seal. */
    static final double SEAL = 32.0;

    private final Echo echo;
    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

    public EchoEntity(EntityType<? extends EchoEntity> type, Level level, Echo echo) {
        super(type, level, BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_10, SEAL);
        this.echo = echo;
        setNoGravity(true);
    }

    public static EntityType.EntityFactory<EchoEntity> factory(Echo echo) {
        return (type, level) -> new EchoEntity(type, level, echo);
    }

    /** The Afterlight band, level 100; each Echo the same until slice 2 tunes them. */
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
        if (!(level() instanceof ServerLevel) || revealing()) return;
        float share = getHealth() / getMaxHealth();
        if (phase() < 2 && share <= PHASE_2) setPhase(2);
        else if (phase() < 3 && share <= PHASE_3) setPhase(3);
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
            BossSound.play(server, position(), echo.sound("set_in_sky"), 4.0F, 1.0F);
            FoundryData.get(server.getServer()).setFlag(flag());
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
