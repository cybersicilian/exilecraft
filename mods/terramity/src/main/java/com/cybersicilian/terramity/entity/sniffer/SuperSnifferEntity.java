package com.cybersicilian.terramity.entity.sniffer;

import com.cybersicilian.terramity.entity.MobAnims;
import com.cybersicilian.terramity.entity.PortEntities;
import com.cybersicilian.terramity.registry.PortEffects;
import com.cybersicilian.terramity.registry.PortParticles;
import com.cybersicilian.terramity.registry.PortSounds;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The Super Sniffer (specs/sniffers.md §2): a sniffer struck by real lightning, unchained. Phase 1 rolls stomp, slam,
 * dash, uppercut, teleport and the Kamehameha; killing it there starts the transformation, a storm and a full heal.
 * Phase 2 adds the teleport slam, rolls twice as often, glows and crackles, and below a third of its health throws
 * the Spirit Bomb once. Struck by lightning again at a tenth of phase 2's health, it ascends into the Ultra Sniffer.
 */
public class SuperSnifferEntity extends SnifferBoss {
    static final MobAnims ANIMS = new MobAnims("idle", "walk", "attack", "death", 0, "transformation", "stomp", "slam",
            "dash", "uppercut", "teleport", "teleport_slam", "kamehameha", "spirit_bomb");
    /** Upstream scales a 1.8 × 5 body by 1.3 (the hitbox) and draws the model 1.4 times over. */
    public static final float SCALE = 1.3F, MODEL_SCALE = 1.4F;
    static final Blow STOMP = new Blow(6, 2, 35F, 30, 0.8F);
    static final Blow SLAM = new Blow(10, 2, 35F, 30, 0.8F);

