package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile.rules.boss.ThermalShock;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.parts.BossPartEntity;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.Gait;
import com.cybersicilian.exile_frontier.boss.parts.Kneel;
import com.cybersicilian.exile_frontier.boss.parts.Limbs;
import com.cybersicilian.exile_frontier.boss.parts.PartedBoss;
import com.cybersicilian.exile_frontier.boss.parts.WorldClockController;
import com.cybersicilian.exile_frontier.foundry.BoundCaptives;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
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
 * <p>It is the caster, not a furnace (docs/bosses/06 § Not the Regent): a tall cast-iron figure carrying its crucible,
 * whose own iron glows with its heat. Phase one: it walks you down and claps its tongs shut across its front (both
 * arms swing out wide, then sweep in; the arc they pass through, 2 to 3.5 blocks out, burns on the floor for the 0.8 s
 * they take), so you step in against it, behind it or back out of reach. Every few seconds it tips its crucible and pours a line of molten metal
 * across the floor toward you. The line glows for a second first, so you step off it. Keep to mid range and its right
 * arm turns into the Mould Torch ({@link FlameJet}): the jaws peel open, a nozzle slides out, and a jet of flame turns
 * after you slower than you walk, so you circle it. Phase two (half health): it stamps, then dips its left tongs in the
 * crucible for a copy of whatever you hold and throws it, straight at where you stand as it lets go, and flings
 * Whirligigs ({@link Whirligigs}), cast rotors that chase each player and burst like helicopter fireworks, a ring on
 * the floor under each. It won't leave its hall; drag it more than 30 blocks and it walks back and cools, healing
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
 * blow lands on its clip's impact frame. {@link #HEAT} heats its iron and its molten glow. Its reveal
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
    /** The blowout: molten iron jets along this many lines from its feet, this long, hitting this near either side. */
    private static final int BLOWOUT_LINES = 6;
    private static final double BLOWOUT_LENGTH = 7.0;
    private static final double BLOWOUT_HALF_WIDTH = 0.9;
    /** Ticks between cast copies in phase two. */
    private static final int THROW_PERIOD = 60;
    /**
     * Ticks from a blow's cue to its landing, each its clip's impact frame (tools/textures/boss_drafts/
     * foundry_keeper_rig.py): the jaws clap shut at 0.8 s, the cast leaves the left tongs at 1.0 s ({@link KeeperRanged}
     * keeps the torch's and the whirligigs').
     */
    static final int CLAP_IMPACT = 16;
    static final int THROW_RELEASE = 20;
    /**
     * The clap's arc, the band its jaws sweep through: from this near to this far, this many degrees either side of
     * its facing. Nearer, against its body, the arms pass overhead (the clip's mark).
     */
    static final double CLAP_INNER = 2.0;
    static final double CLAP_OUTER = 3.5;
    static final double CLAP_HALF_ANGLE = 80.0;
    public static final byte CLAP_CUE = 70;
    public static final byte POUR_CUE = 71;
    public static final byte THROW_CUE = 72;
    public static final byte QUENCH_CUE = 73;
    public static final byte BLOWOUT_CUE = 74;
    public static final byte STAMP_CUE = 75;
    public static final byte SUMMON_CUE = 76;
    public static final byte TORCH_CUE = 77;
    public static final byte WHIRL_CUE = 78;
    public static final byte SLOP_CUE = 79;
    public static final byte VAULT_CUE = 80;
    /** On its knees, tongs and torch arm hammered into the floor before it ({@link Kneel}, #2093). */
    public static final byte KNEEL_CUE = 81;
    /** Fallen on its face (both shins gone, {@link Gait}): the tongs raised off the floor and brought down far ahead. */
    public static final byte PRONE_CUE = 82;
    /** Each cue's clip ({@code animation.foundry_keeper.<clip>}), by cue id less {@link #CLAP_CUE}. */
    private static final String[] CLIPS = {"tong_clap", "pour", "cast_throw", "quenched", "blowout", "stamp", "summon",
            "flame_arm", "whirligig", KeeperSlop.CLIP, KeeperVault.CLIP, Kneel.STRIKE, Gait.STRIKE};
    /** Ticks its phase turn holds it: the stamp clip's 1.5 s. */
    private static final int PHASE_REEL = 30;
    /** The summon clip's length in ticks (16 beats of B06 at 140 bpm); a shorter reveal plays the stamp. */
    private static final int SUMMON_TICKS = 137;
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.foundry_keeper.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.foundry_keeper.walk");
    /** Its own particles, the caster's matter (boss_particles/foundry_keeper.json; #2061). */
    static final BossParticles.Set FX = BossParticles.of("foundry_keeper");
    /** The heat meter, synced for its iron's glow and the molten glow (FoundryKeeperGeoModel). */
    private static final EntityDataAccessor<Integer> HEAT =
            SynchedEntityData.defineId(FoundryKeeperEntity.class, EntityDataSerializers.INT);

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private final BossArena arena = new BossArena(LEASH);
    private final ThermalShock heat = new ThermalShock();
    private int pourTimer;
    private final List<Vec3> pourLine = new ArrayList<>();
    private int castTimer;
    /** The Mould Torch and the Whirligigs. */
    private final KeeperRanged ranged = new KeeperRanged(this);
    /** Its answers to where you stand (docs/bosses/06 § Attacks): the vault, the slop, the strings, the boiling floor. */
    private final KeeperVault vault = new KeeperVault(this, arena);
    private final KeeperSlop slop = new KeeperSlop(this);
    private final KeeperCombos combos = new KeeperCombos(this);
    private final KeeperChannel channel = new KeeperChannel(this);
    /** The facing the blowout's six lines are laid from, set as it plants. */
    private float blowoutYaw;
    /** Hollow: where the target stood a few seconds ago, and how long it has been far away. */
    private Vec3 lastSeenAt = Vec3.ZERO;
    private int farTicks;

    public FoundryKeeperEntity(EntityType<? extends FoundryKeeperEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10, 32.0);
    }

    // Parts (BossParts): Monster Expansion's part hitboxes on the model's bones (Ian, 2026-12-03; #890).
    /**
     * Its body as hitboxes: the cast mask a weak spot (the {@code head} zone); the crucible behind its copper cradle,
     * which takes 0.7 of a blow until the cradle is beaten off and then 1.5, the bare pot open to the blade; the left
     * tongs, which break away and end the cast throws, since that hand dips and throws them; the right forearm, the
     * Mould Torch's arm, which breaks off at the elbow and takes the torch and the Whirligigs with it.
     */
    /** Each shin's health, as a share of its own, and how much slower each lost one leaves it. */
    private static final float LEG_SHARE = 0.06F, LEG_SLOW = 0.4F;
    private static final BossParts.Spec PARTS = new BossParts.Spec(
            ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "foundry_keeper"), 1.0F,
            List.of(BossParts.Hitbox.of("mask", "head"), BossParts.Hitbox.of("crucible", "cradle"),
                    BossParts.Hitbox.of("left_tongs"), BossParts.Hitbox.of("right_forearm"),
                    BossParts.Hitbox.of("left_shin"), BossParts.Hitbox.of("right_shin")),
            List.of(BossParts.Zone.weak("head", 1.25F),
                    BossParts.Zone.breaks("cradle", 0.7F, 0.06F, 1.5F).chips(Blocks.CUT_COPPER.defaultBlockState()),
                    BossParts.Zone.breaks("left_tongs", 1.0F, 0.05F, 0.0F),
                    BossParts.Zone.breaks("right_forearm", 1.0F, 0.07F, 0.0F),
                    BossParts.Zone.breaks("left_shin", 0.9F, LEG_SHARE, 0.0F),
                    BossParts.Zone.breaks("right_shin", 0.9F, LEG_SHARE, 0.0F)),
            Blocks.ANVIL.defaultBlockState(), SoundEvents.IRON_GOLEM_DAMAGE, SoundEvents.ANVIL_DESTROY);
    /**
     * What its limbs make (Limbs): the left tongs dip and throw the casts; the right forearm burns the Mould Torch and
     * whips up the Whirligigs; the clap and the vault need one tong-arm left to swing or to plant. A shin broken at the
     * knee brings it to its knees (Kneel, #2093): it can't vault, and its opener in reach is the kneel strike. Both
     * lost, it topples onto its face and crawls on its arms (Gait), with only the tongs' strike from the floor left.
     */
    static final Limbs LIMBS = Limbs.declare(PARTS.model(), Limbs.builder()
            .held("left_tongs", "cast_throw", "tong_clap", KeeperVault.CLIP)
            .arm("right_forearm", "flame_arm", "whirligig", "tong_clap", KeeperVault.CLIP)
            .kneels(LEG_SLOW, "left_shin", "right_shin", KeeperVault.CLIP)
            .falls()
            .build());
    /** Its blow from its knees: tongs and torch arm hammered into the floor before it. */
    private static final Kneel.Strike KNEEL_STRIKE = new Kneel.Strike(2.2, 2.0, 0.8F);
    /** Its blow from the floor ({@link #strikeFromFloor}): the left tongs brought down far ahead of its fallen body. */
    private static final Kneel.Strike PRONE_STRIKE = new Kneel.Strike(3.4, 2.0, 0.8F);

    @Override
    protected BossParts.Spec partSpec() {
        return PARTS;
    }

    /** The bare pot spits molten iron; the tongs fall away in sparks; the torch arm goes out; the mask smokes. */
    @Override
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {
        if (!(level() instanceof ServerLevel level)) return;
        switch (zone) {
            case "cradle" -> {
                level.sendParticles(FX.get("spatter"), at.x, at.y, at.z, 14, 0.4, 0.3, 0.4, 0.15);
                level.playSound(null, at.x, at.y, at.z, SoundEvents.LAVA_POP, getSoundSource(), 2.0F, 0.6F);
            }
            case "left_tongs" -> level.sendParticles(FX.get("spark"), at.x, at.y, at.z, 16, 0.3, 0.3, 0.3, 0.2);
            case "right_forearm" -> { // the torch arm sheared at the elbow: its jet dies with it
                ranged.douse(level);
                level.sendParticles(FX.get("spark"), at.x, at.y, at.z, 24, 0.4, 0.4, 0.4, 0.25);
                level.sendParticles(FX.get("soot"), at.x, at.y, at.z, 10, 0.3, 0.3, 0.3, 0.02);
            }
            default -> level.sendParticles(FX.get("soot"), at.x, at.y, at.z, 10, 0.3, 0.3, 0.3, 0.02);
        }
    }
    // End of Parts.

    /** Solo max health 1650: the low end of its act's boss window in docs/progression/balance/yardstick.md (solo, 3-6 minutes at 40% uptime; Ian, 2026-12-06), before party scaling. */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 1650.0)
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

    /** Server: the heat its iron shows, apart from the meter (its death cools it: KeeperDeath). */
    void showHeat(int shown) {
        entityData.set(HEAT, shown);
    }

    KeeperVault vault() {
        return vault;
    }

    KeeperSlop slop() {
        return slop;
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

    /** Staggered or planted, it doesn't reach for anyone. */
    @Override
    protected boolean canFinish() {
        return super.canFinish() && !heat.stands();
    }

    /**
     * The melee goal's swing opens a string of blows ({@link KeeperCombos}) on its target: the clap in the jaws' band,
     * the slop against its body, and whatever answers the dodge after.
     */
    @Override
    public boolean doHurtTarget(Entity target) {
        if (!(target instanceof LivingEntity living) || ranged.burning() || !pourLine.isEmpty()) return false;
        if (gait().prone()) return strikeFromFloor(living);
        return Kneel.kneeling(this) && KNEEL_STRIKE.reaches(this, living) ? kneelStrike(living) : combos.open(living);
    }

    /** Fallen, up on its arms: the left tongs (or their stump) brought down from the floor on whoever lies before it. */
    private boolean strikeFromFloor(LivingEntity target) {
        return !heat.stands() && strikeFromFloor(target, "left_tongs", PRONE_STRIKE, () -> cue(PRONE_CUE),
                FX.get("mark"), FX.get("soot"));
    }

    /** Where its body will land, marked from the break: in its own mark, not stone dust. */
    @Override
    protected ParticleOptions fallTell() {
        return FX.get("mark");
    }

    /**
     * On its knees (Kneel, #2093), its opener: both arms up, then hammered into the floor before it {@link Kneel#TELL}
     * ticks later through the ring marked there. False when it can't swing or the director has no room for the tell.
     */
    private boolean kneelStrike(LivingEntity target) {
        if (!(level() instanceof ServerLevel level) || heat.stands() || windingUp() || combos.running()
                || !director.admit(target.getUUID(), level.getGameTime(), Kneel.TELL)) {
            return false;
        }
        Kneel.face(this, target);
        Vec3 at = KNEEL_STRIKE.at(this);
        cue(KNEEL_CUE);
        windup(Kneel.TELL, new GroundMark(at, KNEEL_STRIKE.radius(), FX.get("mark")),
                () -> Kneel.lands(this, KNEEL_STRIKE, at, FX.get("soot")));
        return true;
    }

    /**
     * The tong clap: both arms swing out wide now and clap shut across its front {@link #CLAP_IMPACT} ticks later,
     * through the arc marked on the floor, the Keeper turned to {@code target} at the swing. Whoever reads the wind-up
     * steps in against it, behind it or back out of reach. False when it can't swing (staggered, planted, mid-blow,
     * burning, armless) or the director has no room for the tell.
     */
    boolean clap(LivingEntity target) {
        if (!(level() instanceof ServerLevel level) || heat.stands() || windingUp() || ranged.burning()
                || !LIMBS.can(parts(), "tong_clap") || !director.admit(target.getUUID(), level.getGameTime(), CLAP_IMPACT)) {
            return false;
        }
        faceToward(target);
        GroundArc arc = new GroundArc(position(), yBodyRot, CLAP_INNER, CLAP_OUTER, CLAP_HALF_ANGLE, FX.get("mark"));
        cue(CLAP_CUE);
        windup(CLAP_IMPACT, arc, () -> clapLands(arc));
        return true;
    }

    /** The jaws clap shut: everyone in the marked arc is hit and thrown back. Quenched mid-swing, it fizzles. */
    private void clapLands(GroundArc arc) {
        if (!(level() instanceof ServerLevel level) || heat.stands() || !LIMBS.can(parts(), "tong_clap")) {
            return;
        }
        float damage = (float) getAttributeValue(Attributes.ATTACK_DAMAGE);
        AABB blow = new AABB(arc.centre(), arc.centre()).inflate(CLAP_OUTER, 3.0, CLAP_OUTER);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, blow, e -> e != this && e.isAlive()
                && !(e instanceof BossPartEntity) && !(e instanceof Player p && (p.isCreative() || p.isSpectator()))
                && arc.contains(e.position()))) {
            if (e.hurt(damageSources().mobAttack(this), damage)) {
                Vec3 push = new Vec3(e.getX() - getX(), 0.0, e.getZ() - getZ()).normalize().scale(1.2);
                e.push(push.x, 0.4, push.z);
                e.hurtMarked = true;
                struck(e);
                BossImpact.hitStop(this, e, 3);
            }
        }
        Vec3 meet = arc.centre().add(Vec3.directionFromRotation(0.0F, arc.yaw()).scale((CLAP_INNER + CLAP_OUTER) / 2.0));
        level.sendParticles(FX.get("spark"), meet.x, meet.y + 1.2, meet.z, 20, 0.4, 0.3, 0.4, 0.3);
        playSound(SoundEvents.ANVIL_LAND, 2.5F, 1.6F); // the jaws meet with a ringing clang
        BossImpact.shake(level, meet, 16.0, 0.35F, 8);
    }

    /** Turns body, head and facing to {@code target} at once, so a blow cued now is laid out toward them. */
    void faceToward(LivingEntity target) {
        float yaw = (float) (Mth.atan2(target.getZ() - getZ(), target.getX() - getX()) * Mth.RAD_TO_DEG) - 90.0F;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    /** A blow of a string struck {@code victim}: the string won't strike them again. */
    void struck(LivingEntity victim) {
        combos.drewBlood(victim);
    }

    /** A string read clean: it stands spent {@code ticks}, steam off its mask and soot off its shoulders, to punish. */
    void spent(int ticks) {
        if (!(level() instanceof ServerLevel level)) return;
        reel(ticks);
        level.sendParticles(FX.get("steam"), getX(), getY() + 4.2, getZ(), 10, 0.3, 0.2, 0.3, 0.03);
        level.sendParticles(FX.get("soot"), getX(), getY() + 3.4, getZ(), 8, 0.9, 0.3, 0.9, 0.01);
        playSound(SoundEvents.IRON_GOLEM_STEP, 2.0F, 0.5F);
    }

    /** Server: plays a move's clip on every client, and on its part hitboxes. */
    void cue(byte cue) {
        level().broadcastEntityEvent(this, cue);
        if (shows(cue)) parts().play(CLIPS[cue - CLAP_CUE]);
    }

    /** Whether cue {@code cue}'s clip plays now: fallen, its body lies on the floor, so only its strike from there does. */
    private boolean shows(byte cue) {
        return !gait().prone() || cue == PRONE_CUE;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id >= CLAP_CUE && id <= PRONE_CUE) {
            if (shows(id)) triggerAnim("action", CLIPS[id - CLAP_CUE]);
            return;
        }
        if (id == EntityEvent.DEATH && !gait().prone()) { // fallen, it dies where it lies (Gait.fall)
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

    /** Its death clip plays out (3 s) before it goes: it dies by its own verb, a quench (KeeperDeath). */
    @Override
    protected int deathTicks() {
        return KeeperDeath.TICKS;
    }

    @Override
    protected void deathBeat(int deathTime) {
        if (level() instanceof ServerLevel level) KeeperDeath.beat(this, level, deathTime);
    }

    @Override
    protected void deathEnd(ServerLevel level) {
        KeeperDeath.end(this, level);
    }

    /**
     * Its phase turns (docs/bosses/06 § Phases): it stamps and its crucible boils over, iron spitting up out of the pot
     * and steam off the floor, heat it takes on toward white (the quench's window opens). In the Dissonant third the
     * crucible cracks, a ring of sparks round its rim. It reels through the stamp, a moment to strike it.
     */
    @Override
    protected void phaseBeat(int from, int to) {
        if (!(level() instanceof ServerLevel level)) return;
        combos.stop();
        pourLine.clear();
        cue(STAMP_CUE);
        reel(PHASE_REEL);
        Vec3 pot = position().add(0.0, 4.2, 0.0);
        level.sendParticles(FX.get("spatter"), pot.x, pot.y, pot.z, to >= 3 ? 50 : 30, 1.0, 0.6, 1.0, 0.25);
        level.sendParticles(FX.get("flare"), pot.x, pot.y, pot.z, 12, 0.6, 0.4, 0.6, 0.03);
        level.sendParticles(FX.get("steam"), getX(), getY() + 0.2, getZ(), 40, 3.0, 0.2, 3.0, 0.04);
        playSound(SoundEvents.ANVIL_USE, 3.0F, 0.4F);
        playSound(SoundEvents.LAVA_POP, 3.0F, 0.5F);
        if (to >= 3) {
            level.sendParticles(FX.get("spark"), pot.x, pot.y, pot.z, 30, 0.9, 0.3, 0.9, 0.3);
            playSound(SoundEvents.ANVIL_DESTROY, 3.0F, 0.5F); // the crucible cracks
        }
        BossImpact.shake(level, position(), 32.0, to >= 3 ? 0.7F : 0.55F, 24);
        onHeat(level, heat.pour(ThermalShock.POUR_HEAT));
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        // As the Regent's: the action controller has no blend, so each clip's frame t shows t after its cue, when the
        // server lands the blow, and the world clock keeps the idle and walk in step with the part hitboxes.
        // On a knee its arms brace and crutch, fallen they prop it up and haul it along (Gait.base).
        controllers.add(new WorldClockController<>(this, "move", 6, state -> state.setAndContinue(
                Gait.base(this, "foundry_keeper", state, IDLE, revealing() ? IDLE : WALK))));
        // Its last shin gone, it topples, lies downed and pushes itself up, under whatever its arms do after.
        controllers.add(Gait.fall(this, "foundry_keeper"));
        AnimationController<FoundryKeeperEntity> action = new AnimationController<>(this, "action", 0, state -> PlayState.STOP);
        for (String clip : CLIPS) {
            action.triggerableAnim(clip, RawAnimation.begin().thenPlay("animation.foundry_keeper." + clip));
        }
        action.triggerableAnim("death", RawAnimation.begin().thenPlayAndHold("animation.foundry_keeper.death"));
        controllers.add(BossFx.on(action)); // smoke, slopped iron and foley: boss_drafts/foundry_keeper.effects.json
        // Last, so its legs win: on its knees once a shin is lost, whatever it does above them (Kneel, #2093).
        controllers.add(Kneel.controller(this, "foundry_keeper"));
        controllers.add(Gait.legs(this, "foundry_keeper")); // fallen, its stumps lie out behind and drag
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();
        vault.fly(); // first: in the air it rides its arc whatever else happens
        tickHeat(level);
        combos.tick();
        ranged.tickRotors(level); // flung rotors fly on whatever the Keeper does
        if (heat.stands()) {
            getNavigation().stop();
            pourLine.clear();
            ranged.douse(level);
            return;
        }

        if (arena.pullHome(this)) {
            // Out of its hall: it goes home and cools.
            pourLine.clear();
            pourTimer = 0;
            ranged.douse(level);
            combos.stop();
            return;
        }

        LivingEntity target = getTarget();
        if (target == null || !target.isAlive()) {
            pourLine.clear();
            return;
        }
        reveal(); // once: the Keeper wakes to the first player it turns on, to B06

        if (phase() == 1 && getHealth() <= getMaxHealth() / 2.0F) {
            setPhase(2); // its beat: phaseBeat
        }
        if (phase() == 2 && getHealth() <= getMaxHealth() / 4.0F && Resonance.dissonant(level.getServer())) {
            setPhase(3); // the third phase: the crucible cracks and it pours in crosses
        }
        if (Resonance.hollow(level.getServer())) {
            learn(level, target);
        }

        if (gait().prone()) {
            // Fallen: no pours, torch, rotors, strings or vault, only the tongs' strike from the floor once it is up on
            // its arms. The hall still boils over (phase two).
            pourLine.clear();
            pourTimer = 0;
            ranged.douse(level);
            combos.stop();
            if (gait().risen()) strikeFromFloor(target);
            if (phase() >= 2) channel.tick(level);
            return;
        }
        if (!heat.canPour()) {
            pourLine.clear(); // brittle: the crucible is cold
            pourTimer = 0;
            ranged.douse(level);
        }
        vault.tick();
        boolean stringing = combos.running();
        if (!stringing || ranged.burning()) {
            ranged.tick(level, target); // the torch and the rotors wait out a string of blows
        }
        if (!stringing && !ranged.burning() && pourLine.isEmpty()) {
            combos.open(target); // a string starts wherever they stand: the vault reaches past the jaws
        }
        if (phase() >= 2 && !stringing) {
            channel.tick(level); // the hall joins in: the channel boils over under whoever kites it
        }
        int period = pourPeriod();
        if (!ranged.burning() && (!stringing || pourTimer >= period - POUR_TELEGRAPH)) {
            pourTimer++; // the torch and the pours share the crucible: the pour waits while the torch burns
        }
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
                level.sendParticles(FX.get("mark"), p.x, p.y + 0.05, p.z, 1, 0.2, 0.0, 0.2, 0.0);
            }
        }
        if (pourTimer >= period) {
            pour(level);
            pourTimer = 0;
        }

        if (phase() >= 2 && LIMBS.can(parts(), "cast_throw") && ++castTimer >= THROW_PERIOD && !windingUp()
                && !ranged.burning() && !stringing) {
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
                // The six spark lines: where the jets will run, a bar along each meeting its end as they go.
                double progress = heat.stateTicks() / (double) ThermalShock.BLOWOUT_TELL;
                for (int i = 0; i < BLOWOUT_LINES; i++) {
                    new GroundLane(position(), position().add(blowoutLine(i).scale(BLOWOUT_LENGTH)), BLOWOUT_HALF_WIDTH,
                            FX.get("mark")).draw(level, progress);
                }
            }
            if (heat.stateTicks() % 10 == 0) {
                playSound(SoundEvents.NOTE_BLOCK_FLUTE.value(), 3.0F, 1.0F + heat.stateTicks() / 40.0F);
            }
        } else if (heat.whiteHot()) {
            if (tickCount % 3 == 0) {
                level.sendParticles(FX.get("glint"), getX(), getY() + 2.5, getZ(), 2, 0.6, 0.6, 0.6, 0.02);
            }
            if (tickCount % 40 == 0) {
                playSound(SoundEvents.NOTE_BLOCK_FLUTE.value(), 2.0F, 1.8F); // the kettle whistle
            }
        } else if (heat.quenchable() && tickCount % 6 == 0) {
            level.sendParticles(FX.get("flare"), getX(), getY() + 2.0, getZ(), 3, 0.5, 0.8, 0.5, 0.01);
        } else if (heat.state() == ThermalShock.State.BRITTLE && tickCount % 10 == 0) {
            level.sendParticles(FX.get("soot"), getX(), getY() + 2.0, getZ(), 4, 0.5, 0.8, 0.5, 0.01);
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

    /** Heat drawn from the crucible by a move: the torch, the whirligigs. */
    void addHeat(ServerLevel level, int amount) {
        onHeat(level, heat.pour(amount));
    }

    private void onHeat(ServerLevel level, ThermalShock.Event event) {
        switch (event) {
            case WHITE_HOT -> {
                playSound(SoundEvents.FIRECHARGE_USE, 3.0F, 0.6F);
                level.sendParticles(FX.get("glint"), getX(), getY() + 2, getZ(), 30, 1, 1, 1, 0.05);
            }
            case BLOWOUT_TELL -> {
                pourLine.clear();
                combos.stop();
                blowoutYaw = yBodyRot;
                cue(BLOWOUT_CUE); // it plants and its parting lines split white, the jets leaving on the clip's 2.0 s
                playSound(SoundEvents.ANVIL_LAND, 3.0F, 0.5F);
            }
            case BLOWOUT -> blowout(level);
            case STEAMED -> {
                playSound(SoundEvents.FIRE_EXTINGUISH, 2.0F, 1.0F);
                level.sendParticles(FX.get("steam"), getX(), getY() + 1.5, getZ(), 15, 0.6, 1.0, 0.6, 0.02);
            }
            case QUENCHED -> {
                // A crack like a bell: the iron goes from white heat to cold all at once.
                pourLine.clear();
                combos.stop();
                cue(QUENCH_CUE); // it recoils and shudders through the stagger
                BossImpact.shake(level, position(), 24.0, 0.5F, 14);
                finisher().free(); // its verb lets go of anyone in its tongs (docs/bosses/finishers.md)
                playSound(SoundEvents.FIRE_EXTINGUISH, 4.0F, 0.6F);
                playSound(SoundEvents.ANVIL_DESTROY, 3.0F, 0.6F);
                level.sendParticles(FX.get("steam"), getX(), getY() + 1.5, getZ(), 80, 1.5, 1.5, 1.5, 0.05);
            }
            case BRITTLE -> playSound(SoundEvents.IRON_GOLEM_DAMAGE, 2.0F, 0.5F);
            default -> {
            }
        }
    }

    /**
     * Left white-hot, it blows out: molten iron jets along the six lines it showed for two seconds. Between two lines
     * is safe, and the gaps widen outward, so the way out is to back off along one.
     */
    private void blowout(ServerLevel level) {
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 3.0F, 0.7F);
        BossImpact.shake(level, position(), 28.0, 0.7F, 20);
        Vec3 from = position();
        for (int i = 0; i < BLOWOUT_LINES; i++) {
            Vec3 along = blowoutLine(i);
            for (double d = 0.5; d <= BLOWOUT_LENGTH; d += 0.75) {
                level.sendParticles(FX.get("spatter"), from.x + along.x * d, from.y + 0.2, from.z + along.z * d,
                        2, 0.15, 0.1, 0.15, 0.1);
                level.sendParticles(FX.get("flare"), from.x + along.x * d, from.y + 0.3, from.z + along.z * d,
                        2, 0.2, 0.3, 0.2, 0.02);
            }
        }
        for (Player player : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(BLOWOUT_LENGTH, 2.0, BLOWOUT_LENGTH),
                pl -> !pl.isCreative() && !pl.isSpectator() && onBlowoutLine(pl.position()))) {
            player.hurt(damageSources().mobAttack(this), 14.0F);
            player.igniteForSeconds(3.0F);
        }
    }

    /** The blowout's line {@code i}, a flat unit direction: six of them 60 degrees apart from its facing as it planted. */
    private Vec3 blowoutLine(int i) {
        return Vec3.directionFromRotation(0.0F, blowoutYaw + i * (360.0F / BLOWOUT_LINES));
    }

    /** Whether {@code at} stands on one of the blowout's lines: within its half width of one, out to its length. */
    boolean onBlowoutLine(Vec3 at) {
        double dx = at.x - getX();
        double dz = at.z - getZ();
        for (int i = 0; i < BLOWOUT_LINES; i++) {
            Vec3 along = blowoutLine(i);
            double t = Mth.clamp(dx * along.x + dz * along.z, 0.0, BLOWOUT_LENGTH);
            if (Mth.square(dx - along.x * t) + Mth.square(dz - along.z * t) <= BLOWOUT_HALF_WIDTH * BLOWOUT_HALF_WIDTH) {
                return true;
            }
        }
        return false;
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
        BossImpact.shake(level, pourLine.get(pourLine.size() / 2), 16.0, 0.3F, 8);
        onHeat(level, heat.pour(ThermalShock.POUR_HEAT));
        float damage = phase() == 1 ? 9.0F : 12.0F; // the third phase adds lines, not damage
        for (Vec3 p : pourLine) {
            level.sendParticles(FX.get("spatter"), p.x, p.y + 0.2, p.z, 3, 0.2, 0.0, 0.2, 0.12);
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
     * moved, it plans a pool under their feet for the next pour; if they've kept more than 10 blocks off for
     * three seconds, its Tong Vault comes due at once (a marked leap, never an untold one: {@link KeeperVault}).
     */
    private void learn(ServerLevel level, LivingEntity target) {
        if (distanceToSqr(target) > 10.0 * 10.0) {
            if (++farTicks >= 60) {
                farTicks = 0;
                vault.due();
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
                || !LIMBS.can(parts(), "cast_throw")) {
            return;
        }
        Vec3 from = parts().boneAt(CLIPS[THROW_CUE - CLAP_CUE], THROW_RELEASE, "left_tongs");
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
        ranged.clear();
        vault.touchDown(); // killed in the air, it falls
        combos.stop();
        if (level() instanceof ServerLevel server) {
            FoundryData town = FoundryData.get(server.getServer());
            town.setFlag(FLAG);
            com.cybersicilian.exile_frontier.foundry.KeepersHallCools.begin(server.getServer()); // its hall goes cold (#1893)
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
                        // The captive's own going, not the Keeper's matter: vanilla's poof.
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
        vault.touchDown(); // saved mid-vault: back under gravity (the arc is not saved)
        heat.load(tag.getInt("Heat"), tag.getInt("HeatState"), tag.getInt("HeatTicks"));
    }
}
