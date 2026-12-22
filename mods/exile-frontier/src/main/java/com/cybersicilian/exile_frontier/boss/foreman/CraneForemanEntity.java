package com.cybersicilian.exile_frontier.boss.foreman;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.BossLoot;
import com.cybersicilian.exile_frontier.boss.FightBlocks;
import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.foreman.ForemanRig.Act;
import com.cybersicilian.exile_frontier.boss.foreman.ForemanRig.Head;
import com.cybersicilian.exile_frontier.boss.parts.BossPartEntity;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.PartedBoss;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.custom.MonsterPartEntity;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The Crane Foreman, Grasping Taskmaster (docs/bosses/14-crane-foreman.md, #3000): a squat crane on four outriggers
 * with four booms, each ending in its own tool, and one amber lamp for an eye. Its verb is <b>knot its booms</b>: each
 * head hunts whatever it last struck (its chalk, {@link ForemanBooms}), so two chalked players who swap sides make two
 * strikes cross; the booms foul and lock ({@link #knot}), baring their hoses ×3 for {@link ForemanRig#KNOT_TICKS}. Cut
 * a knotted head's hoses and it goes limp for the fight (6% of its health), never the last two working heads.
 *
 * <p>Phase one: the heads' lone strikes and Two-Hand ({@link ForemanMoves}). At half health, <b>Standing Order</b>
 * ({@link #standingOrder}, 160 ticks, unhurt): it rises on its telescoped legs, the furnace opens under its belly (×2)
 * and the lamp chalks every player amber. Phase two adds Three-Hand, the Ram, Strides and the Girder Drop
 * ({@link GirderShot}); Dissonant's overtime at a quarter adds Four-Hand and the Slew, and a knot spits burning oil.
 *
 * <p>Its yard ({@link ForemanYard}): the Raising Yard when the work order is hung on its tally board, girder stacks
 * and tower frames raised where it was called, the rim's chalk, Dissonant's Rail Grab and the riggers ({@link RiggerEntity}) that splice its knots. Its
 * finisher is Clamshelled ({@link ForemanFinisher}); a knot with the bucket springs it. Each boom turns on the slew
 * toward what it strikes, synced ({@link #aim}).
 *
 * <p>Left (#3000): the art and sound pass (Codex's half of the split) and a first compile.
 */
public class CraneForemanEntity extends PartedBoss implements GeoEntity, BossLoot.Fight {
    public static final String FLAG = "boss/crane_foreman";
    static final float STAND_AT = 0.5F, OVERTIME_AT = 0.25F, LIMP_TOLL = 0.06F;
    /** Who counts as in the yard: players this near where it was called. The Hollow seal's radius. */
    static final double PRESENT = 36.0, SEAL = 32.0;
    static final int RESET = 200, OIL_TICKS = 20;
    static final float RESET_HEAL = 0.02F;
    static final double OIL_R = 3.0;

    /** Which heads are knotted now, a bit a head; which are limp (both synced, for its hose glow and limp clips). */
    private static final EntityDataAccessor<Integer> KNOT = SynchedEntityData.defineId(CraneForemanEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> LIMP = SynchedEntityData.defineId(CraneForemanEntity.class, EntityDataSerializers.INT);
    /** Each head's boom turned off its rest toward what it strikes, degrees (synced: the client turns the boom the same). */
    private static final List<EntityDataAccessor<Float>> AIM = List.of(
            SynchedEntityData.defineId(CraneForemanEntity.class, EntityDataSerializers.FLOAT),
            SynchedEntityData.defineId(CraneForemanEntity.class, EntityDataSerializers.FLOAT),
            SynchedEntityData.defineId(CraneForemanEntity.class, EntityDataSerializers.FLOAT),
            SynchedEntityData.defineId(CraneForemanEntity.class, EntityDataSerializers.FLOAT));
    /** The most a boom turns off its rest on the slew to aim. */
    static final float AIM_MOST = 50.0F;

    /** Its blows, each its own damage type ({@code exile_frontier:crane_foreman_<name>}), for the death message. */
    enum Blow {
        SCOOP, TORCH, HOOK, BALL, RAM, STRIDE, GIRDER, SLEW, OIL;

        final ResourceKey<DamageType> type = ResourceKey.create(Registries.DAMAGE_TYPE,
                ExileFrontier.id("crane_foreman_" + name().toLowerCase(Locale.ROOT)));
    }

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private final ForemanBooms booms = new ForemanBooms();
    private final ForemanMoves moves = new ForemanMoves(this);
    private final ForemanYard yard = new ForemanYard(this);
    /** Its place in the Concord's fight, when the Muster Yard's dais has yoked it (#2074); idle otherwise. */
    private final com.cybersicilian.exile_frontier.boss.concord.Muster muster =
            new com.cybersicilian.exile_frontier.boss.concord.Muster(this,
                    com.cybersicilian.exile.rules.boss.ConcordRules.Engine.FOREMAN);
    private final FightBlocks.Laid laid = new FightBlocks.Laid((level, pos, early) -> {
        if (level.getBlockState(pos).is(Blocks.SAND)) level.removeBlock(pos, false);
    });
    private @Nullable Vec3 centre;
    private @Nullable Vec3 knotAt;
    private int knotFor, scene, empty, helmLow;
    /** Whether a rigger has spliced the knot now holding: once a knot. */
    private boolean spliced;

    public CraneForemanEntity(EntityType<? extends CraneForemanEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_20, SEAL);
    }

    /** Act 9, level 82, flat numbers until a playtest. Its attack damage is the Ram's (40%), the unit its blows weigh in. */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 27000.0)
                .add(Attributes.ARMOR, 20.0)
                .add(Attributes.ARMOR_TOUGHNESS, 10.0)
                .add(Attributes.FOLLOW_RANGE, 56.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.18)
                .add(Attributes.ATTACK_DAMAGE, 27.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(KNOT, 0);
        builder.define(LIMP, 0);
        for (EntityDataAccessor<Float> a : AIM) builder.define(a, 0.0F);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return ForemanRig.PARTS;
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    // ---- what its moves and parts ask ----

    ForemanBooms booms() {
        return booms;
    }

    ForemanYard yard() {
        return yard;
    }

    FightBlocks.Laid laid() {
        return laid;
    }

    public void setCentre(Vec3 at) {
        centre = at;
    }

    /** Its yoke into the Concord Engine (#2074). */
    public com.cybersicilian.exile_frontier.boss.concord.Muster muster() {
        return muster;
    }

    /** The Concord sets it on the worm's collar (or where it was thrown), facing as the worm faces. */
    public void musterRide(Vec3 at, float yaw) {
        getNavigation().stop();
        setPos(at.x, at.y, at.z);
        setDeltaMovement(Vec3.ZERO);
        if (!windingUp()) {
            setYRot(yaw);
            setYBodyRot(yaw);
            setYHeadRot(yaw);
        }
    }

    /** Called to the Muster Yard: it wakes in its bay with its own summon clip, while the Concord's scene holds it. */
    public void musterWake() {
        onReveal(0);
    }

    /** The Concord couples it afresh: phase one's kit, its knot let go, no scene holding it. */
    public void musterCouple() {
        dropBlows();
        moves.cancel();
        yard.cancel();
        scene = 0;
        if (knotted() != 0 && level() instanceof ServerLevel level) wrench(level);
        if (phase() != 1) setPhase(1);
    }

    Vec3 centre() {
        return centre != null ? centre : position();
    }

    /** The heads knotted now, a bit a head (both sides). */
    public int knotted() {
        return entityData.get(KNOT);
    }

    /** The heads gone limp, a bit a head (both sides). */
    public int limpHeads() {
        return entityData.get(LIMP);
    }

    /** How far {@code head}'s boom is turned off its rest, degrees, Minecraft's sense (clockwise from above). */
    public float aim(int head) {
        return entityData.get(AIM.get(head));
    }

    /** Turns {@code head}'s boom toward {@code at} (null: back to rest), within {@link #AIM_MOST}. */
    void aimAt(Head head, @Nullable Vec3 at) {
        float yaw = 0.0F;
        if (at != null) {
            Vec3 from = ForemanBooms.shoulder(position(), getYRot(), head);
            float rest = getYRot() + (head.front() ? 0.0F : 180.0F);
            yaw = Mth.clamp(Mth.wrapDegrees(ForemanMoves.yawTo(from, at) - rest), -AIM_MOST, AIM_MOST);
        }
        entityData.set(AIM.get(head.ordinal()), yaw);
    }

    /** True while a set piece holds it: unhurt, starting nothing. */
    boolean inScene() {
        return scene > 0;
    }

    /** Whether its furnace is open: standing, phase two on. */
    public boolean furnaceOpen() {
        return phase() >= 2 && scene <= ForemanRig.STAND_TICKS / 2;
    }

    void face(Vec3 at) {
        double dx = at.x - getX(), dz = at.z - getZ();
        if (dx * dx + dz * dz < 1.0E-4) return;
        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    void place(Vec3 at) {
        setPos(at.x, getY(), at.z);
        setDeltaMovement(Vec3.ZERO);
    }

    void windUp(int ticks, @Nullable GroundTell mark, Runnable land) {
        windup(ticks, mark, land);
    }

    void act(Act act) {
        level().broadcastEntityEvent(this, act.event);
        parts().play(act.clip);
    }

    void act(Head head) {
        level().broadcastEntityEvent(this, head.event);
        parts().play(head.strike);
    }

    /** Players in the fight: within {@link #PRESENT} of where it was called. */
    List<Player> players() {
        if (muster.on()) return muster.players();
        Vec3 c = centre();
        return level().getEntitiesOfClass(Player.class, new AABB(c, c).inflate(PRESENT, 20.0, PRESENT),
                p -> p.isAlive() && !p.isSpectator() && !p.isCreative());
    }

    int crowd() {
        return players().size();
    }

    /** How fast the heads' lone timers run: twice with eight players or more. */
    int crowdRate() {
        return crowd() >= 8 ? 2 : 1;
    }

    @Override
    public int fighters() {
        return Math.max(1, crowd());
    }

    boolean strike(LivingEntity victim, Blow blow, float weight, double up, @Nullable Vec3 from) {
        DamageSource source = new DamageSource(level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(blow.type), this);
        if (!victim.hurt(source, (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * weight)) return false;
        Vec3 push = Vec3.ZERO;
        if (from != null) {
            Vec3 d = victim.position().subtract(from).multiply(1, 0, 1);
            if (d.lengthSqr() > 1.0E-4) push = d.normalize().scale(0.8);
        }
        if (up > 0.0 || push.lengthSqr() > 0.0) {
            victim.setDeltaMovement(victim.getDeltaMovement().multiply(0.3, 0.0, 0.3).add(push.x, up > 0.0 ? 0.25 + up * 0.2 : 0.0, push.z));
            victim.hurtMarked = true;
        }
        return true;
    }

    /** {@code head} chalks {@code target}: its glyph over them, the lamp's scratch beside them. */
    void chalk(Head head, Entity target) {
        booms.chalk(head, target);
        if (level() instanceof ServerLevel level) ForemanRig.sound(level, target.position(), ForemanRig.S_CHALK, 1.0F, 1.2F);
    }

    void scorch(Vec3 at, int ticks) {
        yard.scorch(at, level().getGameTime() + ticks);
    }

    /** A plain white tally on the sand where a blow landed. */
    void tally(Vec3 at) {
        if (level() instanceof ServerLevel level) level.sendParticles(ForemanRig.TALLY, at.x, at.y + 0.05, at.z, 6, 0.3, 0.0, 0.3, 0.0);
    }

    /** After a Ram the helm hangs low {@code ticks}: its zone takes ×2. */
    void helmLow(int ticks) {
        helmLow = ticks;
    }

    // ---- the lever: the knot ----

    /**
     * Heads {@code a} and {@code b} foul at {@code at}: locked, silent and their hoses bared ×3 for 70 ticks (50
     * standing, 40 in overtime, where the knot spits burning oil for its first 20).
     */
    void knot(Head a, Head b, Vec3 at) {
        if (!(level() instanceof ServerLevel level)) return;
        entityData.set(KNOT, a.bit() | b.bit());
        knotAt = at;
        knotFor = muster.sprungTicks(knotTicks()); // yoked, the knot is the reins sprung: it holds as long as they do
        muster.lever(com.cybersicilian.exile.rules.boss.ConcordRules.Lever.KNOT, at);
        spliced = false;
        booms.knotted(a, b, Resonance.hollow(level.getServer()));
        if (a == Head.BUCKET || b == Head.BUCKET) finisher().free(); // Clamshelled: the knot springs the jaws
        act(Act.KNOT);
        ForemanRig.sound(level, at, ForemanRig.S_KNOT, 5.0F, 0.8F);
        level.sendParticles(ForemanRig.fx(ForemanRig.P_SPARK), at.x, at.y + 3.0, at.z, 40, 1.0, 1.0, 1.0, 0.3);
    }

    /** Where the knot now holding crossed, or null (server side). */
    public @Nullable Vec3 knotAt() {
        return knotFor > 0 ? knotAt : null;
    }

    /** A rigger spliced the bared hoses: the knot wrenches free {@link RiggerEntity#EARLY} ticks early, once a knot. */
    void splice(RiggerEntity rigger) {
        if (spliced || knotFor <= 0) return;
        spliced = true;
        knotFor = Math.max(1, knotFor - RiggerEntity.EARLY);
        if (level() instanceof ServerLevel level) ForemanRig.sound(level, rigger.position(), ForemanRig.S_HOSE_CUT, 2.0F, 1.8F);
    }

    int knotTicks() {
        return phase() >= 3 ? ForemanRig.KNOT_OVERTIME : phase() == 2 ? ForemanRig.KNOT_TALL : ForemanRig.KNOT_TICKS;
    }

    private void tickKnot(ServerLevel level) {
        if (knotFor <= 0) return;
        Vec3 at = knotAt != null ? knotAt : position();
        int held = knotTicks() - knotFor;
        if (phase() >= 3 && held < OIL_TICKS && held % 5 == 0) {
            level.sendParticles(ForemanRig.fx(ForemanRig.P_OIL), at.x, at.y + 0.2, at.z, 12, OIL_R / 2, 0.1, OIL_R / 2, 0.02);
            for (Player p : players()) {
                if (ForemanMoves.flat(p.position(), at) <= OIL_R) {
                    strike(p, Blow.OIL, 0.1F, 0.0, null);
                    p.igniteForSeconds(3.0F);
                }
            }
        }
        if (--knotFor == 0) wrench(level);
    }

    /** The knot tears apart: the booms whip back and both heads may strike again. */
    void wrench(ServerLevel level) {
        knotFor = 0;
        entityData.set(KNOT, 0);
        act(Act.WRENCH);
        ForemanRig.sound(level, knotAt != null ? knotAt : position(), ForemanRig.S_WRENCH, 5.0F, 1.0F);
        knotAt = null;
    }

    /** Hoses take nothing unless knotted (hidden behind the rams); the furnace nothing while shut. */
    @Override
    public boolean hurtPart(MonsterPartEntity<?> part, DamageSource source, float amount) {
        if (part instanceof BossPartEntity<?> box) {
            String bone = box.bone();
            for (Head h : Head.values()) {
                if (bone.equals(h.hose()) && !bared(h)) return false;
            }
            if (bone.equals(ForemanRig.FURNACE) && !furnaceOpen()) return false;
            if (bone.equals(ForemanRig.HELM) && helmLow > 0) amount *= 2.0F;
        }
        return super.hurtPart(part, source, amount);
    }

    /** Whether {@code h}'s hoses take blows: bared by a knot, or the bucket's while Clamshelled holds someone. */
    boolean bared(Head h) {
        if (booms.limp(h)) return false;
        return (knotted() & h.bit()) != 0 || h == Head.BUCKET && finisher().busy();
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (scene > 0 && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        if (muster.refuses(source)) return false; // spent, kept out, or struck from outside the Muster Yard
        return super.hurt(source, amount);
    }

    /** A head's hoses (or the head itself) cut through: it goes limp, unless it is one of the last two working. */
    @Override
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {
        if (!(level() instanceof ServerLevel level)) return;
        for (Head h : Head.values()) {
            if (!zone.equals(h.hose()) && !zone.equals(h.bone())) continue;
            level.sendParticles(ForemanRig.fx(ForemanRig.P_HOSE), at.x, at.y, at.z, 30, 0.6, 0.6, 0.6, 0.2);
            if (!booms.mayLame(h)) {
                parts().mend(zone); // the last two spit and reseal: the verb always has a pair
                ForemanRig.sound(level, at, ForemanRig.S_HOSE_CUT, 3.0F, 1.6F);
                return;
            }
            lame(level, h);
            return;
        }
    }

    void lame(ServerLevel level, Head h) {
        booms.lame(h);
        entityData.set(LIMP, booms.limpMask());
        if ((knotted() & h.bit()) != 0) wrench(level);
        level.broadcastEntityEvent(this, h.limpEvent);
        parts().hold(h.limp);
        ForemanRig.sound(level, position(), ForemanRig.S_HOSE_CUT, 5.0F, 0.8F);
        setHealth(Math.max(1.0F, getHealth() - getMaxHealth() * LIMP_TOLL));
        reel(ForemanRig.LIMP_TICKS);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    // ---- its fight ----

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level) || revealing()) return;
        if (muster.idles(level)) return; // spent or kept out of the Concord's recouple: it lies in its third
        laid.tick(level);
        tickKnot(level);
        yard.tickScorch(level);
        if (helmLow > 0) helmLow--;
        yard.tickRail(level);
        if (tickCount % 5 == 0) yard.muster(level, centre());
        if (scene <= 0) yard.tickRim(level, centre());
        if (tickCount % 10 == 0) showChalk(level);
        if (furnaceOpen() && tickCount % 4 == 0) {
            level.sendParticles(ForemanRig.fx(ForemanRig.P_EMBER), getX(), getY() + 6.0, getZ(), 3, 1.2, 0.2, 1.2, 0.02);
        }
        if (scene > 0) {
            scene--;
            return;
        }
        if (!muster.on() && resetIfEmpty(level)) return; // mustered, the Concord resets the yard
        if (!windingUp() && muster.ownPhases()) phases(level);
        if (!muster.held()) follow(); // on the worm's collar it is carried
        if (muster.mayAct()) moves.tick(level); // the Concord's director: one wind-up at a time across its engines
    }

    /** Yoked into the Concord it fights under the Concord's bar and theme, and its finisher waits on the bedplate. */
    @Override
    protected String musicTrack() {
        return muster.on() ? null : super.musicTrack();
    }

    @Override
    protected boolean canFinish() {
        return muster.finishes() && super.canFinish();
    }

    /** It crawls after its farthest-chalked work: toward the nearest player while none is in its reach. */
    private void follow() {
        if (windingUp() || knotted() != 0 || yard.railing()) return;
        Player near = null;
        for (Player p : players()) if (near == null || p.distanceToSqr(this) < near.distanceToSqr(this)) near = p;
        if (near == null || near.distanceTo(this) < 10.0) {
            getNavigation().stop();
            return;
        }
        getNavigation().moveTo(near, 1.0);
    }

    private void showChalk(ServerLevel level) {
        for (Map.Entry<Head, UUID> e : booms.chalks().entrySet()) {
            Entity t = level.getEntity(e.getValue());
            if (t != null) level.sendParticles(e.getKey().colour, t.getX(), t.getY() + t.getBbHeight() + 0.6, t.getZ(), 4, 0.1, 0.1, 0.1, 0.0);
        }
    }

    private void phases(ServerLevel level) {
        float share = getHealth() / getMaxHealth();
        if (phase() == 1 && share <= STAND_AT) setPhase(2);
        else if (phase() == 2 && share <= OVERTIME_AT && Resonance.dissonant(level.getServer())) setPhase(3);
    }

    @Override
    protected void phaseBeat(int from, int to) {
        if (!(level() instanceof ServerLevel level)) return;
        dropBlows();
        moves.cancel();
        yard.cancel();
        if (knotted() != 0) wrench(level);
        if (to == 2) standingOrder(level);
        else if (to == 3) ForemanRig.sound(level, position(), ForemanRig.S_WHISTLE, 6.0F, 1.4F);
    }

    /**
     * Standing Order (§ The memorable moment): the lamp flares, the whistle holds, every head swings back to the mast;
     * the chassis rises in three heaves, limp booms driven in as legs; the furnace bangs open and the lamp chalks every
     * player amber in turn. {@link ForemanRig#STAND_TICKS} ticks, unhurt, nothing else lands.
     */
    void standingOrder(ServerLevel level) {
        scene = ForemanRig.STAND_TICKS;
        act(Act.STAND);
        ForemanRig.sound(level, position(), ForemanRig.S_STAND, 6.0F, 0.8F);
        for (int heave = 0; heave < 3; heave++) {
            windup(30 + heave * 30, null, () -> {
                level.sendParticles(ForemanRig.fx(ForemanRig.P_SAND), getX(), getY() + 4.0, getZ(), 60, 3.0, 1.0, 3.0, 0.2);
                BossImpact.shake(level, position(), 40.0, 0.6F, 12);
            });
        }
        List<Player> ps = players();
        for (int i = 0; i < ps.size(); i++) {
            Player p = ps.get(i);
            windup(110 + i, null, () -> {
                level.sendParticles(ForemanRig.AMBER, p.getX(), p.getY() + p.getBbHeight() + 0.6, p.getZ(), 12, 0.2, 0.2, 0.2, 0.0);
                ForemanRig.sound(level, p.position(), ForemanRig.S_CHALK, 1.0F, 0.8F);
            });
        }
    }

    /** Nobody in the yard for {@link #RESET} ticks: it crawls home and heals to the top of its phase. */
    private boolean resetIfEmpty(ServerLevel level) {
        empty = players().isEmpty() ? empty + 1 : 0;
        if (empty < RESET) return false;
        if (empty == RESET) {
            dropBlows();
            moves.cancel();
            if (knotted() != 0) wrench(level);
            laid.undoAll(level);
            yard.cancel();
            yard.giveBack(level);
            yard.raise(level, centre()); // the yard put right: stacks whole again
            getNavigation().moveTo(centre().x, centre().y, centre().z, 1.0);
        }
        float top = getMaxHealth() * (phase() == 1 ? 1.0F : phase() == 2 ? STAND_AT : OVERTIME_AT);
        if (tickCount % 20 == 0 && getHealth() < top) setHealth(Math.min(top, getHealth() + getMaxHealth() * RESET_HEAL));
        return true;
    }

    @Override
    protected void onReveal(int ticks) {
        act(Act.SUMMON);
        if (ticks < ForemanRig.SUMMON_TICKS) windup(ForemanRig.SUMMON_TICKS, null, () -> {});
    }

    @Override
    public boolean playSummon() {
        handleEntityEvent(Act.SUMMON.event);
        return true;
    }

    @Override
    public void die(DamageSource source) {
        if (muster.holdsDeath()) return; // its share of the Concord's bar is spent: it lies spent, and drops nothing
        super.die(source);
        if (level() instanceof ServerLevel server) {
            laid.undoAll(server);
            yard.giveBack(server);
            ForemanRig.sound(server, position(), ForemanRig.S_DEATH, 5.0F, 1.0F);
            FoundryData.get(server.getServer()).setFlag(FLAG);
            Resonance.bossFell(server.getServer(), FLAG);
            server.getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("exile_frontier.boss.crane_foreman.defeated"), false);
        }
    }

    @Override
    protected int deathTicks() {
        return ForemanRig.DEATH_TICKS;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (!ForemanRig.play(this, id)) super.handleEntityEvent(id);
    }

    /** Its booms reach 14 from their shoulders; standing, its lamp is 20 up. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(18.0, 16.0, 18.0);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        booms.save(tag);
        muster.save(tag);
        yard.save(tag);
        laid.save(tag, "ForemanLaid");
        if (centre != null) {
            tag.putDouble("CentreX", centre.x);
            tag.putDouble("CentreY", centre.y);
            tag.putDouble("CentreZ", centre.z);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        booms.load(tag);
        muster.load(tag);
        yard.load(tag, level());
        entityData.set(LIMP, booms.limpMask());
        laid.load(tag, "ForemanLaid");
        if (tag.contains("CentreX")) centre = new Vec3(tag.getDouble("CentreX"), tag.getDouble("CentreY"), tag.getDouble("CentreZ"));
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        ForemanRig.register(this, controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    /** S3 The Engine Wakes plays first: dust off the hangar roof, its lamps coming on, its eye lighting (#1257). */
    @Override
    protected net.minecraft.resources.ResourceLocation preludeScene() {
        return com.cybersicilian.exile_frontier.boss.BossScenes.ENGINE_WAKES;
    }
}
