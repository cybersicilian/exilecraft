package com.cybersicilian.exile_frontier.boss.matriarch;

import com.cybersicilian.exile_frontier.boss.BossShot;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * A glob the Splinter Matriarch lobs at one player ({@link MatriarchStrikes}): <b>venom</b> from her fangs, or a
 * wad of <b>web</b> from her spinnerets. Each arcs (it drops, so it reads as a lob a player can sidestep) and leaves
 * a patch where it lands, on the floor under the spot if it struck a wall:
 * <ul>
 *   <li>venom stings what it hits and pools in a sour green puddle that poisons whoever stands in it;</li>
 *   <li>web hurts nothing and lies in a white patch that slows whoever wades through it (Slowness II). It slows; it
 *   never roots, so a player always walks out of it.</li>
 * </ul>
 * She and her brood are unharmed by either. Its own model ({@link BossShot}) has both looks, the kind its
 * {@link #look()}: a quivering drop of sour venom round a Resonance fleck, or a wad of lilac silk, spun, trailing threads.
 */
public class MatriarchGlob extends BossShot {
    /** A venom glob's sting, about 11% of an on-band player's health (rung 2, Act 1 gear), and its poison. */
    static final float VENOM_DAMAGE = 3.0F;
    private static final int VENOM_POISON = 60;
    /** The patches: radius in blocks, how long they lie, and each one's effect on whoever stands in it. */
    private static final float VENOM_RADIUS = 2.0F, WEB_RADIUS = 2.5F;
    private static final int VENOM_LIES = 120, WEB_LIES = 160;
    private static final DustParticleOptions VENOM = new DustParticleOptions(new Vector3f(0.62F, 0.78F, 0.25F), 1.1F);
    private static final int LIFE = 80;
    /** Its looks, the bones {@code look_0} and {@code look_1} of {@code matriarch_glob}. */
    private static final int VENOM_LOOK = 0, WEB_LOOK = 1;

    public MatriarchGlob(EntityType<? extends MatriarchGlob> type, Level level) {
        super(type, level);
    }

    private MatriarchGlob(Level level, LivingEntity owner, boolean web) {
        super(FrontierRegistries.MATRIARCH_GLOB.get(), owner, level);
        setLook(web ? WEB_LOOK : VENOM_LOOK);
    }

    /**
     * Lobs a glob from {@code from} to land on {@code at}, {@code speed} blocks a tick across the ground, its arc
     * worked out for vanilla's gravity and drag so it comes down on the spot.
     */
    static MatriarchGlob lob(ServerLevel level, LivingEntity owner, Vec3 from, Vec3 at, boolean web, double speed) {
        MatriarchGlob glob = new MatriarchGlob(level, owner, web);
        glob.setPos(from.x, from.y, from.z);
        Vec3 to = at.subtract(from);
        double flat = Math.sqrt(to.x * to.x + to.z * to.z);
        double t = Math.max(8.0, flat / speed);
        double drag = 1.0 + 0.005 * t; // drag takes about this much off the way across
        double g = glob.getDefaultGravity();
        glob.setDeltaMovement(to.x / t * drag, to.y / t + 0.5 * g * t, to.z / t * drag);
        level.addFreshEntity(glob);
        return glob;
    }

    boolean web() {
        return look() == WEB_LOOK;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide && tickCount % 2 == 0) {
            ParticleOptions trail = web() ? new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.COBWEB)) : VENOM;
            level().addParticle(trail, getX(), getY(), getZ(), 0.0, -0.02, 0.0);
        }
        if (!level().isClientSide && tickCount > LIFE) discard();
    }

    /** Passes her (part hitboxes and all), her web's pegs, her eggs and her brood. */
    @Override
    protected boolean canHitEntity(Entity target) {
        Entity owner = getOwner();
        return super.canHitEntity(target) && (owner == null || !target.is(owner)) && !(target instanceof StrandPegEntity)
                && !(target instanceof EggSac) && !(target instanceof SplinterlingEntity);
    }

    @Override
    protected void onHitEntity(EntityHitResult hit) {
        super.onHitEntity(hit);
        if (web() || !(hit.getEntity() instanceof LivingEntity living)) return;
        if (living.hurt(damageSources().thrown(this, getOwner()), VENOM_DAMAGE)) {
            living.addEffect(new MobEffectInstance(MobEffects.POISON, VENOM_POISON), getOwner());
        }
    }

    @Override
    protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (!(level() instanceof ServerLevel server)) return;
        Vec3 at = hit.getLocation();
        if (hit instanceof BlockHitResult block) at = at.add(Vec3.atLowerCornerOf(block.getDirection().getNormal()).scale(0.1));
        Vec3 floor = floorUnder(server, at);
        boolean web = web();
        AreaEffectCloud patch = new AreaEffectCloud(server, floor.x, floor.y, floor.z);
        if (getOwner() instanceof LivingEntity owner) patch.setOwner(owner);
        patch.setRadius(web ? WEB_RADIUS : VENOM_RADIUS);
        patch.setDuration(web ? WEB_LIES : VENOM_LIES);
        patch.setRadiusPerTick(-patch.getRadius() / patch.getDuration() * 0.4F); // it dries in from the edge
        patch.setWaitTime(0);
        patch.setRadiusOnUse(0.0F);
        patch.setParticle(web ? new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.COBWEB)) : VENOM);
        patch.addEffect(web ? new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 1)
                : new MobEffectInstance(MobEffects.POISON, 40, 0));
        server.addFreshEntity(patch);
        server.sendParticles(web ? new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(Items.COBWEB)) : VENOM,
                at.x, at.y, at.z, 12, 0.3, 0.2, 0.3, 0.05);
        server.playSound(null, at.x, at.y, at.z, web ? SoundEvents.WOOL_PLACE : SoundEvents.SLIME_SQUISH,
                SoundSource.HOSTILE, 1.5F, web ? 0.8F : 0.6F);
        discard();
    }

    /** The floor under {@code at}, up to 8 blocks down; {@code at} itself if it hangs over a drop. */
    private static Vec3 floorUnder(ServerLevel level, Vec3 at) {
        BlockHitResult down = SurfaceCrawl.clip(level, at, at.subtract(0.0, 8.0, 0.0));
        return down.getType() == HitResult.Type.BLOCK ? down.getLocation() : at;
    }
}
