package com.cybersicilian.exile_frontier.boss.wyrm;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossArena;
import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.PartedBoss;
import com.cybersicilian.exile_frontier.boss.wyrm.WyrmRig.Act;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The Crucible Wyrm, Incandescent Serpent (docs/bosses/17-crucible-wyrm.md): a sea serpent of eighteen glass beads on
 * iron collars behind a crucible head, swimming laps in a basin of molten glass. Its verb is <b>ride it</b>: board a
 * lit bead and run its back while it swims, breaking beads as you go.
 *
 * <p>Slice 1 (#3104, not compiled): the body (one chained model, its bead shells and tail as parts,
 * {@link WyrmRig#PARTS}), its clips and cues, its rise for the omen, its finisher Fired ({@link WyrmFinisher}), and
 * phase one's blows ({@link WyrmAttacks}: the Breach, the Glass Spit of its own {@link KilnGlob}s, the Tail Lash). It
 * swims a lap of {@link #LAP} blocks about its centre at the plan's 0.25 blocks a tick, slowing to hold each tell, and
 * dives under for each phase change. Left for slice 2 (#3104): the ride itself (boarding windows, its back as a
 * surface, the roll and the catch), per-bead part entities that trail the head's path, the decks, rafts, bells and
 * Strand of the arena, the boiling sea, phase two and three's blows, Dissonant and Hollow.
 */
public class CrucibleWyrmEntity extends PartedBoss implements GeoEntity {
    public static final String FLAG = "boss/crucible_wyrm";
    /** Health shares where phase two (the sea boils) and phase three (the Strand) start. */
    static final float BOILS_AT = 0.65F, STRAND_AT = 0.30F;
    /** Its lap's radius about the basin's centre, its leash, the Hollow seal and who counts as present. */
    static final double LAP = 14.0, LEASH = 30.0, SEAL = 34.0, PRESENT = 40.0;
    static final int RESET = 200;
    /** Its swim, blocks a tick (the plan's ride speed), and while it holds a tell. */
    static final double SWIM = 0.25, HOLD = 0.06;
    /** Ticks it stays under the glass at a phase change (the plan's 100-tick boil). */
    static final int UNDER = 100;

    /** Its blows, each its own damage type ({@code exile_frontier:crucible_wyrm_<name>}), for the death message. */
    enum Blow {
        BREACH, GLOB, LASH, BUBBLE, BREATH, LUNGE;

        final ResourceKey<DamageType> type = ResourceKey.create(Registries.DAMAGE_TYPE,
                ExileFrontier.id("crucible_wyrm_" + name().toLowerCase(Locale.ROOT)));
    }

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private final BossArena arena = new BossArena(LEASH);
    private final WyrmAttacks attacks = new WyrmAttacks(this);
    private int empty;
    /** Where it is round its lap (radians) and ticks left under the glass. */
    private double around;
    private int under;

    public CrucibleWyrmEntity(EntityType<? extends CrucibleWyrmEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_20, SEAL);
        setNoGravity(true);
    }

    /**
     * Act 10's Reach boss, level 91, set as flat numbers until the first playtest. Its attack damage is the Breach's (30%
     * of an on-band player's health), the unit its other blows are weighed in.
     */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 5600.0)
                .add(Attributes.ARMOR, 10.0)
                .add(Attributes.ARMOR_TOUGHNESS, 4.0)
                .add(Attributes.FOLLOW_RANGE, 56.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.ATTACK_DAMAGE, 20.0);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return WyrmRig.PARTS;
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    // ---- what its parts ask ----

    /** Client: the share of its eighteen beads still whole; its glow dwindles bead by bead (the fight's progress). */
    public float beadsLeft() {
        int whole = 0;
        for (int i = 1; i <= WyrmRig.BEADS; i++) if (!parts().broken(WyrmRig.shell(i))) whole++;
        return whole / (float) WyrmRig.BEADS;
    }

    /** Under the glass (a phase change's dive): nothing hits it and it hits nothing. */
    public boolean under() {
        return under > 0;
    }

    WyrmAttacks attacks() {
        return attacks;
    }

    Vec3 home() {
        BlockPos c = arena.centre();
        return c.equals(BlockPos.ZERO) ? position() : Vec3.atBottomCenterOf(c);
    }

    public void setCentre(BlockPos centre) {
        arena.setCentre(centre);
    }

    /** Where its tail is: the chain lies behind the head along its heading, about twelve blocks long. */
    Vec3 tail() {
        return position().subtract(forward().scale(12.0));
    }

    Vec3 forward() {
        return Vec3.directionFromRotation(0.0F, getYRot()).multiply(1.0, 0.0, 1.0).normalize();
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

    /** Plays one of its clips everywhere: on every client by its event, and on its hitboxes here. */
    void act(Act act) {
        level().broadcastEntityEvent(this, act.event);
        parts().play(act.clip);
    }

    /** Players in the fight within {@code radius}. */
    List<Player> players(double radius) {
        return level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(radius, 10.0, radius),
                p -> p.isAlive() && !p.isSpectator() && !p.isCreative());
    }

    /** A blow on {@code victim}: its share of the Breach's damage; thrown {@code up} blocks (never toward the glass). */
    boolean strike(LivingEntity victim, Blow blow, float weight, double up) {
        DamageSource source = new DamageSource(level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(blow.type), this);
        if (!victim.hurt(source, (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * weight)) return false;
        if (up > 0.0) {
            victim.setDeltaMovement(victim.getDeltaMovement().multiply(0.3, 0.0, 0.3).add(0.0, 0.25 + up * 0.2, 0.0));
            victim.hurtMarked = true;
        }
        return true;
    }

    // ---- its fight ----

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (under > 0 && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        boolean hit = super.hurt(source, amount);
        if (hit && !level().isClientSide) attacks.struck(amount);
        return hit;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level) || revealing()) return;
        attacks.tickHazards(level);
        if (under > 0) {
            if (--under == 0) surface(level);
            return;
        }
        if (resetIfEmpty()) return;
        if (!windingUp()) phases();
        if (!attacks.leaping()) swim(windingUp() ? HOLD : SWIM * (1.0F - limbs().slow(parts())));
        attacks.tick(level);
    }

    /** On round its lap at {@code speed} blocks a tick, facing along it, its head at the glass. */
    private void swim(double speed) {
        Vec3 c = home();
        around += speed / LAP;
        Vec3 at = new Vec3(c.x + Math.cos(around) * LAP, c.y, c.z + Math.sin(around) * LAP);
        Vec3 ahead = new Vec3(c.x + Math.cos(around + 0.1) * LAP, c.y, c.z + Math.sin(around + 0.1) * LAP);
        setPos(at.x, at.y, at.z);
        setDeltaMovement(Vec3.ZERO);
        if (!windingUp()) face(ahead);
    }

    private void phases() {
        float share = getHealth() / getMaxHealth();
        if (phase() < 2 && share <= BOILS_AT) setPhase(2);
        else if (phase() < 3 && share <= STRAND_AT) setPhase(3);
    }

    /** Each phase change: the dive tell, and it sinks from tail to head and stays under {@link #UNDER} ticks. */
    @Override
    protected void phaseBeat(int from, int to) {
        if (!(level() instanceof ServerLevel level)) return;
        dropBlows();
        attacks.cancel();
        act(Act.DIVE_TELL);
        WyrmRig.sound(level, position(), WyrmRig.S_DIVE_TELL, 4.0F, 0.7F);
        windup(WyrmRig.DIVE_TELL_TICKS, null, () -> {
            act(Act.DIVE);
            under = UNDER + WyrmRig.DIVE_TICKS;
            WyrmRig.sound(level, position(), WyrmRig.S_BOIL, 4.0F, 0.6F);
        });
    }

    /** Up out of the glass a quarter-lap on, as it rose for the omen. */
    private void surface(ServerLevel level) {
        around += Math.PI / 2.0;
        swim(0.0);
        act(Act.SUMMON);
        windup(WyrmRig.SUMMON_TICKS / 2, null, () -> {});
        level.sendParticles(WyrmRig.fx(WyrmRig.P_SPLASH), getX(), getY() + 1.0, getZ(), 40, 2.0, 0.5, 2.0, 0.2);
    }

    /** No player near the basin for {@link #RESET} ticks: it swims on and heals 1% a second (the built pattern). */
    private boolean resetIfEmpty() {
        if (arena.centre().equals(BlockPos.ZERO)) return false;
        empty = players(PRESENT).isEmpty() ? empty + 1 : 0;
        if (empty < RESET) return false;
        swim(SWIM);
        if (tickCount % 20 == 0) heal(getMaxHealth() * 0.01F);
        return true;
    }

    @Override
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {
        if (!(level() instanceof ServerLevel level)) return;
        level.sendParticles(WyrmRig.fx(WyrmRig.P_SHARD), at.x, at.y, at.z, 30, 0.8, 0.6, 0.8, 0.2);
        level.sendParticles(WyrmRig.fx(WyrmRig.P_EMBER), at.x, at.y, at.z, 20, 0.6, 0.6, 0.6, 0.05);
        if (zone.startsWith("bead_") && zone.compareTo(WyrmRig.shell(4)) < 0) finisher().free(); // a coil bead breaks
        act(zone.startsWith("bead_") ? Act.SHATTER : Act.STAGGER);
        reel(10);
    }

    /** The reveal: it rises out of the glass over 80 ticks, held still while the bar fills. */
    @Override
    protected void onReveal(int ticks) {
        act(Act.SUMMON);
        if (ticks < WyrmRig.SUMMON_TICKS) windup(WyrmRig.SUMMON_TICKS, null, () -> {});
    }

    @Override
    public boolean playSummon() {
        handleEntityEvent(Act.SUMMON.event);
        return true;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        under = 0;
        if (level() instanceof ServerLevel server) {
            attacks.clear(server);
            WyrmRig.sound(server, position(), WyrmRig.S_DEATH, 4.0F, 1.0F);
            FoundryData.get(server.getServer()).setFlag(FLAG);
            Resonance.bossFell(server.getServer());
            server.getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("exile_frontier.boss.crucible_wyrm.defeated"), false);
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && level() instanceof ServerLevel server) attacks.clear(server);
        super.remove(reason);
    }

    @Override
    protected int deathTicks() {
        return WyrmRig.DEATH_TICKS;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (!WyrmRig.play(this, id)) super.handleEntityEvent(id);
    }

    /** Its chain runs twelve blocks behind the head and bends four either side. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(14.0, 4.0, 14.0);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        arena.save(tag);
        tag.putDouble("Around", around);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        arena.load(tag);
        around = tag.getDouble("Around");
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        WyrmRig.register(this, controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
