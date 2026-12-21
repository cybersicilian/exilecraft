package com.cybersicilian.exile_frontier.boss.anu;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossArena;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.anu.AnuRig.Act;
import com.cybersicilian.exile_frontier.boss.parts.BossPartEntity;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.PartedBoss;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import net.saksolm.monsterexpansion.entity.custom.MonsterPartEntity;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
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
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * Anu, Exhumed Pharaoh (docs/bosses/27-anu.md): an Act 5 side boss in the Nether's Weighing Hall, the last god-king
 * of the piglins, embalmed with a balance beam across his shoulders, his own heart in the left pan and a feather in
 * the right. His verb is the group's: <b>tip his scales</b>. Every blow lands on one side of him and the beam leans
 * toward the side that took more ({@link AnuScales}); at full lean the heavy pan grounds, and if it held his heart the
 * heart spills, his one real wound.
 *
 * <p>Phases: the Weighing (to {@link #JUDGEMENT}), Judgement (the mask cracks off; to {@link #FOUND_WANTING}), Found
 * Wanting (the left arm tears off; the Last Weighing at {@link #LAST_WEIGHING}); in Dissonant a fourth at
 * {@link #SWAPPED}, Swapped Weights. Attacks in {@link AnuAttacks}; his rig, parts and clips in {@link AnuRig}; his
 * finisher, Weighed ({@link AnuFinisher}), is freed by grounding the feather's pan.
 *
 * <p>He floats, so a tower is no refuge: he rises to follow a player up one and bolts it out from under them
 * ({@link AnuHeight}).
 *
 * <p>Slice 1 (#2533): a spawn egg or the boss call brings him where it is used, with no hall: then the hall's edge,
 * its Assessors and its floor are stand-ins. The Weighing Hall and the Canopic
 * Heart's chain are the next slice, built (#3099).
 * His ground is the hall ({@link AnuHall}): a Canopic Heart set in the pan of its altar's scales
 * ({@link WeighingAltarBlock}) raises him out of the floor seal, the forty-two Assessors along its walls count the Last
 * Weighing, and what players build in it crumbles ({@link AnuGuard}).
 */
public class AnuEntity extends PartedBoss implements GeoEntity {
    public static final String FLAG = "boss/anu";
    /** Health shares where his phases begin: Judgement, Found Wanting, the Last Weighing, Dissonant's Swapped Weights. */
    static final float JUDGEMENT = 0.65F, FOUND_WANTING = 0.30F, LAST_WEIGHING = 0.15F, SWAPPED = 0.10F;
    static final double LEASH = 30.0, SEAL = 24.0;
    static final int RESET = 300;
    /** The recoil when a part is struck off him: the stagger clip's length. */
    static final int STAGGER_TICKS = 24;
    static final double PRESENT = 40.0;
    /** The Last Weighing: the Assessors' count, its won window and its multiplier, and the heal if it is lost. */
    static final int WEIGHING_COUNT = 200, WEIGHING_WINDOW = 160, ASSESSORS = 10;
    static final float WEIGHING_HIT = 2.5F, WEIGHING_HEAL = 0.10F;
    private static final float TURN = 5.0F;
    private static final double APPROACH = 5.0;

    /** His blows, each its own damage type ({@code exile_frontier:anu_<name>}), for the death message. */
    enum Blow {
        SUN_BOLT, GORE, ASH, SWEEP;

        final ResourceKey<DamageType> type = ResourceKey.create(Registries.DAMAGE_TYPE,
                ExileFrontier.id("anu_" + name().toLowerCase(Locale.ROOT)));
    }

    /** The beam's lean, -1 to 1 (positive: his left pan down), and which pan holds the heart. */
    private static final EntityDataAccessor<Float> LEAN = SynchedEntityData.defineId(AnuEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> HEART_LEFT =
            SynchedEntityData.defineId(AnuEntity.class, EntityDataSerializers.BOOLEAN);

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private final BossArena arena = new BossArena(LEASH);
    private final AnuScales scales = new AnuScales(this);
    private final AnuAttacks attacks = new AnuAttacks(this);
    private final AnuAdds adds = new AnuAdds(this);
    private final AnuHeight height = new AnuHeight(this);
    private final AnuGuard guard = new AnuGuard(this);
    /** The Weighing Hall he rose in; null when an egg or the operators' call brought him somewhere else. */
    private @Nullable AnuHall hall;
    private int empty;
    private int grounded;
    private boolean swapQueued;
    private boolean weighingDone;
    private int weighingWindow;
    /** Where the blow now landing met him: the part's place, when a part took it. */
    private @Nullable Vec3 partHit;

    public AnuEntity(EntityType<? extends AnuEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_10, SEAL);
    }

    /**
     * Level 42, the Slag Regent's figure (docs/bosses/27-anu.md § Health and scaling), before party scaling. His
     * attack damage is the Ankh Sweep's blow, the unit his other attacks are weighed in.
     */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 5200.0)
                .add(Attributes.ARMOR, 8.0)
                .add(Attributes.ARMOR_TOUGHNESS, 4.0)
                .add(Attributes.ATTACK_DAMAGE, 14.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.2)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.STEP_HEIGHT, 1.5);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return AnuRig.PARTS;
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(LEAN, 0.0F);
        builder.define(HEART_LEFT, true);
    }

    // ---- what his parts ask ----

    AnuAdds adds() {
        return adds;
    }

    /** The hall's centre: the Weighing Hall's, else the arena's, or where he stands before one is set. */
    Vec3 hallCentre() {
        if (hall != null) return hall.centre();
        BlockPos c = arena.centre();
        return c.equals(BlockPos.ZERO) ? position() : Vec3.atBottomCenterOf(c);
    }

    /** The Weighing Hall he fights in, or null away from one. */
    @Nullable AnuHall hall() {
        return hall;
    }

    /** He is the hall's: leashed to its middle, counted by its Assessors, his heart kept by its altar. */
    void bind(@Nullable AnuHall hall) {
        this.hall = hall;
        if (hall != null) arena.setCentre(hall.centreCell());
    }

    AnuGuard guard() {
        return guard;
    }

    AnuScales scales() {
        return scales;
    }

    /** Client and server: the beam's lean, -1 to 1, positive with his left pan down. */
    public float lean() {
        return entityData.get(LEAN);
    }

    void setLean(float lean) {
        entityData.set(LEAN, Mth.clamp(lean, -1.0F, 1.0F));
    }

    /** Client and server: whether the heart hangs in his left pan (else the beam has been turned round). */
    public boolean heartLeft() {
        return entityData.get(HEART_LEFT);
    }

    void setHeartLeft(boolean left) {
        entityData.set(HEART_LEFT, left);
    }

    boolean hollow() {
        return level() instanceof ServerLevel level && Resonance.hollow(level.getServer());
    }

    /** A pan is down: he is held still for {@code ticks} (stunned, then regathering). */
    void groundedFor(int ticks) {
        grounded = Math.max(grounded, ticks);
        dropBlows(); // a pan on the floor calls off whatever he was winding
    }

    void queueSwap() {
        swapQueued = true;
    }

    /** The window the Last Weighing gives when won (0 otherwise): the heart lies out this long. */
    int weighingWindow() {
        return weighingWindow;
    }

    /** Busy: winding a blow, or a pan down. */
    boolean busy() {
        return windingUp() || grounded > 0 || scales.down() || scales.weighing();
    }

    void face(Vec3 at) {
        double dx = at.x - getX(), dz = at.z - getZ();
        if (dx * dx + dz * dz < 1.0E-4) return;
        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    /** His facing, flat. */
    Vec3 facing() {
        return Vec3.directionFromRotation(0.0F, getYRot());
    }

    /** The sun disc behind his head, where the Sun Bolt leaves him. */
    Vec3 discAt() {
        return position().add(facing().scale(-0.4)).add(0.0, 6.4, 0.0);
    }

    /** Where a pan hangs now: his left ({@code left}) or right, 2.75 blocks out, lower as the beam leans its way. */
    Vec3 panAt(boolean left) {
        Vec3 hand = Vec3.directionFromRotation(0.0F, getYRot() - 90.0F);
        double drop = (left ? lean() : -lean()) * 2.75 * Math.sin(Math.toRadians(22.0));
        return position().add(hand.scale(left ? 2.75 : -2.75)).add(0.0, 2.0 - drop, 0.0);
    }

    void windUp(int ticks, @Nullable GroundTell mark, Runnable land) {
        windup(ticks, mark, land);
    }

    /** Plays one of his clips everywhere: on every client by its event, and on his hitboxes here. */
    void act(Act act) {
        level().broadcastEntityEvent(this, act.event);
        parts().play(act.clip);
    }

    List<Player> players(double radius) {
        return level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(radius, 10.0, radius),
                p -> p.isAlive() && !p.isSpectator() && !p.isCreative());
    }

    float damage(float weight) {
        return (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * weight;
    }

    /** A blow on {@code victim}: its share of the Ankh Sweep's damage and a throw along {@code away}. */
    boolean strike(LivingEntity victim, Blow blow, float weight, Vec3 away, double strength) {
        DamageSource source = new DamageSource(level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(blow.type), this);
        if (!victim.hurt(source, damage(weight))) return false;
        Vec3 flat = new Vec3(away.x, 0.0, away.z);
        if (strength > 0.0 && flat.lengthSqr() > 1.0E-4) {
            victim.knockback(strength, -flat.x, -flat.z);
            victim.hurtMarked = true;
        }
        return true;
    }

    public void setCentre(BlockPos centre) {
        arena.setCentre(centre);
    }

    // ---- blows on him: the beam leans by the side they land on ----

    /** The heart can be struck only while it lies spilled; in its pan it is out of reach. */
    @Override
    public boolean hurtPart(MonsterPartEntity<?> part, DamageSource source, float amount) {
        if (AnuAdds.ours(source.getEntity())) return false; // his own adds' blows count for nothing
        if (part instanceof BossPartEntity<?> box && box.bone().equals(AnuRig.HEART) && !scales.spilled()) return false;
        partHit = part.position();
        try {
            return super.hurtPart(part, source, amount);
        } finally {
            partHit = null;
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide) return super.hurt(source, amount);
        if (AnuAdds.ours(source.getEntity())) return false;
        if (scales.stunned()) amount *= AnuScales.STUNNED;
        if (weighingWindow > 0) amount *= WEIGHING_HIT;
        float before = getHealth();
        boolean hit = super.hurt(source, amount);
        Vec3 from = partHit != null ? partHit : source.getSourcePosition();
        if (hit && from != null) scales.struck(from, before - getHealth(), source.getEntity());
        return hit;
    }

    // ---- his fight ----

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level) || revealing()) return;
        scales.tick(level);
        attacks.tickHazards(level);
        adds.tick(level);
        guard.tick(level);
        if (grounded > 0) grounded--;
        if (weighingWindow > 0) weighingWindow--;
        if (scales.weighing()) assessors(level);
        if (swapQueued && !scales.down() && !windingUp()) swap(level);
        if (resetIfEmpty()) return;
        // His height (AnuHeight): he keeps what he has while he is busy, grounded pans and all, and sinks with no target.
        height.tick(level, grounded > 0 || scales.down() ? null : getTarget());
        if (busy()) return;
        phases(level);
        if (arena.pullHome(this)) return;
        LivingEntity target = turnTarget(level);
        if (target != null && target.isAlive()) approach(target);
        attacks.tick(level);
    }

    /** He turns to face whoever last struck his heart's side, which swings that side away; else his target. */
    private @Nullable LivingEntity turnTarget(ServerLevel level) {
        UUID last = scales.lastHeartHitter();
        Player p = last != null ? level.getPlayerByUUID(last) : null;
        return p != null && p.isAlive() && p.distanceTo(this) < PRESENT ? p : getTarget();
    }

    private void approach(LivingEntity target) {
        float want = (float) (Mth.atan2(target.getZ() - getZ(), target.getX() - getX()) * Mth.RAD_TO_DEG) - 90.0F;
        float yaw = Mth.approachDegrees(getYRot(), want, TURN);
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
        if (height.aloft()) { // no floor under him to walk on: he drifts
            getNavigation().stop();
            if (level() instanceof ServerLevel level) height.drift(level, target);
            return;
        }
        if (distanceTo(target) <= APPROACH) getNavigation().stop();
        else if (tickCount % 10 == 0) getNavigation().moveTo(target, 0.8);
    }

    private void phases(ServerLevel level) {
        float share = getHealth() / getMaxHealth();
        if (phase() < 2 && share <= JUDGEMENT) setPhase(2);
        else if (phase() < 3 && share <= FOUND_WANTING) setPhase(3);
        else if (phase() >= 3 && !weighingDone && share <= LAST_WEIGHING) lastWeighing(level);
        else if (phase() < 4 && share <= SWAPPED && Resonance.dissonant(level.getServer())) setPhase(4);
    }

    /** Each phase's beat: Judgement cracks the mask off; Found Wanting tears the left arm away. */
    @Override
    protected void phaseBeat(int from, int to) {
        if (!(level() instanceof ServerLevel level)) return;
        scales.phaseBegan();
        Vec3 head = position().add(0.0, 5.6, 0.0);
        level.sendParticles(AnuRig.fx(AnuRig.P_ASH), head.x, head.y, head.z, 40, 1.2, 1.0, 1.2, 0.05);
        BossImpact.shake(level, position(), 32.0, 0.5F, 20);
        switch (to) {
            case 2 -> parts().shatter(AnuRig.MASK, false);
            case 3 -> {
                if (!parts().broken(AnuRig.ARM_L)) parts().shatter(AnuRig.ARM_L, false);
            }
            default -> reel(30);
        }
    }

    /**
     * The Last Weighing, once, at {@link #LAST_WEIGHING}: he rises, the beam levels, and the Assessors' eyes light
     * in turn round the hall for ten seconds. A full lean heart-down in that count drops him to the floor with the heart
     * out for {@link #WEIGHING_WINDOW} ticks at ×{@link #WEIGHING_HIT}; else the heart pan rises out of reach and he
     * heals {@link #WEIGHING_HEAL} of his health. The count is the tell: no hidden timer.
     */
    private void lastWeighing(ServerLevel level) {
        weighingDone = true;
        act(Act.LAST_WEIGHING);
        setLean(0.0F);
        scales.openLastWeighing(WEIGHING_COUNT);
        level.playSound(null, getX(), getY() + 4.0, getZ(), SoundEvents.BELL_RESONATE, SoundSource.HOSTILE, 4.0F, 0.5F);
    }

    /**
     * The Assessors' eyes lighting one by one round the hall: the Last Weighing's count. In the Weighing Hall the
     * forty-two statues light in turn from the door round to the door, the last as the count runs out. Away from a hall
     * ten points of ash stand in for them, a beat apart.
     */
    private void assessors(ServerLevel level) {
        if (hall != null) {
            int lit = AnuHall.ASSESSORS * (WEIGHING_COUNT - scales.weighingLeft()) / WEIGHING_COUNT;
            if (lit == hall.lit(level)) return;
            BlockPos eye = hall.light(level, lit);
            if (eye != null) {
                level.sendParticles(AnuRig.fx(AnuRig.P_ASH), eye.getX() + 0.5, eye.getY() + 0.8, eye.getZ() + 0.5, 6, 0.2, 0.2, 0.2, 0.01);
                level.playSound(null, eye, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.HOSTILE, 3.0F, 0.5F);
            }
            return;
        }
        if (tickCount % (WEIGHING_COUNT / ASSESSORS) != 0) return;
        BlockPos c = arena.centre();
        Vec3 centre = c.equals(BlockPos.ZERO) ? position() : Vec3.atBottomCenterOf(c);
        int lit = (int) (level.getGameTime() / (WEIGHING_COUNT / ASSESSORS)) % ASSESSORS;
        double a = Math.PI * 2.0 * lit / ASSESSORS;
        Vec3 eye = centre.add(Math.cos(a) * 20.0, 5.0, Math.sin(a) * 20.0);
        level.sendParticles(AnuRig.fx(AnuRig.P_ASH), eye.x, eye.y, eye.z, 12, 0.2, 0.2, 0.2, 0.01);
        level.playSound(null, eye.x, eye.y, eye.z, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.HOSTILE, 3.0F, 0.5F);
    }

    void lastWeighingWon(ServerLevel level) {
        weighingWindow = WEIGHING_WINDOW;
        if (hall != null) hall.dark(level); // the count stops where it stood, and their eyes close
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.WITHER_BREAK_BLOCK, SoundSource.HOSTILE, 3.0F, 0.6F);
    }

    void lastWeighingLost(ServerLevel level) {
        heal(getMaxHealth() * WEIGHING_HEAL);
        if (hall != null) hall.dark(level);
        level.playSound(null, getX(), getY() + 4.0, getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.HOSTILE, 3.0F, 0.6F);
    }

    /** The beam lifted over his head and turned round: the heart now hangs on the other side (shown, never silent). */
    private void swap(ServerLevel level) {
        swapQueued = false;
        act(Act.SWAP);
        windup(AnuRig.SWAP_TICKS, null, scales::swap);
        level.playSound(null, getX(), getY() + 5.0, getZ(), SoundEvents.CHAIN_BREAK, SoundSource.HOSTILE, 3.0F, 0.6F);
    }

    private boolean resetIfEmpty() {
        if (arena.centre().equals(BlockPos.ZERO)) return false;
        empty = players(PRESENT).isEmpty() ? empty + 1 : 0;
        if (empty < RESET) return false;
        if (level() instanceof ServerLevel level) adds.clear(level);
        scales.reset();
        height.land();
        // He sinks: remove() ends the fight blocks and gives the heart back to the altar's pan.
        discard();
        return true;
    }

    /**
     * Gone while still alive (the hall emptied, an operator's discard): the fight blocks crumble, and in the Weighing
     * Hall the seal closes and the Canopic Heart returns to the altar's pan, since only his death spends it.
     */
    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && isAlive() && level() instanceof ServerLevel level) {
            guard.end(level);
            if (hall != null) hall.rest(level, true);
        }
        super.remove(reason);
    }

    @Override
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {
        if (!(level() instanceof ServerLevel level)) return;
        level.sendParticles(AnuRig.fx(AnuRig.P_ASH), at.x, at.y, at.z, 24, 0.5, 0.5, 0.5, 0.06);
        if (source != null && isAlive() && grounded <= 0 && !scales.down() && !scales.weighing()) { // struck off: he recoils
            dropBlows();
            act(Act.STAGGER);
            reel(STAGGER_TICKS);
        }
        switch (zone) {
            case AnuRig.MASK -> level.playSound(null, at.x, at.y, at.z, SoundEvents.ANVIL_BREAK, SoundSource.HOSTILE, 2.5F, 1.4F);
            case AnuRig.TUSK_L, AnuRig.TUSK_R -> level.playSound(null, at.x, at.y, at.z, SoundEvents.BONE_BLOCK_BREAK,
                    SoundSource.HOSTILE, 2.5F, 0.6F);
            default -> level.playSound(null, at.x, at.y, at.z, SoundEvents.WOOL_BREAK, SoundSource.HOSTILE, 2.5F, 0.5F);
        }
    }

    /** The reveal: he rises out of the floor, bandages first, over the rise clip's 100 ticks. */
    @Override
    protected void onReveal(int ticks) {
        act(Act.RISE);
        if (level() instanceof ServerLevel level) {
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.SOUL_SAND_BREAK, SoundSource.HOSTILE, 4.0F, 0.5F);
        }
        if (ticks < AnuRig.RISE_TICKS) windup(AnuRig.RISE_TICKS, null, () -> {});
    }

    @Override
    public boolean playSummon() {
        handleEntityEvent(Act.RISE.event);
        return true;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        height.land(); // he falls where he floated
        if (level() instanceof ServerLevel server) {
            adds.clear(server);
            guard.end(server);
            if (hall != null) hall.rest(server, false); // the heart is spent: the pan hangs bare
            server.playSound(null, getX(), getY(), getZ(), SoundEvents.SOUL_ESCAPE.value(), SoundSource.HOSTILE, 4.0F, 0.5F);
            FoundryData.get(server.getServer()).setFlag(FLAG);
            Resonance.bossFell(server.getServer());
            server.getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("exile_frontier.boss.anu.defeated"), false);
        }
    }

    @Override
    protected int deathTicks() {
        return AnuRig.DEATH_TICKS;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (!AnuRig.play(this, id)) super.handleEntityEvent(id);
    }

    /** His beam is six blocks across and his disc seven up. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(3.5, 1.0, 3.5);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        arena.save(tag);
        scales.save(tag);
        guard.save(tag);
        if (hall != null) hall.save(tag);
        tag.putBoolean("AnuWeighed", weighingDone);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        arena.load(tag);
        scales.load(tag);
        guard.load(tag);
        bind(AnuHall.load(tag));
        weighingDone = tag.getBoolean("AnuWeighed");
        height.land(); // saved aloft: he comes down and rises again if he must
    }

    /** He floats: coming down off a tower never hurts him. */
    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        AnuRig.register(this, controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
