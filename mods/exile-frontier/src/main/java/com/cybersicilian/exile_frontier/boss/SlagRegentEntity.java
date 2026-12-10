package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile.rules.boss.Draught;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.fx.BossParticles;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.boss.parts.BossPartEntity;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.Gait;
import com.cybersicilian.exile_frontier.boss.parts.Kneel;
import com.cybersicilian.exile_frontier.boss.parts.Limbs;
import com.cybersicilian.exile_frontier.boss.parts.PartedBoss;
import com.cybersicilian.exile_frontier.boss.parts.WorldClockController;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The Slag Regent, rung 5's Nether-side boss: the slag-forged overseer the old artificer order set over the
 * Nether forges they dug the Foundry to reach. Called with a Kindled Crucible in the Nether under the Foundry.
 *
 * <p>Phase one: it walks you down slowly and hits very hard, and every few seconds it stamps out a slag wave.
 * The wave is warned for a second (a ring of flame at its feet, with two gaps in it), then a ring of magma rolls
 * outward along the floor. Anyone still on the ground when it reaches them is burned; jump it, or step through
 * a gap. Keep just past its maul and it punches the maul out on the lazy tongs in its forearm: two jabs and a
 * bonk down a marked lane, about 8 blocks ({@link RegentPummel}); keep further off and it leaps at you, its maul coming
 * down in a ring marked on the floor ({@link RegentLeap}). Every ten seconds its organ of flue stacks lobs a jet of fire
 * from each stack that draws, onto rings marked round everyone in reach ({@link RegentOrgan}): a choked stack has no jet
 * to throw. Phase two (half health): it sheds its slag crust
 * (much less armour, much faster) and starts lobbing
 * molten globs that leave its slag on the floor for a few seconds ({@link RegentSlag}). It won't leave its forge;
 * drag it more than 32 blocks and it walks back and cools, healing a little. Its death sets {@code boss/slag_regent}.
 *
 * <p>Its lever is its draught ({@link RegentDraught}, #1130): it breathes through flue stacks, and takes only a third of
 * each hit while all of them draw. <b>A flue is choked when its top has no open air</b>, so a shut damper, a block or
 * a sail over the stack, redstone or a contraption all count. Choke them all and it gutters, taking double, until a
 * backdraft blows them open; it stokes a choked flue open every fifteen seconds.
 *
 * <p>In a Dissonant world ({@link Resonance}) a third phase starts at a quarter health: waves come in pairs, one
 * from the Regent and one from behind you. In a Hollow world it learns to answer pillaring: anyone who keeps more
 * than 3 blocks above it for three seconds has a column of magma erupt under them.
 *
 * <p>Its look is a GeckoLib model ({@code geo/entity/slag_regent.geo.json}, {@code SlagRegentGeoModel}) driven from
 * here so every client sees a move on the same tick: each attack and draught turn is an entity event (the
 * {@code *_CUE} ids) that triggers its clip on the "action" controller ({@link #CLIPS}), the server plays the same clip
 * on its part hitboxes ({@link BossParts#play}), and {@link #DRAWING} syncs which flues draw, so the crown's dampers
 * stand open or lie shut with the court's. Its reveal plays the summon clip on B07's beat (docs/score-and-scenes.md).
 */
public class SlagRegentEntity extends PartedBoss implements GeoEntity {
    /** The Regent's own particles (boss_particles/slag_regent.json). */
    private static final BossParticles.Set FX = BossParticles.of("slag_regent");
    public static final String FLAG = "boss/slag_regent";
    /** Which of the (up to four) flues draw, a bit each; the crown's outer flaps follow it. */
    private static final EntityDataAccessor<Integer> DRAWING =
            SynchedEntityData.defineId(SlagRegentEntity.class, EntityDataSerializers.INT);
    public static final byte SLAM_CUE = 70;
    public static final byte STAMP_CUE = 71;
    public static final byte FLING_CUE = 72;
    public static final byte STOKE_CUE = 73;
    public static final byte GUTTER_CUE = 74;
    public static final byte SHED_CUE = 75;
    public static final byte BACKDRAFT_CUE = 76;
    public static final byte SUMMON_CUE = 77;
    /** The accordion fist's two jabs and bonk ({@link RegentPummel}). */
    public static final byte PUMMEL_CUE = 78;
    /** The jump smash's crouch, leap and landing ({@link RegentLeap}). */
    public static final byte LEAP_CUE = 79;
    /** The Flue Barrage: its organ of stacks lobs jets of fire in a run ({@link RegentOrgan}). */
    public static final byte ORGAN_CUE = 80;
    /** On its knees, both fists into the floor ({@link Kneel}): its slam, and the stamp that starts a wave. */
    public static final byte KNEEL_CUE = 81;
    /**
     * Fallen on its face (both shins gone, {@link Gait}): the maul raised off the floor and brought down far ahead of it,
     * its blow and the stamp that starts a wave.
     */
    public static final byte PRONE_CUE = 82;
    /**
     * Ticks from a blow's cue to its landing, each its clip's impact frame (tools/textures/boss_drafts/
     * slag_regent.choreo.json): the maul strikes at 0.95 s, the ladle lets go at 0.6 s.
     */
    static final int SLAM_IMPACT = 19;
    static final int FLING_RELEASE = 12;
    /**
     * Everyone this near where the maul's head comes down is hit. The spot is the head's on the slam clip's impact
     * frame ({@link BossParts#boneAt}), so the blow lands where the model draws it; {@code SLAM_REACH} before the
     * Regent stands in until its hitboxes are built.
     */
    private static final double SLAM_RADIUS = 2.6;
    private static final double SLAM_REACH = 2.9;
    /** Each cue's clip ({@code animation.slag_regent.<clip>}), by cue id less {@link #SLAM_CUE}. */
    private static final String[] CLIPS = {"maul_slam", "stamp", "ladle_fling", "stoke_call", "gutter", "shed",
            "backdraft", "summon", RegentPummel.CLIP, RegentLeap.CLIP, RegentOrgan.CLIP, Kneel.STRIKE, Gait.STRIKE};
    /** The summon clip's length in ticks (16 beats of B07 at 136 bpm); a shorter reveal plays the stoke call. */
    private static final int SUMMON_TICKS = 141;
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.slag_regent.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.slag_regent.walk");
    /** The ladle's slag: bubbles swell and pop, drips stretch and fall, on bones no other clip keys. */
    private static final RawAnimation SLAG = RawAnimation.begin().thenLoop("animation.slag_regent.slag");
    private static final RawAnimation BREATHE = RawAnimation.begin().thenLoop("animation.slag_regent.breathe");
    /** A stamp's slam lands as its wave starts rolling: the tell is the raise. */
    public static final int STAMP_LANDS = 20;
    public static final int OUTER_FLUES = 4;

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    /** Client: each crown flap's open share (outer flues 0-3, the centre 4), this tick and last, eased to DRAWING. */
    private final float[] flaps = {1, 1, 1, 1, 1};
    private final float[] flapsBefore = {1, 1, 1, 1, 1};
    /** Client: the tick each cue last arrived (by id - SLAM_CUE), for effects that land partway through a move. */
    private final int[] cueTicks = new int[CLIPS.length];
    private static final double LEASH = 32.0;

    private static final double CRUST_ARMOR = 18.0;
    private static final double SHED_ARMOR = 4.0;
    private static final double CRUST_SPEED = 0.2;
    private static final double SHED_SPEED = 0.3;

    private static final int WAVE_PERIOD = 130;
    private static final int WAVE_PERIOD_SHED = 100;
    private static final int WAVE_TELEGRAPH = 20;
    private static final double WAVE_SPEED = 0.45;
    private static final double WAVE_MAX = 16.0;
    /** Half the width of each gap in a wave, in degrees. */
    private static final double GAP_HALF_DEGREES = 14.0;

    private static final int GLOB_PERIOD = 50;
    /** How long it keeps track of slag a glob or jet laid (about how long it stays hot), in ticks. */
    static final int GLOB_FIRE_TICKS = 110;

    private static final int HOLLOW_ABOVE_TICKS = 60;
    private static final int ERUPT_WARNING = 10;

    private final BossArena arena = new BossArena(LEASH);
    private final RegentDraught draught = new RegentDraught();
    private final RegentPummel pummel = new RegentPummel(this);
    private final RegentLeap leap = new RegentLeap(this, arena);
    private final RegentOrgan organ = new RegentOrgan(this, arena);
    /** What it breaks and its passives (docs/bosses/wreck-and-passives.md). */
    private final RegentWreck wrecker = new RegentWreck(this);
    private int waveTimer;
    private final List<Wave> waves = new ArrayList<>();
    private int globTimer;
    /**
     * Slag and fire the globs left, and the game time each one goes ({@link FightBlocks.Laid}): in time only fire is put
     * out (slag cools on its own); when the fight ends early, slag is crusted over too.
     */
    private final FightBlocks.Laid fires = new FightBlocks.Laid((level, pos, early) -> {
        if (level.getBlockState(pos).is(BlockTags.FIRE)) level.removeBlock(pos, false);
        else if (early) RegentSlag.quench(level, pos);
    });
    /** Hollow: how long each player has kept above the Regent, and the eruptions on their way. */
    private final Map<UUID, Integer> aboveTicks = new HashMap<>();
    private final List<Eruption> eruptions = new ArrayList<>();

    /** One slag wave: a ring rolling out from {@code origin}, open at two angles. */
    private static final class Wave {
        final Vec3 origin;
        final double gapA;
        final double gapB;
        int telegraph = WAVE_TELEGRAPH;
        double radius = 1.0;
        final Set<UUID> hit = new HashSet<>();

        Wave(Vec3 origin, double gapA, double gapB) {
            this.origin = origin;
            this.gapA = gapA;
            this.gapB = gapB;
        }

        boolean inGap(double degrees) {
            return Math.abs(Mth.wrapDegrees(degrees - gapA)) < GAP_HALF_DEGREES
                    || Math.abs(Mth.wrapDegrees(degrees - gapB)) < GAP_HALF_DEGREES;
        }
    }

    /** Hollow: a column of magma about to erupt at (x, z). */
    private static final class Eruption {
        final double x;
        final double z;
        final double top;
        int ticks = ERUPT_WARNING;

        Eruption(double x, double z, double top) {
            this.x = x;
            this.z = z;
            this.top = top;
        }
    }

    // Parts (BossParts): Monster Expansion's part hitboxes on the model's bones (Ian, 2026-12-03; #890).
    /**
     * Its body as hitboxes: the visor a weak spot; four slag plates that crack and break, letting only 0.6 of a blow
     * through while whole (the half-health shed breaks any left); the star coal behind the chest plate, a weak spot
     * once that plate is gone; the maul, whose clinker head breaks off and spills Cinderite, leaving the slam a short
     * blow of its forearm's stump and ending the pummel; the ladle, which breaks away, pours its slag and ends the fling.
     */
    /** Each shin's health, as a share of its own, and how much slower each lost one leaves it. */
    private static final float LEG_SHARE = 0.06F, LEG_SLOW = 0.4F;
    private static final BossParts.Spec PARTS = new BossParts.Spec(
            ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "slag_regent"), 1.0F,
            List.of(BossParts.Hitbox.of("head"), BossParts.Hitbox.of("plate_chest", "plate_chest", "core"),
                    BossParts.Hitbox.of("plate_back"), BossParts.Hitbox.of("plate_left"),
                    BossParts.Hitbox.of("plate_right"), BossParts.Hitbox.of("maul"), BossParts.Hitbox.of("ladle"),
                    BossParts.Hitbox.of("left_shin"), BossParts.Hitbox.of("right_shin")),
            List.of(BossParts.Zone.weak("head", 1.25F), BossParts.Zone.weak("core", 2.0F),
                    BossParts.Zone.breaks("plate_chest", 0.6F, 0.06F, 1.0F),
                    BossParts.Zone.breaks("plate_back", 0.6F, 0.06F, 1.0F),
                    BossParts.Zone.breaks("plate_left", 0.6F, 0.04F, 1.0F),
                    BossParts.Zone.breaks("plate_right", 0.6F, 0.04F, 1.0F),
                    BossParts.Zone.breaks("maul", 0.8F, 0.08F, 0.0F),
                    BossParts.Zone.breaks("ladle", 1.0F, 0.05F, 0.0F),
                    BossParts.Zone.breaks("left_shin", 0.8F, LEG_SHARE, 0.0F),
                    BossParts.Zone.breaks("right_shin", 0.8F, LEG_SHARE, 0.0F)),
            Blocks.BLACKSTONE.defaultBlockState(), SoundEvents.STONE_BREAK, SoundEvents.DECORATED_POT_SHATTER);
    /**
     * What its limbs make (Limbs): the maul is the pummel's fist; the ladle flings; a shin broken at the knee brings it
     * to its knees (Kneel, #2093), where it can't leap, and its slam and stamp become the kneel strike; both lost, it
     * topples onto its face and crawls on its arms (Gait), with only the strike from the floor left to it.
     */
    static final Limbs LIMBS = Limbs.declare(PARTS.model(), Limbs.builder()
            .held("maul", "pummel")
            .held("ladle", "ladle_fling")
            .kneels(LEG_SLOW, "left_shin", "right_shin", RegentLeap.CLIP)
            .falls()
            .build());
    /** Its blow from its knees: both fists, maul and ladle, into the floor just before them. */
    private static final Kneel.Strike KNEEL_STRIKE = new Kneel.Strike(2.4, 2.2, 0.8F);
    /** Its blow from the floor ({@link #strikeFromFloor}): the maul brought down far ahead of its fallen body. */
    private static final Kneel.Strike PRONE_STRIKE = new Kneel.Strike(3.6, 2.2, 0.8F);
    /**
     * With its maul broken, the slam lands this share of the way out to where the maul would have, in a ring this much
     * smaller, and this much weaker. The jump smash ({@link RegentLeap}) comes down from the stump the same way.
     */
    static final double STUMP_REACH = 0.55, STUMP_RING = 0.6;
    static final float STUMP_DAMAGE = 0.6F;
    /** The slag crust, as plates; the shed breaks them all. */
    private static final List<String> PLATES = List.of("plate_chest", "plate_back", "plate_left", "plate_right");
    /** Cinderite the maul's head spills when it breaks off. */
    private static final int MAUL_SPILL = 2;

    @Override
    protected BossParts.Spec partSpec() {
        return PARTS;
    }

    /** Molten iron shows through every break; the maul spills Cinderite; the broken ladle pours its slag out. */
    @Override
    protected void onPartBroken(String zone, Vec3 at, @org.jetbrains.annotations.Nullable DamageSource source) {
        if (!(level() instanceof ServerLevel level)) return;
        level.sendParticles(FX.get("spatter"), at.x, at.y, at.z, 10, 0.4, 0.4, 0.4, 0.0);
        if (zone.equals("maul")) {
            ItemEntity spill = new ItemEntity(level, at.x, at.y, at.z, new ItemStack(FrontierRegistries.CINDERITE_INGOT.get(), MAUL_SPILL));
            spill.setDefaultPickUpDelay();
            level.addFreshEntity(spill);
        } else if (zone.equals("ladle")) {
            for (int i = 0; i < 3; i++) { // the slag in the bowl falls as globs and burns where it lands
                MoltenGlobProjectile glob = new MoltenGlobProjectile(level, this);
                glob.setPos(at.x, at.y, at.z);
                glob.shoot(random.nextGaussian() * 0.3, -0.2, random.nextGaussian() * 0.3, 0.3F, 0.0F);
                level.addFreshEntity(glob);
            }
            level.playSound(null, at.x, at.y, at.z, SoundEvents.LAVA_EXTINGUISH, getSoundSource(), 2.0F, 0.6F);
        }
    }
    // End of Parts.

    public SlagRegentEntity(EntityType<? extends SlagRegentEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_12, 34.0);
        Arrays.fill(cueTicks, -1000);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DRAWING, (1 << OUTER_FLUES) - 1);
    }

    /** Whether outer flue {@code index} draws, as last synced. */
    public boolean draws(int index) {
        return (entityData.get(DRAWING) & (1 << index)) != 0;
    }

    /** How many outer flues draw, as last synced. */
    public int drawing() {
        return Integer.bitCount(entityData.get(DRAWING));
    }

    /** Client: how far crown flap {@code index} stands open (outer 0-3, centre 4), 0 shut to 1 open. */
    public float flap(int index, float partialTick) {
        return Mth.lerp(partialTick, flapsBefore[index], flaps[index]);
    }

    /**
     * How near the shed: 0 at full health, 1 at half, when the crust comes off. The plates breathe faster and their
     * seams run hotter as it rises ({@link #registerControllers}, SlagRegentGeoModel).
     */
    public float strain() {
        return Mth.clamp(2.0F * (1.0F - getHealth() / getMaxHealth()), 0.0F, 1.0F);
    }

    /** Client: ticks since cue {@code cue} last arrived, or a large number. */
    public int sinceCue(byte cue) {
        return tickCount - cueTicks[cue - SLAM_CUE];
    }

    /** Server: plays a move's clip on every client, and on its part hitboxes. */
    void cue(byte cue) {
        level().broadcastEntityEvent(this, cue);
        if (shows(cue)) parts().play(CLIPS[cue - SLAM_CUE]);
    }

    /**
     * Whether cue {@code cue}'s clip plays now: fallen, its body lies on the floor, so only its strike from there does
     * (a gutter or shed still happens, and its effects, but its arms keep propping it up).
     */
    private boolean shows(byte cue) {
        return !gait().prone() || cue == PRONE_CUE;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id >= SLAM_CUE && id <= PRONE_CUE) {
            if (shows(id)) triggerAnim("action", CLIPS[id - SLAM_CUE]);
            cueTicks[id - SLAM_CUE] = tickCount;
            return;
        }
        if (id == EntityEvent.DEATH && !gait().prone()) { // fallen, it dies where it lies (Gait.fall)
            triggerAnim("action", "death");
        }
        super.handleEntityEvent(id);
    }

    /** The reveal: the summon clip when the scene plays whole, the stoke call when it is short. */
    @Override
    protected void onReveal(int ticks) {
        cue(ticks >= SUMMON_TICKS ? SUMMON_CUE : STOKE_CUE);
    }

    @Override
    public boolean playSummon() {
        handleEntityEvent(SUMMON_CUE);
        return true;
    }

    @Override
    protected String musicTrack() {
        return "B07";
    }

    /**
     * Its death lasts this long: the death clip (2.2 s) plays out, it hangs slumped while the slag in it sets, then it
     * cracks apart ({@link #deathEnd}).
     */
    @Override
    protected int deathTicks() {
        return DEATH_TICKS;
    }

    private static final int DEATH_TICKS = 76;
    /** When the death clip has it slumped. */
    static final int SLUMPED = 44;
    /** The shed clip's length: it stands through it. */
    private static final int SHED_TICKS = 18;

    /**
     * Its phase beats. The shed (2): the crust bursts off as it roars, the court shakes and it stands through the shed
     * clip. Its core splitting (3): it calls (the stoke call's clip) under a sharper, longer jolt.
     */
    @Override
    protected void phaseBeat(int from, int to) {
        if (!(level() instanceof ServerLevel level)) return;
        if (to >= 3) cue(STOKE_CUE);
        reel(to >= 3 ? 30 : SHED_TICKS);
        BossImpact.shake(level, position(), 36.0, to >= 3 ? 0.85F : 0.7F, to >= 3 ? 30 : 26);
        playSound(BossSound.event("entity.slag_regent.phase_roar"), 4.0F, to >= 3 ? 0.4F : 0.5F);
    }

    /**
     * Its death, beat by beat: the organ wheezes out stack by stack along its run, a puff of soot and a falling hiss
     * each; the slag in its body sets, fuming, its last cinders going out and its seams going dark
     * ({@code SlagRegentGeoModel}); slumped, its crust ticks and cracks.
     */
    @Override
    protected void deathBeat(int deathTime) {
        if (!(level() instanceof ServerLevel level)) return;
        int stack = (deathTime - 4) / 5;
        if (deathTime >= 4 && (deathTime - 4) % 5 == 0 && stack < RegentOrgan.RUN.length) {
            Vec3 m = organ.mouth(stack);
            level.sendParticles(FX.get("soot"), m.x, m.y, m.z, 6, 0.15, 0.2, 0.15, 0.02);
            level.sendParticles(FX.get("cinder"), m.x, m.y, m.z, 3, 0.1, 0.1, 0.1, 0.01);
            BossSound.play(level, m.x, m.y, m.z, "entity.slag_regent.organ_wheeze", getSoundSource(), 1.2F,
                    1.1F - stack * 0.15F);
        }
        AABB body = getBoundingBox();
        if (deathTime > 16 && deathTime % 3 == 0) { // the slag in it sets
            level.sendParticles(FX.get("fume"), getX(), body.minY + body.getYsize() * 0.6, getZ(), 3, 0.5, 0.6, 0.5, 0.01);
            if (deathTime < SLUMPED) {
                level.sendParticles(FX.get("cinder"), getX(), body.minY + body.getYsize() * 0.5, getZ(), 2, 0.5, 0.5, 0.5, 0.01);
            }
        }
        if (deathTime >= SLUMPED && deathTime % 8 == 0) { // its crust ticks and cracks as it cools
            level.sendParticles(FX.get("clinker"), getX(), body.minY + body.getYsize() * 0.5, getZ(), 6, 0.6, 0.8, 0.6, 0.05);
            BossSound.play(this, "entity.slag_regent.crust_crack", 1.5F, 0.5F + random.nextFloat() * 0.2F);
            BossImpact.shake(level, position(), 16.0, 0.12F, 6);
        }
    }

    /** It cracks apart: the set crust bursts off in clinker over the last of the molten iron in it, and the forge shakes. */
    @Override
    protected void deathEnd(ServerLevel level) {
        AABB body = getBoundingBox();
        Vec3 c = body.getCenter();
        level.sendParticles(FX.get("blast"), c.x, c.y, c.z, 1, 0.0, 0.0, 0.0, 0.0);
        level.sendParticles(FX.get("clinker"), c.x, c.y, c.z, 60, 0.8, 1.2, 0.8, 0.2);
        level.sendParticles(FX.get("spatter"), c.x, c.y, c.z, 24, 0.6, 1.0, 0.6, 0.15);
        level.sendParticles(FX.get("soot"), c.x, c.y, c.z, 16, 0.8, 1.2, 0.8, 0.03);
        level.sendParticles(FX.get("ash"), c.x, body.maxY, c.z, 40, 1.2, 0.5, 1.2, 0.01);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.DECORATED_POT_SHATTER, getSoundSource(), 2.5F, 0.5F);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.ANVIL_DESTROY, getSoundSource(), 2.0F, 0.5F);
        level.playSound(null, c.x, c.y, c.z, SoundEvents.LAVA_EXTINGUISH, getSoundSource(), 2.0F, 0.5F);
        BossImpact.shake(level, c, 40.0, 0.9F, 32);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        // A triggered clip blends in over its controller's transition before it starts, so the action controller has
        // none: each clip's frame t shows t after its cue, when the server lands the blow (docs/bosses/README.md).
        // The world clock keeps the idle and walk in step with the part hitboxes the server poses (boss/parts).
        // Carried through the air by a leap, it doesn't stride.
        // On a knee its arms brace and crutch, fallen they prop it up and haul it along (Gait.base).
        controllers.add(new WorldClockController<>(this, "move", 6, state -> state.setAndContinue(Gait.base(this,
                "slag_regent", state, IDLE, revealing() || sinceCue(LEAP_CUE) < RegentLeap.LENGTH ? IDLE : WALK))));
        // Its last shin gone, it topples, lies downed and pushes itself up, under whatever its arms do after.
        controllers.add(Gait.fall(this, "slag_regent"));
        AnimationController<SlagRegentEntity> action = new AnimationController<>(this, "action", 0, state -> PlayState.STOP);
        for (String clip : CLIPS) {
            action.triggerableAnim(clip, RawAnimation.begin().thenPlay("animation.slag_regent." + clip));
        }
        action.triggerableAnim("death", RawAnimation.begin().thenPlayAndHold("animation.slag_regent.death"));
        controllers.add(BossFx.on(action)); // each clip's embers, smoke and foley: boss_drafts/slag_regent.effects.json
        // The slag in the ladle bubbles and drips whatever the Regent does (the ladle itself hangs in every clip),
        // spitting a glob at each burst and letting its drips fall (the slag clip's effects).
        controllers.add(BossFx.on(new WorldClockController<>(this, "slag", 0, state -> state.setAndContinue(SLAG))));
        // The crust breathes: each plate swells off the body and the magma seam under it flares (Ian, 2026-12-03: "the
        // slag regent's plates should breathe and pulse with magma"), up to twice as fast as the shed nears.
        controllers.add(new AnimationController<>(this, "breathe", 0, state -> state.setAndContinue(BREATHE))
                .setAnimationSpeedHandler(regent -> 1.0 + regent.strain()));
        // Last, so its legs win: on its knees once a shin is lost, whatever it does above them (Kneel, #2093).
        controllers.add(Kneel.controller(this, "slag_regent"));
        controllers.add(Gait.legs(this, "slag_regent")); // fallen, its stumps lie out behind and drag
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            boolean guttering = sinceCue(GUTTER_CUE) < Draught.GUTTER_TICKS;
            for (int i = 0; i < flaps.length; i++) {
                boolean open = !isDeadOrDying() && !guttering && (i < OUTER_FLUES ? draws(i) : drawing() > 0);
                flapsBefore[i] = flaps[i];
                // A damper bangs open fast and swings shut slower, so a choke reads as a choke.
                flaps[i] = Mth.approach(flaps[i], open ? 1.0F : 0.0F, open ? 0.25F : 0.1F);
            }
        }
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState state) {
        if (gait().prone()) return; // it drags itself, and the haul has its own sound (Gait)
        playSound(SoundEvents.IRON_GOLEM_STEP, 2.0F, 0.45F);
        playSound(SoundEvents.ANVIL_LAND, 0.35F, 0.4F);
    }

    /** Solo max health 2400: the low end of its act's boss window in docs/progression/balance/yardstick.md (solo, 3-6 minutes at 40% uptime; Ian, 2026-12-06), before party scaling. */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 2400.0)
                .add(Attributes.ARMOR, CRUST_ARMOR)
                .add(Attributes.ARMOR_TOUGHNESS, 6.0)
                .add(Attributes.ATTACK_DAMAGE, 16.0)
                .add(Attributes.ATTACK_KNOCKBACK, 2.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, CRUST_SPEED)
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

    /** The flue stacks it breathes through. */
    public RegentFlues flues() {
        return draught.flues();
    }

    /** Its craters, breaches and passives. */
    RegentWreck wrecker() {
        return wrecker;
    }

    @Override
    protected List<com.cybersicilian.exile_frontier.boss.passive.Passive> passiveList() {
        return wrecker.passives();
    }

    /** Whether it stands guttering or drawing breath, when it swings at nobody. */
    boolean stands() {
        return draught.stands();
    }

    /** The accordion fist, for tests. */
    RegentPummel pummel() {
        return pummel;
    }

    /** The jump smash, for tests. */
    RegentLeap leap() {
        return leap;
    }

    /** The Flue Barrage, for tests. */
    RegentOrgan organ() {
        return organ;
    }

    /** The draught rule, for tests. */
    Draught draught() {
        return draught.rule();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return super.hurt(source, (float) (amount * draught.damageTaken()));
    }

    /** Guttering, drawing breath or mid-leap, it doesn't reach for anyone. */
    @Override
    protected boolean canFinish() {
        return super.canFinish() && !draught.stands() && !leap.busy(level().getGameTime());
    }

    /**
     * The melee goal's swing starts the slam: the maul goes up now and comes down {@link #SLAM_IMPACT} ticks later where
     * the model's maul head lands, the Regent facing as it did at the swing, so whoever reads the wind-up can step out
     * from under it.
     */
    @Override
    public boolean doHurtTarget(Entity target) {
        if (draught.stands() || windingUp()) {
            return false; // guttering or drawing breath, it swings at nobody
        }
        if (gait().prone()) return strikeFromFloor(target);
        if (Kneel.kneeling(this)) {
            if (!KNEEL_STRIKE.reaches(this, target)) return false;
            Kneel.face(this, target);
            Vec3 at = KNEEL_STRIKE.at(this);
            cue(KNEEL_CUE);
            windup(Kneel.TELL, new GroundMark(at, KNEEL_STRIKE.radius(), FX.get("slagfire")),
                    () -> Kneel.lands(this, KNEEL_STRIKE, at, FX.get("clinker")));
            return true;
        }
        Vec3 head = parts().boneAt(CLIPS[0], SLAM_IMPACT, "maul");
        Vec3 maul = head != null ? new Vec3(head.x, getY(), head.z)
                : position().add(Vec3.directionFromRotation(0.0F, yBodyRot).scale(SLAM_REACH));
        boolean stump = parts().broken("maul"); // no maul: its forearm's stump comes down, short of where the maul fell
        Vec3 at = stump ? position().add(maul.subtract(position()).scale(STUMP_REACH)) : maul;
        double radius = stump ? SLAM_RADIUS * STUMP_RING : SLAM_RADIUS;
        cue(SLAM_CUE);
        windup(SLAM_IMPACT, new GroundMark(at, radius, FX.get("slagfire")), () -> slamLands(at, radius));
        return true;
    }

    /** Fallen, up on its arms: the maul (or its stump) brought down from the floor on whoever lies before it. */
    private boolean strikeFromFloor(Entity target) {
        return !draught.stands() && strikeFromFloor(target, "maul", PRONE_STRIKE, () -> cue(PRONE_CUE),
                FX.get("slagfire"), FX.get("clinker"));
    }

    /** Where its body will land, marked from the break: its own fire on the floor, not stone dust. */
    @Override
    protected ParticleOptions fallTell() {
        return FX.get("slagfire");
    }

    /**
     * The maul (or, broken, its forearm's stump) strikes the ground: everyone within the marked ring is hit and thrown
     * back from the Regent; the stump's ring is smaller and its blow weaker.
     */
    private void slamLands(Vec3 at, double radius) {
        if (!(level() instanceof ServerLevel level) || draught.stands()) {
            return;
        }
        float damage = (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * (radius < SLAM_RADIUS ? STUMP_DAMAGE : 1.0F);
        AABB blow = new AABB(at, at).inflate(radius, 2.0, radius);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, blow, e -> e != this && e.isAlive()
                && !(e instanceof BossPartEntity) && !(e instanceof Player p && (p.isCreative() || p.isSpectator()))
                && Mth.square(e.getX() - at.x) + Mth.square(e.getZ() - at.z) <= radius * radius)) {
            if (e.hurt(BossDamage.blow(this, "slag_regent_slam"), damage)) {
                Vec3 push = new Vec3(e.getX() - getX(), 0.0, e.getZ() - getZ()).normalize().scale(0.9);
                e.push(push.x, 0.35, push.z);
                e.hurtMarked = true;
                BossImpact.hitStop(this, e, radius < SLAM_RADIUS ? 2 : 4);
            }
        }
        BossImpact.shake(level, at, 16.0, radius < SLAM_RADIUS ? 0.25F : 0.45F, 12);
        wrecker.dent(level, at, radius); // the maul bites into the floor
        level.sendParticles(FX.get("clinker"),
                at.x, at.y + 0.2, at.z, 40, 1.2, 0.1, 1.2, 0.15);
        level.sendParticles(FX.get("spatter"), at.x, at.y + 0.2, at.z, 8, 0.8, 0.1, 0.8, 0.0);
        playSound(SoundEvents.ANVIL_LAND, 2.0F, 0.5F);
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 1.2F, 0.7F);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ServerLevel level = (ServerLevel) level();
        leap.fly(); // a leap in the air comes down whatever else happens this tick
        if (tickCount % 10 == 0) {
            putOutFires(level, false);
        }
        switch (draught.tick(this, level)) {
            case GUTTER -> {
                cue(GUTTER_CUE);
                finisher().free(); // choked, it drops whoever it holds (docs/bosses/finishers.md)
            }
            case BACKDRAFT_TELL -> cue(BACKDRAFT_CUE);
            case STOKE_TELL -> cue(STOKE_CUE);
            default -> {
            }
        }
        entityData.set(DRAWING, draught.openMask());
        if (draught.stands()) {
            getNavigation().stop();
            waves.clear();
            return;
        }

        if (arena.pullHome(this)) {
            // Out of its forge: it goes home, throws its dampers open and cools.
            if (tickCount % 20 == 0) {
                draught.openAll(level);
            }
            waves.clear();
            eruptions.clear();
            aboveTicks.clear();
            waveTimer = 0;
            return;
        }

        LivingEntity target = getTarget();
        if (target == null || !target.isAlive()) {
            waves.clear();
            eruptions.clear();
            return;
        }

        if (phase() == 1 && getHealth() <= getMaxHealth() / 2.0F) {
            setPhase(2);
            shedCrust();
            cue(SHED_CUE);
            playSound(SoundEvents.LAVA_EXTINGUISH, 3.0F, 0.4F);
            level.sendParticles(FX.get("clinker"),
                    getX(), getY() + 2, getZ(), 80, 1, 1.2, 1, 0.2);
            level.sendParticles(FX.get("spatter"), getX(), getY() + 2, getZ(), 30, 1, 1, 1, 0.1);
        }
        if (phase() == 2 && getHealth() <= getMaxHealth() / 4.0F && Resonance.dissonant(level.getServer())) {
            // The third phase: its core splits and every wave has a twin.
            setPhase(3);
            playSound(SoundEvents.ANVIL_DESTROY, 3.0F, 0.5F);
            level.sendParticles(FX.get("spatter"), getX(), getY() + 2, getZ(), 50, 1.5, 1, 1.5, 0.15);
        }

        // The accordion fist answers anyone just past the slam, the jump smash anyone further off, and the organ lobs fire
        // at everyone in reach; while any of them plays, the waves and globs wait their turn.
        // Fallen, it has only the strike from the floor (and the wave it starts) until it dies; down on its face before
        // it has pushed itself up, nothing at all.
        boolean prone = gait().prone();
        if (prone && !gait().risen()) return;
        if (prone) strikeFromFloor(target);
        else {
            pummel.tick(level, target);
            leap.tick(level, target);
            organ.tick(level, target);
        }
        long now = level.getGameTime();
        boolean busy = pummel.busy(now) || leap.busy(now) || organ.busy(now) || prone && windingUp();
        if (!busy) waveTimer++;
        int period = phase() == 1 ? WAVE_PERIOD : WAVE_PERIOD_SHED;
        if (!busy && waveTimer >= period - WAVE_TELEGRAPH && waves.isEmpty()) {
            planWaves(target);
            waveTimer = 0;
        }
        tickWaves(level);

        if (phase() >= 2 && !busy && LIMBS.can(parts(), "ladle_fling") && ++globTimer >= GLOB_PERIOD) {
            globTimer = 0;
            fling(level, target);
        }

        if (Resonance.hollow(level.getServer())) {
            watchAbove(level);
        }
        tickEruptions(level);
    }

    /** Phase two: the slag crust falls away. Less armour, more speed. */
    private void shedCrust() {
        for (String plate : PLATES) parts().shatter(plate, tickCount == 0); // quiet when loading a shed Regent
        AttributeInstance armor = getAttribute(Attributes.ARMOR);
        if (armor != null) {
            armor.setBaseValue(SHED_ARMOR);
        }
        AttributeInstance speed = getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.setBaseValue(SHED_SPEED);
        }
    }

    private void planWaves(LivingEntity target) {
        Vec3 home = position();
        long now = level().getGameTime();
        if (!director.admit(null, now, WAVE_TELEGRAPH)) {
            return; // the tell cap is full: the next period brings the wave
        }
        // Fallen, the wave rolls out from where its maul comes down, far ahead of it.
        waves.add(newWave(gait().prone() ? floorStrikeAt("maul", PRONE_STRIKE) : home));
        // On its knees its fists start the wave (Kneel.TELL 20), fallen its maul from the floor (Gait.STRIKE_TELL 20).
        cue(gait().prone() ? PRONE_CUE : Kneel.kneeling(this) ? KNEEL_CUE : STAMP_CUE);
        if (gait().prone()) holdOnFloor(); // the same strike as its blow from the floor: it lies still through it
        if (phase() >= 3 && director.admit(null, now, WAVE_TELEGRAPH)) {
            // A twin from behind the target, so they're caught between two rings.
            Vec3 dir = new Vec3(target.getX() - home.x, 0, target.getZ() - home.z);
            Vec3 behind = dir.lengthSqr() < 1.0E-4 ? home.add(6, 0, 0) : home.add(dir).add(dir.normalize().scale(6.0));
            waves.add(newWave(new Vec3(behind.x, home.y, behind.z)));
        }
        playSound(SoundEvents.LAVA_AMBIENT, 3.0F, 0.5F);
    }

    /** A wave with two gaps, the second roughly across from the first so one is always within reach. */
    private Wave newWave(Vec3 origin) {
        double gap = random.nextDouble() * 360.0;
        return new Wave(origin, gap, gap + 150.0 + random.nextDouble() * 60.0);
    }

    private void tickWaves(ServerLevel level) {
        Iterator<Wave> it = waves.iterator();
        while (it.hasNext()) {
            Wave w = it.next();
            if (w.telegraph > 0) {
                // The warning: a ring of flame at its feet, gaps and all.
                if (w.telegraph % 4 == 0) {
                    ringParticles(level, w, 1.8, true);
                }
                if (--w.telegraph == 0) {
                    playSound(SoundEvents.LAVA_POP, 3.0F, 0.4F);
                    playSound(SoundEvents.ANVIL_LAND, 2.0F, 0.4F);
                    BossImpact.shake(level, w.origin, 20.0, 0.4F, 14); // the stamp lands and the ring rolls
                }
                continue;
            }
            w.radius += WAVE_SPEED;
            if (w.radius > WAVE_MAX) {
                it.remove();
                continue;
            }
            if (tickCount % 2 == 0) {
                ringParticles(level, w, w.radius, false);
            }
            burnRing(w);
        }
    }

    private void ringParticles(ServerLevel level, Wave w, double radius, boolean warning) {
        int points = Math.max(12, (int) (radius * Math.PI * 2.0 / 0.9));
        for (int i = 0; i < points; i++) {
            double deg = i * 360.0 / points;
            if (w.inGap(deg)) {
                continue;
            }
            double rad = Math.toRadians(deg);
            double x = w.origin.x + Math.cos(rad) * radius;
            double z = w.origin.z + Math.sin(rad) * radius;
            if (warning) {
                level.sendParticles(FX.get("slagfire"), x, w.origin.y + 0.1, z, 1, 0.05, 0.0, 0.05, 0.0);
            } else {
                level.sendParticles(FX.get("spatter"), x, w.origin.y + 0.1, z, 1, 0.1, 0.0, 0.1, 0.0);
                level.sendParticles(FX.get("slagfire"), x, w.origin.y + 0.2, z, 1, 0.1, 0.1, 0.1, 0.01);
            }
        }
    }

    /** Burns anyone on the ground that the ring is passing under right now, once per wave. */
    private void burnRing(Wave w) {
        float damage = phase() == 1 ? 10.0F : 13.0F; // the third phase adds a wave, not damage
        AABB reach = new AABB(w.origin, w.origin).inflate(w.radius + 1.0, 2.0, w.radius + 1.0);
        for (Player p : level().getEntitiesOfClass(Player.class, reach, pl -> !pl.isCreative() && !pl.isSpectator())) {
            if (w.hit.contains(p.getUUID()) || !p.onGround() || Math.abs(p.getY() - w.origin.y) > 1.5) {
                continue;
            }
            double dx = p.getX() - w.origin.x;
            double dz = p.getZ() - w.origin.z;
            if (Math.abs(Math.sqrt(dx * dx + dz * dz) - w.radius) > 0.7) {
                continue;
            }
            w.hit.add(p.getUUID());
            if (w.inGap(Math.toDegrees(Math.atan2(dz, dx)))) {
                continue; // stepped through a gap
            }
            p.hurt(BossDamage.blow(this, "slag_regent_wave"), damage);
            p.igniteForSeconds(1.0F); // burning timed to the hit, not a constant (#2086)
        }
    }

    private void lobGlobs(ServerLevel level, LivingEntity target) {
        if (parts().broken("ladle")) return; // no ladle, no fling
        for (int i = -1; i <= 1; i++) {
            MoltenGlobProjectile glob = new MoltenGlobProjectile(level, this);
            glob.setPos(getX(), getEyeY() - 0.2, getZ());
            double dx = target.getX() - getX();
            double dz = target.getZ() - getZ();
            // Spread the three sideways around the target.
            double sideX = -dz;
            double sideZ = dx;
            double flat = Math.sqrt(dx * dx + dz * dz);
            if (flat > 1.0E-4) {
                dx += sideX / flat * i * 2.5;
                dz += sideZ / flat * i * 2.5;
            }
            double dy = target.getY() - glob.getY();
            glob.shoot(dx, dy + flat * 0.35, dz, 1.0F, 3.0F);
            level.addFreshEntity(glob);
        }
        playSound(SoundEvents.BLAZE_SHOOT, 2.0F, 0.5F);
    }

    /** The ladle swings back now and lets go {@link #FLING_RELEASE} ticks later, on the clip's release frame. */
    private void fling(ServerLevel level, LivingEntity target) {
        if (parts().broken("ladle")) return; // no ladle, no fling
        cue(FLING_CUE);
        windup(FLING_RELEASE, () -> {
            if (target.isAlive()) lobGlobs(level, target);
        });
    }

    /**
     * Called by a {@link MoltenGlobProjectile} or {@link FlueJetProjectile} for each cell of slag it lays
     * ({@link RegentSlag}), so the Regent can crust it over when it falls; the slag cools away on its own.
     */
    void rememberFire(BlockPos pos) {
        fires.lay(pos, level().getGameTime() + GLOB_FIRE_TICKS);
    }

    /**
     * Puts out the fire laid long enough ago (slag cools on its own), or, with {@code all}, puts out the fire and crusts
     * all the slag over at once. Fire an older Regent set (a world saved before #2086) is put out.
     */
    private void putOutFires(ServerLevel level, boolean all) {
        if (all) fires.undoAll(level);
        else fires.tick(level);
    }

    /** Hollow: anyone who keeps more than 3 blocks above it for three seconds gets a column of magma. */
    private void watchAbove(ServerLevel level) {
        Set<UUID> seen = new HashSet<>();
        for (Player p : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(24.0, 32.0, 24.0),
                pl -> !pl.isCreative() && !pl.isSpectator())) {
            if (p.getY() <= getY() + 3.0) {
                continue;
            }
            seen.add(p.getUUID());
            int ticks = aboveTicks.merge(p.getUUID(), 1, Integer::sum);
            if (ticks >= HOLLOW_ABOVE_TICKS) {
                aboveTicks.put(p.getUUID(), 0);
                eruptions.add(new Eruption(p.getX(), p.getZ(), p.getY()));
                playSound(SoundEvents.LAVA_AMBIENT, 3.0F, 0.3F);
            }
        }
        aboveTicks.keySet().retainAll(seen);
    }

    private void tickEruptions(ServerLevel level) {
        Iterator<Eruption> it = eruptions.iterator();
        while (it.hasNext()) {
            Eruption e = it.next();
            if (e.ticks > 0) {
                // The warning: the floor under them bubbles.
                level.sendParticles(FX.get("spatter"), e.x, getY() + 0.2, e.z, 2, 0.4, 0.0, 0.4, 0.0);
                level.sendParticles(FX.get("fume"), e.x, e.top, e.z, 2, 0.3, 0.1, 0.3, 0.01);
                e.ticks--;
                continue;
            }
            it.remove();
            playSound(SoundEvents.BLAZE_SHOOT, 3.0F, 0.3F);
            BossImpact.shake(level, new Vec3(e.x, getY(), e.z), 12.0, 0.35F, 10);
            for (double y = getY(); y <= e.top + 3.0; y += 0.5) {
                level.sendParticles(FX.get("slagfire"), e.x, y, e.z, 2, 0.3, 0.1, 0.3, 0.02);
                level.sendParticles(FX.get("spatter"), e.x, y, e.z, 1, 0.3, 0.1, 0.3, 0.0);
            }
            AABB column = new AABB(e.x - 1.0, getY() - 1.0, e.z - 1.0, e.x + 1.0, e.top + 3.0, e.z + 1.0);
            for (Player p : level.getEntitiesOfClass(Player.class, column, pl -> !pl.isCreative() && !pl.isSpectator())) {
                p.hurt(BossDamage.blow(this, "slag_regent_eruption"), 12.0F);
                p.igniteForSeconds(1.0F);
                p.setDeltaMovement(p.getDeltaMovement().add(0, 0.7, 0));
                p.hurtMarked = true;
            }
        }
    }

    @Override
    public boolean fireImmune() {
        return true;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.BLAZE_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.BLAZE_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.BLAZE_DEATH;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        leap.touchDown(); // killed in the air, it falls
        if (level() instanceof ServerLevel server) {
            if (!gait().prone()) parts().play("death"); // fallen, it dies where it lies
            putOutFires(server, true);
            draught.flues().crumble(server);
            FoundryData.get(server.getServer()).setFlag(FLAG);
            Resonance.bossFell(server.getServer(), FLAG); // and its Dissonant kill, for Smother (#1019)
            server.sendParticles(FX.get("spatter"), getX(), getY() + 1.5, getZ(), 60, 1.5, 1.5, 1.5, 0.2);
            server.getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("exile_frontier.boss.slag_regent.defeated"), false);
        }
    }

    /**
     * Sent away without falling (a wipe, Exile Core's {@code BossFights}, or any discard): its fires go out and its flues
     * crumble, as on its death, so the next summon finds the ground clear.
     */
    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && !isDeadOrDying() && level() instanceof ServerLevel server) {
            putOutFires(server, true);
            draught.flues().crumble(server);
        }
        super.remove(reason);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        arena.save(tag);
        draught.save(tag);
        // The globs' fire is saved so it still goes out after a reload; the game time is absolute.
        fires.save(tag, "Fire");
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        arena.load(tag);
        draught.load(tag);
        leap.touchDown(); // saved mid-leap: back on its feet, under gravity (the arc is not saved)
        if (phase() >= 2) {
            shedCrust();
        }
        fires.load(tag, "Fire");
    }
}
