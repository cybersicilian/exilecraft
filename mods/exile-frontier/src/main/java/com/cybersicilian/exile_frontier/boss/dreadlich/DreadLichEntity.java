package com.cybersicilian.exile_frontier.boss.dreadlich;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossArena;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.dreadlich.DreadLichRig.Act;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.PartedBoss;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The Dread Lich (docs/bosses/28-dread-lich.md): an Act 6 side boss in a Dread Land's Sepulchre, the graveyard's sexton
 * who kept the roll of its dead and would not leave it. His verb is the group's: <b>shut the graves</b>. Nine graves
 * ring the court ({@link GraveSet}); in phase one he is ×{@link #OPEN_HIT} while any lid is open; when he dissolves the
 * ghost fire runs over the graves, nine, then three, then one lit, and he re-forms at the last: whole and healed if its
 * lid is open, <b>Unmade</b> (stunned, ×{@link #UNMADE_HIT}) if it is shut.
 *
 * <p>Phases: the Register (to {@link #ROLL}), the Roll (the ribs crack off; a dissolve at its start; to
 * {@link #LAST_PAGE}), the Last Page (the right arm breaks; dissolves at its start and at {@link #SECOND_DISSOLVE}, the
 * Roll Call at {@link #ROLL_CALL}); Dissonant's fourth at {@link #DISSONANT}. Attacks in {@link DreadLichAttacks}; his
 * rig in {@link DreadLichRig}; his finisher, Entomb ({@link DreadLichFinisher}), is freed by shutting any lid.
 *
 * <p>The Sexton's Register laid open on the Sepulchre's lectern calls him ({@link Sepulchre#call}) and he reads the
 * court's own nine lids ({@link GraveLidBlock}); the boss call or a spawn egg brings him where it is used, and there he
 * digs his graves and lids them himself. The Roll Call's wraiths are {@link DreadWraithEntity}.
 */
public class DreadLichEntity extends PartedBoss implements GeoEntity {
    public static final String FLAG = "boss/dread_lich";
    static final float ROLL = 0.65F, LAST_PAGE = 0.30F, ROLL_CALL = 0.20F, SECOND_DISSOLVE = 0.12F, DISSONANT = 0.10F;
    static final float OPEN_HIT = 0.5F, UNMADE_HIT = 2.5F, REFORM_HEAL = 0.08F, WRAITH_HEAL = 0.01F;
    static final int UNMADE_CLOSED = 6;
    /** From this many players a second grave lights at a dissolve's end (plan § Difficulty: eight). */
    static final int CROWD = 8;
    static final double LEASH = 22.0, SEAL = 20.0, PRESENT = 30.0;
    static final int RESET = 300;
    /** The dissolve's clock: all nine lit, three lit at {@link #THREE_LIT} (solo {@link #THREE_LIT_SOLO}), one at {@link #ONE_LIT}. */
    static final int THREE_LIT = 60, THREE_LIT_SOLO = 80, ONE_LIT = 100;
    private static final float TURN = 6.0F;
    private static final double APPROACH = 6.0;

    enum Blow {
        COLD_SKULL, CHILL, OSSUARY, WAIL;

        final ResourceKey<DamageType> type = ResourceKey.create(Registries.DAMAGE_TYPE,
                ExileFrontier.id("dread_lich_" + name().toLowerCase(Locale.ROOT)));
    }

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private final BossArena arena = new BossArena(LEASH);
    private final GraveSet graves = new GraveSet();
    private final DreadLichAttacks attacks = new DreadLichAttacks(this);
    private final ShallowDead shallow = new ShallowDead(this);
    /** The grave whose lid was shut last (Dissonant's Borrowed Lids), or -1. */
    private int lastShut = -1;
    private int empty;
    private int unmade;
    /** A dissolve running: ticks into it, or -1; the graves lit at its three-second mark, and the last lit. */
    private int dissolve = -1;
    private final List<Integer> lit = new ArrayList<>();
    /** Dissonant: the grave whose lid opened itself this dissolve, which he settles on; or -1. */
    private int borrowed = -1;
    private boolean secondDissolveDone;
    /**
     * The Hollow counter (#3201; Ian's call, taken provisionally as the reading that counters the group): Unmade twice
     * in one phase in a Hollow world, he reads from the register, and for the rest of that phase a shut lid no longer
     * binds him; he re-forms whole however the lids lie. Shown with a page turn and a line, never silent.
     */
    private int unmadeThisPhase;
    private boolean registerRead;
    static final int HOLLOW_COUNTER_AT = 2;
    /** The Roll Call running: ticks into it, or -1. */
    private int rollCall = -1;
    private boolean rollCallDone;
    private final List<DreadWraithEntity> wraiths = new ArrayList<>();
    /** The lectern the Register lies open on, when the Sepulchre called him; a kill spends the book. */
    private @Nullable BlockPos lectern;
    /** A lid's slide: quick in the Register, 1.5 seconds from the Roll, 1 second with {@link #CROWD} players. */
    static final int LID_REGISTER = 10, LID_ROLL = 30, LID_CROWD = 20;
    static final String S_RISE = "entity.dread_lich.rise", S_DISSOLVE = "entity.dread_lich.dissolve",
            S_REFORM = "entity.dread_lich.reform", S_UNMADE = "entity.dread_lich.unmade", S_PAGE = "entity.dread_lich.page",
            S_ROLLCALL = "entity.dread_lich.rollcall", S_CRACK = "entity.dread_lich.crack", S_DEATH = "entity.dread_lich.death";

    public DreadLichEntity(EntityType<? extends DreadLichEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_10, SEAL);
    }

    /** Level 48, an Act 6 side boss. His attack damage is Wail of Names, the unit his other blows are weighed in. */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 8000.0)
                .add(Attributes.ARMOR, 10.0)
                .add(Attributes.ARMOR_TOUGHNESS, 4.0)
                .add(Attributes.ATTACK_DAMAGE, 16.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.18)
                .add(Attributes.FOLLOW_RANGE, 40.0)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return DreadLichRig.PARTS;
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    // ---- what his attacks ask ----

    boolean busy() {
        return windingUp() || dissolve >= 0 || unmade > 0 || rollCall >= 0;
    }

    void face(Vec3 at) {
        double dx = at.x - getX(), dz = at.z - getZ();
        if (dx * dx + dz * dz < 1.0E-4) return;
        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    /** The lantern on his staff's crook, where the Cold Skull leaves him: up and off his right side. */
    Vec3 lanternAt() {
        Vec3 right = Vec3.directionFromRotation(0.0F, getYRot() + 90.0F);
        return position().add(right.scale(0.75)).add(Vec3.directionFromRotation(0.0F, getYRot()).scale(0.4)).add(0.0, 5.3, 0.0);
    }

    /** Nothing solid between his chest and {@code p}: a headstone is cover. */
    boolean clearTo(Player p) {
        Vec3 from = position().add(0.0, 2.8, 0.0);
        return level().clip(new ClipContext(from, p.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this))
                .getType() == HitResult.Type.MISS;
    }

    GraveSet graves() {
        return graves;
    }

    ShallowDead shallow() {
        return shallow;
    }

    void windUp(int ticks, @Nullable GroundTell mark, Runnable land) {
        windup(ticks, mark, land);
    }

    void act(Act act) {
        level().broadcastEntityEvent(this, act.event);
        parts().play(act.clip);
    }

    List<Player> players(double radius) {
        return level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(radius, 8.0, radius),
                p -> p.isAlive() && !p.isSpectator() && !p.isCreative());
    }

    float damage(float weight) {
        return (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * weight;
    }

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

    /** Where his nine lids lie while he is fought: what a helping hand looks for (the fortress's freed prisoners). */
    public List<BlockPos> graveMouths() {
        return graves.mouths();
    }

    public void setCentre(BlockPos centre) {
        arena.setCentre(centre);
    }

    /**
     * What called him: the Sepulchre's lectern, where the Register lies open until he falls, or the throne of the
     * Fortress of Solitude, which keeps a Signet the same way.
     */
    public void calledAt(BlockPos lectern) {
        this.lectern = lectern;
    }

    /** Ticks a lid takes to slide shut now (plan § Phase 2, § Difficulty). */
    int lidTicks() {
        if (phase() < 2) return LID_REGISTER;
        return players(PRESENT).size() >= CROWD ? LID_CROWD : LID_ROLL;
    }

    // ---- blows on him ----

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide) return super.hurt(source, amount);
        if (dissolve >= 0) return false; // ash: nothing to strike
        if (ShallowDead.ours(source.getEntity())) return false; // the dead he raised do him no harm
        if (phase() == 1 && graves.anyOpen()) amount *= OPEN_HIT;
        if (unmade > 0) amount *= UNMADE_HIT;
        return super.hurt(source, amount);
    }

    // ---- his fight ----

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level) || revealing()) return;
        if (!graves.placed()) graves.dig(level, arena.centre().equals(BlockPos.ZERO) ? blockPosition() : arena.centre());
        graves.read(level, shut -> lidShut(level, shut));
        if (dissolve < 0 && tickCount % 10 == 0 && graves.inPit(blockPosition())) { // an open mouth never holds him
            Vec3 out = graves.beside(graves.nearest(position()));
            teleportTo(out.x, out.y, out.z);
        }
        attacks.tickHazards(level);
        if (unmade > 0 && --unmade == 0) act(Act.REFORM);
        if (dissolve >= 0) {
            tickDissolve(level);
            return;
        }
        if (rollCall >= 0) {
            tickRollCall(level);
            return;
        }
        if (resetIfEmpty(level)) return;
        if (busy()) return;
        phases(level);
        if (dissolve >= 0 || rollCall >= 0) return;
        if (arena.pullHome(this)) return;
        LivingEntity target = getTarget();
        if (target != null && target.isAlive()) approach(target);
        attacks.tick(level);
    }

    private void approach(LivingEntity target) {
        float want = (float) (Mth.atan2(target.getZ() - getZ(), target.getX() - getX()) * Mth.RAD_TO_DEG) - 90.0F;
        float yaw = Mth.approachDegrees(getYRot(), want, TURN);
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
        if (distanceTo(target) <= APPROACH) getNavigation().stop();
        else if (tickCount % 10 == 0) getNavigation().moveTo(target, 0.8);
    }

    private void phases(ServerLevel level) {
        float share = getHealth() / getMaxHealth();
        if (phase() < 2 && share <= ROLL) {
            setPhase(2);
            beginDissolve(level);
        } else if (phase() < 3 && share <= LAST_PAGE) {
            setPhase(3);
            beginDissolve(level);
        } else if (phase() >= 3 && !rollCallDone && share <= ROLL_CALL) {
            beginRollCall(level);
        } else if (phase() >= 3 && !secondDissolveDone && share <= SECOND_DISSOLVE) {
            secondDissolveDone = true;
            beginDissolve(level);
        } else if (phase() < 4 && share <= DISSONANT && Resonance.dissonant(level.getServer())) {
            setPhase(4);
        }
    }

    /** Each phase's beat: the Roll cracks the ribs off; the Last Page breaks the right arm (Cold Skull ends). */
    @Override
    protected void phaseBeat(int from, int to) {
        if (!(level() instanceof ServerLevel level)) return;
        unmadeThisPhase = 0;
        registerRead = false;
        level.sendParticles(DreadLichRig.fx(DreadLichRig.P_FIRE), getX(), getY() + 3.0, getZ(), 30, 0.6, 0.8, 0.6, 0.04);
        BossImpact.shake(level, position(), 24.0, 0.4F, 16);
        switch (to) {
            case 2 -> parts().shatter(DreadLichRig.RIBS, false);
            case 3 -> {
                if (!parts().broken(DreadLichRig.ARM_R)) parts().shatter(DreadLichRig.ARM_R, false);
            }
            default -> reel(30);
        }
    }

    // ---- the dissolve ----

    private void beginDissolve(ServerLevel level) {
        dropBlows();
        dissolve = 0;
        lit.clear();
        borrowed = -1;
        if (phase() >= 4 && lastShut >= 0 && !graves.open(lastShut)) { // Borrowed Lids: the last lid shut opens itself
            borrowed = lastShut;
            graves.unseal(level, borrowed); // it slides open with its own creak
        }
        act(Act.DISSOLVE);
        BossSound.play(level, position(), S_DISSOLVE, 3.0F, 1.0F);
    }

    /**
     * The ghost fire over the graves: all nine, then three, then one (the second dissolve of the Last Page: two, then
     * one more). The lit graves are drawn, never hidden; he re-forms at the end at the last lit, Unmade if every lit
     * grave's lid is shut by then.
     */
    private void tickDissolve(ServerLevel level) {
        dissolve++;
        boolean second = secondDissolveDone && phase() >= 3;
        int three = players(PRESENT).size() <= 1 ? THREE_LIT_SOLO : THREE_LIT;
        if (dissolve == three) {
            List<Integer> first = pick(second ? 2 : 3, false);
            lit.clear();
            lit.addAll(first);
        } else if (dissolve == ONE_LIT) {
            List<Integer> last = borrowed >= 0 ? List.of(borrowed) : pick(1, second);
            if (!second) lit.clear();
            lit.addAll(last);
            if (players(PRESENT).size() >= CROWD) lit.addAll(pick(1, true)); // eight or more: a second grave lights
        }
        if (dissolve % 4 == 0) {
            for (int g = 0; g < graves.size(); g++) {
                if (dissolve >= three && !lit.contains(g)) continue;
                Vec3 at = graves.at(g);
                level.sendParticles(DreadLichRig.fx(DreadLichRig.P_FIRE), at.x, at.y + 0.2, at.z, 3, 0.3, 0.2, 0.3, 0.01);
            }
        }
        if (dissolve < ONE_LIT + DreadLichRig.DISSOLVE_TICKS) return;
        reform(level);
    }

    /**
     * {@code n} graves at random, without repeats: from those lit now ({@code fresh} false; every grave when none is), or
     * from those not lit ({@code fresh} true: the Last Page's one more).
     */
    private List<Integer> pick(int n, boolean fresh) {
        List<Integer> from = new ArrayList<>();
        for (int g = 0; g < graves.size(); g++) {
            if (fresh ? !lit.contains(g) : lit.isEmpty() || lit.contains(g)) from.add(g);
        }
        List<Integer> out = new ArrayList<>(n);
        while (out.size() < n && !from.isEmpty()) out.add(from.remove(getRandom().nextInt(from.size())));
        return out;
    }

    private void reform(ServerLevel level) {
        dissolve = -1;
        int at = borrowed >= 0 ? borrowed : lit.isEmpty() ? graves.nearest(position()) : lit.get(lit.size() - 1);
        borrowed = -1;
        if (at >= 0) {
            Vec3 to = graves.beside(at); // he stands out of it, onto the floor beside its mouth
            teleportTo(to.x, to.y, to.z);
        }
        boolean allShut = !lit.isEmpty();
        for (int g : lit) allShut &= !graves.open(g);
        lit.clear();
        if (allShut && !registerRead) unmake(level);
        else {
            act(Act.REFORM);
            heal(getMaxHealth() * REFORM_HEAL);
            BossSound.play(level, position(), S_REFORM, 3.0F, 1.0F);
        }
    }

    private void unmake(ServerLevel level) {
        act(Act.UNMADE);
        unmade = DreadLichRig.UNMADE_TICKS;
        BossSound.play(level, position(), S_UNMADE, 3.0F, 1.0F);
        BossImpact.shake(level, position(), 20.0, 0.5F, 14);
        if (++unmadeThisPhase >= HOLLOW_COUNTER_AT && !registerRead && Resonance.hollow(level.getServer())) {
            registerRead = true; // the Hollow counter: he reads, and the lids stop binding him this phase
            BossSound.play(level, position(), S_PAGE, 3.0F, 0.8F);
            com.cybersicilian.exile_core.cue.Cue.say(this, net.minecraft.network.chat.Component.translatable(
                    "exile_frontier.boss.dread_lich.register_read"));
        }
    }

    // ---- the Roll Call ----

    /**
     * The Roll Call, once, at {@link #ROLL_CALL}: he reads, and on each of nine drum beats a lid slams open and a wraith
     * ({@link DreadWraithEntity}) pours out and drifts to him. The drum is the tell. A wraith that reaches him heals
     * him {@link #WRAITH_HEAL}; shut its lid and it is drawn back in. When the reading ends the wraiths still out reach
     * him at once, and with {@link #UNMADE_CLOSED} or more lids shut he is Unmade.
     */
    private void beginRollCall(ServerLevel level) {
        rollCallDone = true;
        dropBlows();
        rollCall = 0;
        act(Act.ROLLCALL);
        BossSound.play(level, position(), S_PAGE, 3.0F, 1.0F);
    }

    /** A wraith reached him: 1% back. */
    void wraithHome(ServerLevel level, DreadWraithEntity wraith) {
        wraiths.remove(wraith);
        heal(getMaxHealth() * WRAITH_HEAL);
        level.sendParticles(DreadLichRig.fx(DreadLichRig.P_WISP), getX(), getY() + 2.5, getZ(), 12, 0.4, 0.6, 0.4, 0.02);
    }

    private void clearWraiths() {
        wraiths.forEach(DreadWraithEntity::discard);
        wraiths.clear();
    }

    private void tickRollCall(ServerLevel level) {
        rollCall++;
        int t = rollCall - DreadLichRig.ROLL_FIRST;
        if (t >= 0 && t % DreadLichRig.ROLL_BEAT == 0 && t / DreadLichRig.ROLL_BEAT < Math.min(DreadLichRig.ROLL_BEATS, graves.size())) {
            int g = t / DreadLichRig.ROLL_BEAT;
            graves.unseal(level, g); // the lid slams open with its own creak
            BossSound.play(level, position(), S_ROLLCALL, 4.0F, 1.0F); // the drum
            wraiths.add(DreadWraithEntity.pour(level, this, g, graves.at(g)));
        }
        int end = DreadLichRig.ROLL_FIRST + DreadLichRig.ROLL_BEAT * DreadLichRig.ROLL_BEATS + 40;
        if (rollCall < end) return;
        rollCall = -1;
        for (DreadWraithEntity w : List.copyOf(wraiths)) { // the reading is over: those still out reach him
            if (w.isAlive()) wraithHome(level, w);
            w.discard();
        }
        wraiths.clear();
        if (graves.closedCount() >= UNMADE_CLOSED) unmake(level);
    }

    /** A lid shut: whoever Entomb holds is thrown out of their grave (any lid will do but the one they are under). */
    private void lidShut(ServerLevel level, int grave) {
        finisher().free();
        lastShut = grave;
        shallow.lidShut(level, grave);
        for (DreadWraithEntity w : List.copyOf(wraiths)) { // its wraith is drawn back in
            if (w.grave() != grave) continue;
            wraiths.remove(w);
            if (w.isAlive()) w.drawBack(level, graves.at(grave));
        }
        Vec3 at = graves.at(grave);
        level.sendParticles(DreadLichRig.fx(DreadLichRig.P_DUST), at.x, at.y + 0.1, at.z, 10, 0.4, 0.1, 0.4, 0.03);
    }

    private boolean resetIfEmpty(ServerLevel level) {
        empty = players(PRESENT).isEmpty() ? empty + 1 : 0;
        if (empty < RESET) return false;
        graves.fill(level);
        attacks.reset();
        shallow.clear(level);
        clearWraiths();
        discard(); // the Register stays open on the lectern: a bare hand there calls him again
        return true;
    }

    @Override
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {
        if (!(level() instanceof ServerLevel level)) return;
        level.sendParticles(DreadLichRig.fx(DreadLichRig.P_DUST), at.x, at.y, at.z, 24, 0.4, 0.4, 0.4, 0.06);
        if (source != null && isAlive() && dissolve < 0 && unmade <= 0 && rollCall < 0) {
            dropBlows(); // struck off him, not cracked off by a phase: he reels (the stagger clip)
            act(Act.STAGGER);
            reel(DreadLichRig.STAGGER_TICKS);
        }
        if (DreadLichRig.STAFF.equals(zone)) shallow.clear(level); // the staff broken, Raise the Shallow is gone
        switch (zone) { // iron rings low, bone in the middle, linen high
            case DreadLichRig.RIBS, DreadLichRig.STAFF -> BossSound.play(level, at, S_CRACK, 2.5F, 0.6F);
            case DreadLichRig.ARM_R -> BossSound.play(level, at, S_CRACK, 2.5F, 1.0F);
            default -> BossSound.play(level, at, S_CRACK, 2.0F, 1.5F);
        }
    }

    /** The reveal: he stands up out of the central grave over the rise clip's 80 ticks. */
    @Override
    protected void onReveal(int ticks) {
        act(Act.RISE);
        if (level() instanceof ServerLevel level) BossSound.play(level, position(), S_RISE, 3.0F, 1.0F);
        if (ticks < DreadLichRig.RISE_TICKS) windup(DreadLichRig.RISE_TICKS, null, () -> {});
    }

    @Override
    public boolean playSummon() {
        handleEntityEvent(Act.RISE.event);
        return true;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel server) {
            shallow.clear(server);
            clearWraiths();
            graves.fill(server);
            if (lectern != null) {
                SextonsLecternBlock.spend(server, lectern); // a kill spends the Register
                com.cybersicilian.exile_frontier.boss.lichlord.LichThroneBlock.spend(server, lectern); // or the Signet
            }
            BossSound.play(server, position(), S_DEATH, 3.0F, 1.0F);
            FoundryData.get(server.getServer()).setFlag(FLAG);
            Resonance.bossFell(server.getServer());
            server.getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("exile_frontier.boss.dread_lich.defeated"), false);
        }
    }

    @Override
    protected int deathTicks() {
        return DreadLichRig.DEATH_TICKS;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (!DreadLichRig.play(this, id)) super.handleEntityEvent(id);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(1.5, 1.5, 1.5);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        arena.save(tag);
        graves.save(tag);
        tag.putBoolean("LichRollCalled", rollCallDone);
        tag.putBoolean("LichSecondDissolve", secondDissolveDone);
        tag.putInt("LichLastShut", lastShut);
        tag.putInt("LichUnmadeThisPhase", unmadeThisPhase);
        tag.putBoolean("LichRegisterRead", registerRead);
        if (lectern != null) tag.put("LichLectern", net.minecraft.nbt.NbtUtils.writeBlockPos(lectern));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        arena.load(tag);
        if (level() instanceof ServerLevel level) graves.load(level, tag);
        rollCallDone = tag.getBoolean("LichRollCalled");
        secondDissolveDone = tag.getBoolean("LichSecondDissolve");
        lastShut = tag.contains("LichLastShut") ? tag.getInt("LichLastShut") : -1;
        unmadeThisPhase = tag.getInt("LichUnmadeThisPhase");
        registerRead = tag.getBoolean("LichRegisterRead");
        lectern = net.minecraft.nbt.NbtUtils.readBlockPos(tag, "LichLectern").orElse(null);
    }

    // ---- GameTests ----

    /** GameTests: a dissolve now, whatever his health. */
    void dissolveForTest() {
        if (level() instanceof ServerLevel level) beginDissolve(level);
    }

    /** GameTests: the graves lit now (empty before the three-second mark). */
    List<Integer> litForTest() {
        return List.copyOf(lit);
    }

    boolean dissolving() {
        return dissolve >= 0;
    }

    boolean unmade() {
        return unmade > 0;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        DreadLichRig.register(this, controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
