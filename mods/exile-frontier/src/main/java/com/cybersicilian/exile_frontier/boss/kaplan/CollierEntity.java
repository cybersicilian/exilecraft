package com.cybersicilian.exile_frontier.boss.kaplan;

import com.cybersicilian.exile_commons.look.Wearer;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * One of Kaplan's colliers (docs/bosses/23-kaplan.md, "Who it is" and "Adds"): soot-black workers who followed him down
 * after the heat. Drawn by the shared look kit ({@link Wearer}, Exile Commons' {@code FolkRenderer}), in the collier's
 * outfit. Out of a fight they are the keep's garrison ({@link KeepGarrison}): each works the Bailey clamp it was set
 * at, tending it with a swing now and then, and turns on any player who has come in through the gate.
 *
 * <p>In his fight (#1942, not compiled) the same entity does two jobs and never attacks. A <b>pegger</b> walks to the
 * nearest bay missing a key and hammers one back in over {@link #HAMMER} ticks, with a loud, plain mallet ring. A
 * <b>stoker</b> carries a basket of charcoal from a Bailey clamp, through the Pit Gate and along the Span to his feet,
 * and Flares him if it gets there; killed on a bay, its basket spills burning coal ({@link #SPILL_HALF} either way,
 * {@link #SPILL_BURN} ticks; keys within 2 take 30%), one more way to cut a key. Both have a tenth of a player's
 * health in hits, fall into the Pit like anyone else, and leave when the fight ends.
 */
public class CollierEntity extends PathfinderMob implements Wearer {
    /** How far from its clamp it works. */
    static final int WORK_RANGE = 8;
    /** Ticks between the swings that show it tending the clamp. */
    private static final int TEND_EVERY = 40;
    private static final String HOME = "Clamp";

    /** What it does: the keep's garrison, or one of the fight's two jobs. */
    public enum Job { GARRISON, PEGGER, STOKER }

    static final int HAMMER = 60, SPILL_BURN = 60;
    static final double SPILL_HALF = 1.5, SPILL_KEYS = 2.0, STOKE_REACH = 6.0;
    static final float SPILL_KEY = 0.30F;
    /** Ticks a fight's collier waits for a Kaplan it can't find before it leaves. */
    private static final int LOST = 100;

    private static final EntityDataAccessor<Integer> JOB = SynchedEntityData.defineId(CollierEntity.class,
            EntityDataSerializers.INT);

    private @Nullable UUID boss;
    private int pegBay = -1, pegCorner = -1, hammered, lost;

    public CollierEntity(EntityType<? extends CollierEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 12.0).add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.FOLLOW_RANGE, 24.0).add(Attributes.ATTACK_DAMAGE, 3.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(JOB, Job.GARRISON.ordinal());
    }

    public Job job() {
        return Job.values()[Math.floorMod(entityData.get(JOB), Job.values().length)];
    }

    /** Sets it to a job in {@code him}'s fight: a tenth of an on-band player's health, and no quarrel with anyone. */
    void work(KaplanEntity him, Job job) {
        boss = him.getUUID();
        entityData.set(JOB, job.ordinal());
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(KaplanEntity.BAND * 0.1);
        setHealth(getMaxHealth());
        setTarget(null);
        setPersistenceRequired();
    }

    boolean worksFor(KaplanEntity him) {
        return him.getUUID().equals(boss);
    }

    /** The key it is hammering back in, as bay * 4 + corner, or -1. */
    int pegging() {
        return pegBay < 0 ? -1 : pegBay * KaplanArena.KEYS + pegCorner;
    }

    /** Sets the clamp it works. */
    void workAt(BlockPos clamp) {
        restrictTo(clamp, WORK_RANGE);
        setPersistenceRequired();
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.1, true) {
            @Override
            public boolean canUse() {
                return job() == Job.GARRISON && super.canUse();
            }
        });
        goalSelector.addGoal(4, new MoveTowardsRestrictionGoal(this, 0.8));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.5) {
            @Override
            public boolean canUse() {
                return job() == Job.GARRISON && super.canUse();
            }
        });
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false,
                e -> job() == Job.GARRISON && e instanceof Player p && KeepGarrison.insideWalls(this, p)));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (job() != Job.GARRISON) {
            labour();
            return;
        }
        if (getTarget() == null && hasRestriction() && tickCount % TEND_EVERY == 0
                && getRestrictCenter().distSqr(blockPosition()) <= (WORK_RANGE / 2) * (WORK_RANGE / 2)) {
            BlockPos clamp = getRestrictCenter();
            getLookControl().setLookAt(clamp.getX() + 0.5, clamp.getY() + 1.0, clamp.getZ() + 0.5);
            swing(InteractionHand.MAIN_HAND); // raking the clamp's turf
        }
    }

    /** The fight's jobs: a pegger's walk and hammering, a stoker's walk to his feet. */
    private void labour() {
        if (!(level() instanceof ServerLevel level)) return;
        KaplanEntity him = boss != null && level.getEntity(boss) instanceof KaplanEntity k && k.isAlive() && k.fighting() ? k : null;
        if (him == null) {
            if (++lost >= LOST) discard(); // the fight is over, or he was never here: back to the sheds
            return;
        }
        lost = 0;
        setTarget(null);
        KaplanArena arena = him.arena();
        if (getY() < arena.walkY() - 12.0) { // into the Pit, like anyone else
            hurt(damageSources().fellOutOfWorld(), Float.MAX_VALUE);
            if (isAlive()) discard();
            return;
        }
        if (job() == Job.STOKER) {
            Vec3 feet = him.feetAt();
            if (Math.hypot(getX() - feet.x, getZ() - feet.z) <= STOKE_REACH && Math.abs(getY() - feet.y) < 4.0) {
                him.actors().adds.stoked(level, this);
                return;
            }
            if (tickCount % 10 == 0) getNavigation().moveTo(feet.x, feet.y, feet.z, 1.0);
            return;
        }
        SpanBays bays = him.bays();
        if (pegBay >= 0 && (bays.state(pegBay) != SpanBays.Bay.STANDING || bays.keys(pegBay) == KaplanArena.KEYS)) pegBay = -1;
        if (pegBay < 0) {
            int[] key = bays.missingKey(getZ());
            hammered = 0;
            if (key == null) {
                if (tickCount % 20 == 0 && him.arena().landing().distanceTo(position()) > 6.0) {
                    Vec3 wait = arena.landing();
                    getNavigation().moveTo(wait.x, wait.y, wait.z, 0.9);
                }
                return;
            }
            pegBay = key[0];
            pegCorner = key[1];
        }
        Vec3 at = arena.key(pegBay, pegCorner);
        if (position().distanceTo(at) > 2.5) {
            hammered = 0;
            if (tickCount % 10 == 0) getNavigation().moveTo(at.x, at.y, at.z, 1.0);
            return;
        }
        getNavigation().stop();
        getLookControl().setLookAt(at.x, at.y + 0.5, at.z);
        if (hammered % 10 == 0) { // the mallet rings on the peg, loud and plain
            swing(InteractionHand.MAIN_HAND);
            com.cybersicilian.exile_frontier.boss.fx.BossSound.play(level, at, "entity.kaplan.key_crack", 3.0F, 1.6F);
            level.sendParticles(KaplanEntity.FX.get("iron_chip"), at.x, at.y + 0.6, at.z, 6, 0.2, 0.2, 0.2, 0.1);
        }
        if (++hammered >= HAMMER) {
            bays.repeg(level, pegBay, pegCorner);
            pegBay = -1;
            hammered = 0;
        }
    }

    /** A stoker killed on a bay spills its basket: burning coal there, and the keys beside it are cut. */
    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (job() != Job.STOKER || !(level() instanceof ServerLevel level) || boss == null
                || !(level.getEntity(boss) instanceof KaplanEntity him) || !him.fighting()) return;
        KaplanArena arena = him.arena();
        int bay = arena.bayAt(getZ());
        if (bay < 0 || !him.bays().standing(bay) || Math.abs(getX() - arena.x()) > KaplanArena.SPAN_HALF + 0.5
                || Math.abs(getY() - arena.walkY()) > 3.0) return;
        Vec3 at = new Vec3(getX(), arena.walkY(), getZ());
        him.actors().embers.spill(level, at, SPILL_HALF, SPILL_BURN);
        for (SpanKey k : him.actors().keys(level)) {
            if (k.position().distanceTo(at) <= SPILL_KEYS) k.strike(SPILL_KEY);
        }
        level.sendParticles(KaplanEntity.FX.get("coal"), at.x, at.y + 0.4, at.z, 30, 0.8, 0.3, 0.8, 0.1);
    }

    /** A stoker's basket of charcoal, glowing through the weave (a stand-in block until the basket is drawn). */
    @Override
    public ItemStack backItem() {
        return job() == Job.STOKER ? new ItemStack(Items.MAGMA_BLOCK) : ItemStack.EMPTY;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Job", job().ordinal());
        if (boss != null) tag.putUUID("Kaplan", boss);
        if (hasRestriction()) {
            tag.put(HOME, NbtUtils.writeBlockPos(getRestrictCenter()));
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(JOB, Math.floorMod(tag.getInt("Job"), Job.values().length));
        boss = tag.hasUUID("Kaplan") ? tag.getUUID("Kaplan") : null;
        NbtUtils.readBlockPos(tag, HOME).ifPresent(p -> restrictTo(p, WORK_RANGE));
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public UUID lookSeed() {
        return getUUID();
    }

    @Override
    public String outfit() {
        return "collier";
    }
}
