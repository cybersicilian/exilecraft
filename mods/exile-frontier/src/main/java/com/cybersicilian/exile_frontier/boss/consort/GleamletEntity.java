package com.cybersicilian.exile_frontier.boss.consort;

import com.cybersicilian.exile_frontier.boss.consort.GleamConsortEntity.Blow;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * A gleamlet (docs/bosses/12-gleam-consort.md § Adds; #3147, not compiled): a small slime with a prism in it, hatched
 * where a falling star lands. It has one want, to get back into the Consort:
 * <ul>
 *   <li>it hops for the Consort at about {@link #PACE} blocks a tick (slower than walking) and, within
 *   {@link #MERGE}, merges: the Consort heals 2% and its next fan throws two more shards;</li>
 *   <li>while the Consort is burdened it clings to the cradle instead, and each one clinging (three at most) takes a
 *   quarter off every cut ({@link ConsortSwallow#taken});</li>
 *   <li>a shard that enters it leaves as three ({@link GleamShard}), and the lance through it splits in two;</li>
 *   <li>touching it is 6%; it dies in three blows, whatever the blow.</li>
 * </ul>
 * It wears its own model ({@code geo/entity/gleamlet.geo.json}), which ships with no clips yet: it is carried by its
 * hops alone until a hop and a cling are keyed (art owed). With its Consort gone it does nothing but fade.
 */
public class GleamletEntity extends Monster implements GeoEntity {
    static final double PACE = 0.12, MERGE = 2.5, CLING = 3.5;
    static final float HEALTH = 24.0F, HIT = 8.0F, TOUCH = 0.17F;
    static final int CLING_MAX = 3, ORPHAN = 100;

    private @Nullable UUID consortId;
    private int hop, lit, orphan, touchAt;
    private boolean clinging;
    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);

    public GleamletEntity(EntityType<? extends GleamletEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, HEALTH).add(Attributes.FOLLOW_RANGE, 32.0);
    }

    /** Hatches one at {@code at} for {@code consort}. Null when it has no room for another. */
    static @Nullable GleamletEntity hatch(ServerLevel level, GleamConsortEntity consort, Vec3 at) {
        if (of(level, consort).size() >= cap(consort)) return null;
        GleamletEntity g = FrontierRegistries.GLEAMLET.get().create(level);
        if (g == null) return null;
        g.consortId = consort.getUUID();
        g.moveTo(at.x, at.y, at.z, consort.getRandom().nextFloat() * 360.0F, 0.0F);
        g.setHealth(HEALTH);
        g.setPersistenceRequired();
        level.addFreshEntity(g);
        level.sendParticles(ConsortRig.fx(ConsortRig.P_GLINT), at.x, at.y + 0.5, at.z, 12, 0.3, 0.3, 0.3, 0.05);
        return g;
    }

    /** How many may stand at once: six, three against one player, eight against eight. */
    static int cap(GleamConsortEntity consort) {
        int players = consort.players(GleamConsortEntity.PRESENT).size();
        return players <= 1 ? 3 : players >= 8 ? 8 : 6;
    }

    /** The Consort's living gleamlets. */
    static List<GleamletEntity> of(ServerLevel level, GleamConsortEntity consort) {
        return level.getEntitiesOfClass(GleamletEntity.class,
                consort.getBoundingBox().inflate(GleamConsortEntity.PRESENT + 8.0, 24.0, GleamConsortEntity.PRESENT + 8.0),
                g -> g.isAlive() && consort.getUUID().equals(g.consortId));
    }

    /** How many cling to the cradle now (three at most count). */
    static int clinging(ServerLevel level, GleamConsortEntity consort) {
        int n = 0;
        for (GleamletEntity g : of(level, consort)) if (g.clinging) n++;
        return Math.min(n, CLING_MAX);
    }

    /** Takes every one of its gleamlets down (its death, a reset). */
    static void clear(ServerLevel level, GleamConsortEntity consort) {
        for (GleamletEntity g : of(level, consort)) g.fade(level);
    }

    boolean serves(GleamConsortEntity consort) {
        return consort.getUUID().equals(consortId);
    }

    /** It turns its prism to the Consort and glows white: a fan or the lance will pass through it. */
    void light(int ticks) {
        lit = Math.max(lit, ticks);
        setGlowingTag(true);
    }

    private void fade(ServerLevel level) {
        level.sendParticles(ConsortRig.fx(ConsortRig.P_MOTE), getX(), getY() + 0.5, getZ(), 10, 0.3, 0.3, 0.3, 0.02);
        discard();
    }

    @Override
    protected void registerGoals() {
        // No wants of its own: it is moved by its own step below.
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level)) return;
        if (lit > 0 && --lit == 0) setGlowingTag(false);
        Entity found = consortId == null ? null : level.getEntity(consortId);
        if (!(found instanceof GleamConsortEntity consort) || !consort.isAlive()) {
            if (++orphan >= ORPHAN) fade(level);
            return;
        }
        orphan = 0;
        touch(level, consort);
        double d = distanceTo(consort);
        boolean cradle = consort.swallow().burdened();
        if (cradle && (clinging || d <= CLING && clinging(level, consort) < CLING_MAX)) {
            cling(consort);
            return;
        }
        clinging = false;
        setNoGravity(false);
        if (!cradle && !consort.veiled() && d <= MERGE + consort.getBbWidth() / 2.0) {
            consort.heal(consort.getMaxHealth() * 0.02F);
            consort.attacks().merged();
            ConsortRig.sound(level, position(), "gleamlet_merge", 1.5F, 1.0F);
            level.sendParticles(ConsortRig.fx(ConsortRig.P_DROP), getX(), getY() + 0.5, getZ(), 16, 0.3, 0.3, 0.3, 0.08);
            discard();
            return;
        }
        if (onGround() && --hop <= 0) {
            Vec3 to = new Vec3(consort.getX() - getX(), 0.0, consort.getZ() - getZ());
            if (to.lengthSqr() > 1.0E-4) {
                Vec3 push = to.normalize().scale(PACE * 2.1); // a hop of about two blocks each sixteen ticks
                setDeltaMovement(push.x, 0.42, push.z);
                hasImpulse = true;
                setYRot((float) (Math.atan2(to.z, to.x) * 180.0 / Math.PI) - 90.0F);
            }
            hop = 4;
        }
    }

    /** Stuck to the cradle's face, beside the doors: in reach of anyone cutting there. */
    private void cling(GleamConsortEntity consort) {
        clinging = true;
        setNoGravity(true);
        int slot = Math.floorMod(getId(), CLING_MAX) - 1;
        Vec3 fwd = Vec3.directionFromRotation(0.0F, consort.getYRot());
        Vec3 side = new Vec3(-fwd.z, 0.0, fwd.x);
        Vec3 at = consort.position().add(fwd.scale(consort.getBbWidth() / 2.0 + 0.4)).add(side.scale(slot * 1.3))
                .add(0.0, 1.2 + Math.abs(slot) * 0.6, 0.0);
        setPos(at.x, at.y, at.z);
        setDeltaMovement(Vec3.ZERO);
    }

    private void touch(ServerLevel level, GleamConsortEntity consort) {
        if (touchAt > 0) {
            touchAt--;
            return;
        }
        for (Player p : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(0.2),
                p -> p.isAlive() && !p.isSpectator() && !p.isCreative())) {
            if (consort.strike(p, Blow.TOUCH, TOUCH, 0.0)) touchAt = 20;
        }
    }

    /** Three blows, whatever the blow. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() instanceof GleamConsortEntity || source.getDirectEntity() instanceof GleamShard) return false;
        if (!source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) amount = Math.min(amount, HIT);
        return super.hurt(source, amount);
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        // Its model has no clips yet (art owed): nothing to play.
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (consortId != null) tag.putUUID("Consort", consortId);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        consortId = tag.hasUUID("Consort") ? tag.getUUID("Consort") : null;
    }
}