    public SuperSnifferEntity(EntityType<? extends SuperSnifferEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_12, ANIMS);
    }

    public static AttributeSupplier.Builder attributes() {
        return attributes(0.275, 550, 4, 30);
    }

    /** Phase 1 and the dying body wear the plain coat; phase 2 the golden one. */
    public String texture() {
        return phase2() && !isDeadOrDying() ? "super_sniffer_super" : "super_sniffer_base";
    }

    @Override
    protected void roll(LivingEntity target, double d) {
        pick(1 + random.nextInt(7), target, d);
    }

    /** Move {@code n} of the table (1-based, upstream's order), if its range holds at {@code d}; the GameTest calls it. */
    void pick(int n, LivingEntity target, double d) {
        switch (n) {
            case 1 -> { if (d <= 8) stomp(); }
            case 2 -> { if (d <= 10) slam(); }
            case 3 -> { if (d >= 7) dash(); }
            case 4 -> { if (d <= 10) uppercut(); }
            case 5 -> { if (d >= 7) teleport(); }
            case 6 -> { if (d >= 6) kamehameha(); }
            default -> { if (phase2()) teleportSlam(); }
        }
    }

    @Override
    protected float dashDamage() {
        return 36F;
    }

    @Override
    protected Supplier<DamageSource> waveDamage() {
        return () -> damageSources().fall();
    }

    @Override
    protected void ambient() {
        if (!phase2()) return;
        if (tickCount % 16 == 0) neutral(PortSounds.get("super_sniffer_aura"), 2F, 1F);
        if (tickCount % 90 == 0) farLightning(0);
        glints(PortParticles.Kind.holy_glint);
    }

    // ---- moves (tick offsets are upstream's)

    private void stomp() {
        begin("stomp", 33);
        halt();
        setNoGravity(true);
        double y = getY();
        step(13, () -> sound(PortSounds.get("super_sniffer_extreme_sniff"), 2F, 1.3F));
        step(26, () -> blow(ahead(y), STOMP));
        step(40, () -> {
            timer = 10;
            setNoGravity(false);
        });
    }

    private void slam() {
        begin("slam", 70);
        setNoGravity(true);
        halt();
        Vec3 start = position();
        step(5, () -> sound(SoundEvents.SNIFFER_HAPPY, 2F, 0.8F));
        step(44, () -> blow(ahead(start.y), SLAM));
        step(53, () -> {
            around(start, 3.5, false).forEach(e -> e.hurt(damageSources().explosion(this, this), 30F));
            neutral(SoundEvents.GENERIC_EXPLODE.value(), 3F, 0.9F);
            Vec3 at = start.add(0, random.nextDouble() * 6 - 3, 0);
            spray(PortParticles.Kind.bomb_smoke.type(), at, 50, 2, 0, 2, 0.6);
            spray(PortParticles.Kind.bomb_smoke_dark.type(), at, 50, 2, 0, 2, 0.2);
            shake(PortEffects.TREMBLING, 24, 50);
        });
        step(80, () -> timer = 0);
    }

    private void dash() {
        begin("dash", 60);
        neutral(SoundEvents.SNIFFER_HAPPY, 6F, 1F);
        setNoGravity(true);
        step(30, () -> {
            LivingEntity target = getTarget();
            if (!alive(target)) return;
            dashing = true;
            lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, target.position());
            neutral(PortSounds.get("poof"), 2F, 1.2F);
            neutral(SoundEvents.SNIFFER_SEARCHING, 4F, 1F);
            spray(ParticleTypes.POOF, position().add(0, 1, 0), 100, 1, 1, 1, 0.22);
            Vec3 look = getLookAngle();
            fling(new Vec3(look.x * 2, 0.1, look.z * 2));
        });
        step(53, () -> {
            dashing = false;
            setNoGravity(false);
        });
        step(70, () -> timer = 30);
    }

    private void uppercut() {
        begin("uppercut", 28);
        LivingEntity target = getTarget();
        if (alive(target)) lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, target.position());
        neutral(SoundEvents.SNIFFER_HAPPY, 6F, 1F);
        step(9, () -> {
            spray(ParticleTypes.POOF, position().add(0, 1, 0), 20, 1, 1, 1, 0.22);
            Vec3 look = getLookAngle();
            fling(new Vec3(look.x * 1.7, 0.1, look.z * 1.7));
        });
        step(12, () -> {
            neutral(SoundEvents.GENERIC_EXPLODE.value(), 6F, 1F);
            spray(ParticleTypes.EXPLOSION, position().add(0, 0.25, 0), 12, 2, 0.3, 2, 0.1);
            for (LivingEntity e : around(position(), 2.5, false)) {
                level().playSound(null, e.getX(), e.getY(), e.getZ(), PortSounds.get("super_sniffer_kill"), SoundSource.NEUTRAL, 6F, 1F);
                e.hurt(damageSources().explosion(this, this), 25F);
                launch(e, 2.0);
            }
        });
        step(33, () -> timer = 0);
    }

    private void teleport() {
        begin("teleport", 42);
        sound(SoundEvents.SNIFFER_SEARCHING, 2F, 1.2F);
        step(24, () -> {
            sound(PortSounds.get("super_sniffer_warp"), 2F, 1F);
            LivingEntity target = getTarget();
            if (alive(target)) teleportNear(target);
        });
        step(40, () -> timer = 35);
    }

    private void teleportSlam() {
        begin("teleport_slam", 96);
        setNoGravity(true);
        sound(SoundEvents.SNIFFER_SEARCHING, 2F, 1.2F);
        step(24, () -> {
            sound(PortSounds.get("super_sniffer_warp"), 2F, 1F);
            LivingEntity target = getTarget();
            if (alive(target)) teleportTo(target.getX(), target.getY() + 14, target.getZ());
        });
        step(55, () -> {
            setNoGravity(false);
            dashing = true;
        });
        step(75, () -> {
            if (grounded()) blow(position(), SLAM);
        });
        step(87, () -> {
            dashing = false;
            sound(PortSounds.get("super_sniffer_warp"), 2F, 1F);
            LivingEntity target = getTarget();
            if (alive(target)) teleportNear(target);
        });
        step(100, () -> timer = 35);
    }

    private void kamehameha() {
        begin("kamehameha", 190);
        beam = true;
        neutral(PortSounds.get("super_sniffer_extreme_sniff"), 6F, 1F);
        step(30, () -> neutral(PortSounds.get("super_sniffer_beam_charge"), 6F, 1F));
        step(70, () -> {
            neutral(PortSounds.get("super_sniffer_beam_fire"), 6F, 1F);
            SnifferBeamEntity.fire(this, SnifferBeamEntity.Kind.kamehameha, 22);
        });
        step(195, () -> {
            beam = false;
            timer = 0;
        });
    }

    /** Once a fight: it hops up and aside, raises a sun 28 blocks over its head for seven seconds, and throws it. */
    @Override
    protected void finisher(LivingEntity target) {
        begin("spirit_bomb", 240);
        beam = true;
        neutral(PortSounds.get("super_sniffer_random"), 6F, 1F);
        step(25, () -> {
            setNoGravity(true);
            sound(PortSounds.get("super_sniffer_warp"), 2F, 1F);
            teleportTo(getX() + random.nextDouble() * 20 - 10, getY() + 11, getZ() + random.nextDouble() * 20 - 10);
        });
        step(40, () -> SpiritBombEntity.raise(this, position().add(0, 28, 0)));
        step(228, () -> {
            setNoGravity(false);
            sound(PortSounds.get("super_sniffer_warp"), 2F, 1F);
            LivingEntity t = getTarget();
            if (alive(t)) teleportNear(t);
        });
        step(245, () -> {
            beam = false;
            timer = 0;
        });
    }

    // ---- phase change (§2.7) and the ascent (§1)

    @Override
    protected void transform() {
        begin("transformation", 210);
        storm(12, 15, 40, 150);
        step(40, () -> shake(PortEffects.TREMOR, 18, 142));
        step(76, () -> {
            neutral(PortSounds.get("super_sniffer_random"), 4F, 1F);
            spray(PortParticles.Kind.holy_glint.type(), position().add(0, 3.3, 0), 15, 0.3, 0.3, 0.1, 0.35);
        });
        step(108, () -> spray(PortParticles.Kind.holy_glint.type(), position().add(0, 3.3, 0), 15, 0.3, 0.3, 0.1, 0.35));
        step(162, () -> {
            setHealth(getMaxHealth());
            shake(PortEffects.TREMBLING, 18, 30);
            setPhase2(true);
            neutral(PortSounds.get("super_sniffer_phase_transition"), 4F, 1F);
            spray(PortParticles.Kind.holy_glint.type(), position().add(0, 3.3, 0), 25, 0.3, 0.3, 0.1, 0.35);
        });
        step(192, () -> {
            sound(PortSounds.get("super_sniffer_warp"), 2F, 1F);
            LivingEntity target = getTarget();
            if (alive(target)) teleportNear(target);
        });
        step(210, this::transformed);
    }

    /** Real lightning on a phase-2 Super Sniffer at a tenth of its health or less calls up the Ultra Sniffer. */
    @Override
    public void thunderHit(ServerLevel level, LightningBolt bolt) {
        if (!phase2() || !isAlive() || isRemoved() || getHealth() > getMaxHealth() * 0.1F) return;
        UltraSnifferEntity ultra = PortEntities.ULTRA_SNIFFER.get().spawn(level, blockPosition().above(5), MobSpawnType.MOB_SUMMONED);
        if (ultra != null) {
            ultra.setYRot(getYRot());
            ultra.setYBodyRot(getYRot());
            ultra.setYHeadRot(getYRot());
            ultra.setXRot(getXRot());
        }
        spray(PortParticles.Kind.holy_glint.type(), position().add(0, 2, 0), 100, 1, 1, 1, 0.35);
        spray(PortParticles.Kind.blue_energy_smoke.type(), position().add(0, 8, 0), 100, 1, 2, 1, 0.5);
        discard();
    }

    /** For the summon: the struck sniffer is gone, and in its place, this. */
    static void unchain(ServerLevel level, BlockPos at) {
        SuperSnifferEntity boss = PortEntities.SUPER_SNIFFER.get().spawn(level, at, MobSpawnType.MOB_SUMMONED);
        if (boss != null) boss.setYRot(level.random.nextFloat() * 360F);
    }
}
