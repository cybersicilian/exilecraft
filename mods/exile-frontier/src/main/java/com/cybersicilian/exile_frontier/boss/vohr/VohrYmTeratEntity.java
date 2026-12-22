package com.cybersicilian.exile_frontier.boss.vohr;

import com.cybersicilian.exile_frontier.boss.BossFinisher;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.Gait;
import com.cybersicilian.exile_frontier.boss.parts.Kneel;
import com.cybersicilian.exile_frontier.boss.parts.PartedBoss;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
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
import org.joml.Vector3f;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * Vohr Ym Terat, Harlequin of Charon (docs/bosses/24-vohr-ym-terat.md): an Act 9 side boss on the crossing to the Vigil,
 * a six-block persona of death in blazing white motley, a gold half-mask held to a mass of shadow by a long gold
 * spike, a reaper's scythe taller than she is. Her verb is the player's: <b>move the light</b>. Her shadow
 * ({@link VohrShadow}) falls away from the brightest light near her, and her reap comes down along it; a group that
 * carries and places its torches decides where her shadow lies. A reap that takes no one leaves her <b>Unpaid</b>: she
 * drops like a puppet with its strings cut for {@link #UNPAID_TICKS} ticks and takes half again from every blow.
 *
 * <p>Phase one: the reap, the sweep, the Turning and the long step ({@link VohrAttacks}). At half health she claps and
 * every light on the stage dies (lights out): {@link #GREAT_REAP} ticks into the clip the Great Reap takes everyone
 * near who holds no light and stands in none. Phase two adds the Twin Reap, Pierce, and longer strings: she dances her
 * blows in combos that branch on where her partner dodged ({@link VohrCombos}), and bows after a string read clean,
 * her mask low. Her body is
 * monster parts ({@link VohrBody}): the mask a weak spot, the spike and the blade breakable. Her death sets
 * {@code boss/vohr_ym_terat}.
 *
 * <p>In Dissonant and Hollow, at {@link #ENCORE} of her health, comes the <b>encore</b>, her third act: she tears the
 * mask off its spike, and the spike stays in her shadow (no more Pierce, {@link VohrBody#canPierce}); her shadow
 * walks, so a reap that takes someone leaves its lane on the floor as a hazard ({@link VohrAttacks}). In Hollow she
 * <b>learns your light</b>: after her first Unpaid, at the start of every reap's tell she snuffs the key light if it
 * stands placed ({@link VohrShadow#snuffKey}), so the group needs a second light ready, or carries one.
 *
 * <p>Her finisher is the <b>Curtain Call</b> ({@link VohrFinisher}): a spent player her shadow lies over is lifted on
 * the spike and reaped along it; moving the light so her shadow falls off them lets them go ({@link #curtain}).
 *
 * <p>Until the Masque Stage at the Vigil's shore is built she is called by Charon's Obol at night
 * ({@link CharonsObolItem}), her egg or {@code /summon}, and plays wherever she stands.
 */
public class VohrYmTeratEntity extends PartedBoss implements GeoEntity {
    public static final String FLAG = "boss/vohr_ym_terat";
    /** Lights out: when the lights die and when the Great Reap goes round, in ticks into its clip; and its length. */
    static final int LIGHTS_SNUFF = 40, GREAT_REAP = 100, LIGHTS_TICKS = 120;
    /** Unpaid: how long she hangs from her cut strings, and how much more every blow takes from her meanwhile. */
    static final int UNPAID_TICKS = 60;
    static final float UNPAID_HURT = 1.5F;
    /** The health share where the Dissonant encore begins. */
    static final float ENCORE = 0.25F;
    /** The summon clip's length (12 beats at 90 bpm): a reveal this long plays it whole; a shorter one, the stamp. */
    static final int SUMMON_TICKS = 160;
    /** She keeps about this far from her target: inside her sweep, outside her own skirts. */
    private static final double KEEP = 3.5;
    /** Ticks between drawings of her shadow at rest. */
    private static final int SHADOW_EVERY = 5;
    private static final DustParticleOptions COUNT = new DustParticleOptions(new Vector3f(1.0F, 1.0F, 1.0F), 1.2F);

    /**
     * What the clients play, each by an entity event: a clip of the same name on her "action" controller. The last six
     * are the links only her strings dance ({@link VohrCombos}), events 80 to 85.
     */
    enum Act {
        SUMMON("summon"), REAP("shadow_reap"), SWEEP("sweep"), SWEEP2("sweep2"), TURNING("turning"),
        LONG_STEP("long_step"), PIERCE("pierce"), LIGHTS_OUT("lights_out"), UNPAID("unpaid"), STAMP("stamp"),
        SWEEP_BACK("sweep_back"), SWEEP_HELD("sweep_held"), PIROUETTE("pirouette"), FEINT("feint"), BOW("bow"),
        FOUETTE("fouette"), KNEEL_STRIKE(Kneel.STRIKE), PRONE_STRIKE(Gait.STRIKE);

        final String clip;

        Act(String clip) {
            this.clip = clip;
        }

        byte event() {
            return (byte) (70 + ordinal());
        }
    }

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private final VohrShadow shadow = new VohrShadow(this);
    private final VohrAttacks attacks = new VohrAttacks(this);
    private boolean lightsDone;
    private int unpaid;
    /** She has hung Unpaid once: in Hollow she has learned the group's light. */
    private boolean learned;
    /** Curtain Call: ticks her shadow has lain off the player she holds on the spike. */
    private int shadowOff;
    /** A long step in the air: where from and to, how many ticks it takes, and how far through. */
    private @Nullable Vec3 strideFrom, strideTo;
    private int strideTicks, strideAt;
    /** Client: when her last Pierce and her last Unpaid began (the model hides and shows the spike, gutters her glow). */
    int pierceAt = -1000, unpaidAt = -1000;

    public VohrYmTeratEntity(EntityType<? extends VohrYmTeratEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.NOTCHED_10, 24.0);
    }

    /**
     * Act 9, level 84: the low end of Act 9's boss window in docs/progression/balance/yardstick.md (solo, 3-6 minutes at 40% uptime; Ian, 2026-12-06), before party scaling. Her attack damage is the reap's
     * blow, the unit her other attacks are weighed in ({@link VohrAttacks}).
     */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 27000.0)
                .add(Attributes.ARMOR, 10.0)
                .add(Attributes.ARMOR_TOUGHNESS, 4.0)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.STEP_HEIGHT, 1.5)
                .add(Attributes.ATTACK_DAMAGE, 20.0);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return VohrBody.PARTS;
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    protected @Nullable String musicTrack() {
        return "B23";
    }

    // ---- what her attacks ask ----

    VohrShadow shadow() {
        return shadow;
    }

    VohrAttacks attacks() {
        return attacks;
    }

    /** Ticks left of her Unpaid hang (0 when she stands). */
    int unpaidTicks() {
        return unpaid;
    }

    /** Hollow, after her first Unpaid: she snuffs the key light at the start of every reap's tell. */
    boolean learnsLight() {
        return learned && level() instanceof ServerLevel level && Resonance.hollow(level.getServer());
    }

    /** Busy: winding a blow, mid-stride, or hanging Unpaid. */
    boolean busy() {
        return windingUp() || strideFrom != null || unpaid > 0;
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
        windup(ticks, mark, land);
    }

    /** Plays one of her clips everywhere: on every client by its event, and on her hitboxes here (fallen, only her sweep). */
    void act(Act act) {
        level().broadcastEntityEvent(this, act.event());
        if (VohrBody.shows(this, act)) parts().play(act.clip);
    }

    /**
     * Fallen and up on the haft (Gait, #2736): the blade swept along the floor before her, through the ring marked
     * where it comes through the front ({@link PartedBoss#strikeFromFloor}); with the blade broken, the bare haft's
     * shorter reach. True when it started.
     */
    boolean sweepFromFloor(LivingEntity target) {
        return strikeFromFloor(target, "blade", VohrBody.PRONE_STRIKE, () -> act(Act.PRONE_STRIKE),
                VohrAttacks.GOLD, VohrShadow.FX.get("ink"));
    }

    /** Where her body will land when she falls: her own ink, not stone dust. */
    @Override
    protected net.minecraft.core.particles.ParticleOptions fallTell() {
        return VohrShadow.FX.get("ink");
    }

    /** The long step's stride: she crosses to {@code to} over {@code ticks} ticks. */
    void stride(Vec3 to, int ticks) {
        strideFrom = position();
        strideTo = to;
        strideTicks = Math.max(1, ticks);
        strideAt = 0;
    }

    /** A reap took no one: she hangs from cut strings, and every blow takes half again. Her dance stops there. */
    void unpaid() {
        attacks.cut();
        learned = true;
        unpaid = UNPAID_TICKS;
        act(Act.UNPAID);
        windup(UNPAID_TICKS, null, () -> {});
        BossSound.play(level(), position(), "entity.vohr_ym_terat.unpaid", 2.5F, 0.6F);
    }

    // ---- her fight ----

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level) || revealing()) return;
        shadow.tick(level);
        if (unpaid > 0) unpaid--;
        curtain(level);
        if (strideFrom != null && strideTo != null) {
            Vec3 at = strideFrom.lerp(strideTo, Math.min(1.0, ++strideAt / (double) strideTicks));
            setPos(at.x, at.y, at.z);
            if (strideAt >= strideTicks) strideFrom = null;
        }
        LivingEntity target = getTarget();
        if (tickCount % SHADOW_EVERY == 0) {
            VohrShadow.draw(level, shadow.lanes(level, phase() >= 2 ? 2 : 1, target), VohrShadow.FX.get("mote"), 1.1);
        }
        if (!lightsDone && getHealth() <= getMaxHealth() * 0.5F && !busy()) {
            lightsOut(level);
            return;
        }
        if (lightsDone && phase() < 3 && getHealth() <= getMaxHealth() * ENCORE && !busy()
                && Resonance.dissonant(level.getServer())) {
            encore(level);
            return;
        }
        if (target != null && target.isAlive() && !busy()) {
            if (distanceTo(target) > KEEP + 1.0) getNavigation().moveTo(target, 1.0);
            else getNavigation().stop();
            getLookControl().setLookAt(target, 30.0F, 30.0F);
        }
        attacks.tick(level);
    }

    /** The Curtain Call needs the spike she lifts them on, and a player her shadow lies over to reap along it. */
    @Override
    protected boolean canFinish() {
        if (unpaid > 0 || strideFrom != null || !VohrBody.canPierce(this)
                || !(level() instanceof ServerLevel level)) return false;
        VohrShadow.Lane lane = shadow.lanes(level, 1, getTarget()).get(0);
        double reach = VohrFinisher.RING + VohrFinisher.RING_FORWARD;
        return !level.getPlayers(p -> p.isAlive() && !p.isSpectator() && p.distanceToSqr(this) <= reach * reach
                && lane.contains(p.position())).isEmpty();
    }

    /**
     * The Curtain Call's way out, her verb: while she holds a player on the spike, her shadow must lie over them for
     * the reap to take them. Once the light is moved and it lies off them {@link VohrFinisher#OFF} ticks running, she
     * lets go; the reap has taken no one, so she hangs Unpaid.
     */
    private void curtain(ServerLevel level) {
        if (!finisher().busy()) {
            shadowOff = 0;
            return;
        }
        ServerPlayer held = null;
        for (ServerPlayer p : level.getPlayers(p -> p.distanceToSqr(this) <= 64.0 && BossFinisher.pinned(p))) held = p;
        if (held == null) {
            shadowOff = 0;
            return;
        }
        Vec3 under = new Vec3(held.getX(), getY(), held.getZ());
        if (shadow.lanes(level, 1, held).get(0).contains(under)) {
            shadowOff = 0;
        } else if (++shadowOff >= VohrFinisher.OFF) {
            shadowOff = 0;
            finisher().free();
            unpaidFrom(level);
        }
    }

    /** A Curtain Call thrown off: the hang's count and its half-again, under the finisher's own stagger and clip. */
    private void unpaidFrom(ServerLevel level) {
        attacks.cut();
        learned = true;
        unpaid = UNPAID_TICKS;
        windup(UNPAID_TICKS, null, () -> {});
        BossSound.play(level, position(), "entity.vohr_ym_terat.unpaid", 2.5F, 0.6F);
    }

    /** Lights out, at half health: the second act begins in the dark. */
    private void lightsOut(ServerLevel level) {
        lightsDone = true;
        attacks.cut();
        setPhase(2);
        getNavigation().stop();
        act(Act.LIGHTS_OUT);
        windup(LIGHTS_SNUFF, null, () -> shadow.snuff(level));
        windup(GREAT_REAP, new GroundMark(position(), VohrAttacks.GREAT_RADIUS, COUNT), () -> attacks.greatReap(level));
        windup(LIGHTS_TICKS, null, () -> {});
        BossSound.play(level, position(), "entity.vohr_ym_terat.lights_out", 4.0F, 0.6F);
    }

    /** Dissonant's encore, at a quarter health: the mask torn off its spike, her shadow walking. */
    private void encore(ServerLevel level) {
        attacks.cut();
        getNavigation().stop();
        setPhase(3);
        Vec3 mask = position().add(0.0, getBbHeight() * 0.85, 0.0);
        level.sendParticles(VohrShadow.FX.get("gilt"), mask.x, mask.y, mask.z, 30, 0.4, 0.4, 0.4, 0.08);
        BossSound.play(level, mask, "entity.vohr_ym_terat.mask", 3.0F, 0.7F);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (unpaid > 0 && !level().isClientSide && source.getEntity() != null) amount *= UNPAID_HURT;
        return super.hurt(source, amount);
    }

    @Override
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {
        if (level() instanceof ServerLevel level) VohrBody.broken(level, zone, at);
    }

    /** The reveal: the summon clip when the scene plays whole, the stamp when it is short. */
    @Override
    protected void onReveal(int ticks) {
        act(ticks >= SUMMON_TICKS ? Act.SUMMON : Act.STAMP);
    }

    @Override
    public boolean playSummon() {
        handleEntityEvent(Act.SUMMON.event());
        return true;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        attacks.clear();
        if (level() instanceof ServerLevel server) {
            FoundryData.get(server.getServer()).setFlag(FLAG);
            Resonance.bossFell(server.getServer(), FLAG); // and her first Dissonant kill, for Encore's crystal
            server.getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("exile_frontier.boss.vohr_ym_terat.defeated"), false);
        }
    }

    /** Her death clip (3 s: a bow, the spike out, the mask falling, the costume folding) plays out before she goes. */
    @Override
    protected int deathTicks() {
        return 60;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == BossFinisher.SEIZE) pierceAt = tickCount; // Curtain Call: the spike is drawn, as in Pierce
        if (id == BossFinisher.BREAK) unpaidAt = tickCount; // thrown off, she hangs as after any empty reap
        if (!VohrBody.play(this, id)) super.handleEntityEvent(id);
    }

    /** Her spire stands two blocks over her head and her scythe sweeps wide. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(3.5, 2.5, 3.5);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("LightsOut", lightsDone);
        tag.putBoolean("LearnedLight", learned);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        lightsDone = tag.getBoolean("LightsOut");
        learned = tag.getBoolean("LearnedLight");
    }

    // ---- what the model reads ----

    /** Client: ticks since her last Pierce began (the spike is out of her shadow from 12 to 60). */
    public float sincePierce(float partial) {
        return tickCount + partial - pierceAt;
    }

    /** Client: whether she hangs Unpaid now. */
    public boolean unpaidNow(float partial) {
        float t = tickCount + partial - unpaidAt;
        return t >= 0 && t < UNPAID_TICKS;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        VohrBody.register(this, controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    /** Her passives: her row of docs/bosses/wreck-and-passives.md (#2717); her reap calls the applause itself. */
    @Override
    protected java.util.List<com.cybersicilian.exile_frontier.boss.passive.Passive> passiveList() {
        return com.cybersicilian.exile_frontier.boss.passive.PassiveRows.vohrYmTerat(this);
    }
}
