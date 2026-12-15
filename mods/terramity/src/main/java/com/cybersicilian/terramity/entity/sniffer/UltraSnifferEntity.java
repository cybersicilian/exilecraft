package com.cybersicilian.terramity.entity.sniffer;

import com.cybersicilian.terramity.entity.MobAnims;
import com.cybersicilian.terramity.entity.boss.PortBoss;
import com.cybersicilian.terramity.registry.PortEffects;
import com.cybersicilian.terramity.registry.PortParticles;
import com.cybersicilian.terramity.registry.PortSounds;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;

/**
 * The Ultra Sniffer (specs/sniffers.md §3), the optional super-boss a Super Sniffer becomes when lightning finds it
 * near death. It arrives in an eleven-second storm and meteor landing, rolls nine moves (two only in phase 2: the
 * flip and the counter, each a flurry of telegraphed strikes around the target), turns at its first death with a
 * second meteor, and below a third of phase 2's health fires the Final Kamehameha once.
 * <p>
 * Kept: upstream's numbers, and its charge after a teleport slam lingers until its next move (an electrified
 * landing). Armour is vanilla's cap of 30, not upstream's 60, which the game clamps anyway.
 */
public class UltraSnifferEntity extends SnifferBoss {
    static final MobAnims ANIMS = new MobAnims("idle", "walk", "attack", "death", 0, "spawn", "transformation", "stomp",
            "slam", "teleport", "uppercut", "teleport_slam", "jump_kamehameha", "dash", "flip", "counter", "final_kamehameha");
    public static final float SCALE = 1.4F, MODEL_SCALE = 1.5F;
    static final Blow STOMP = new Blow(9, 1, 125F, 35, 1.0F);
    static final Blow SLAM = new Blow(13, 1, 130F, 35, 1.2F);

    /** The spawn cinematic and the phase change's flight: no glints, and nothing hurts it. */
    private boolean spawning;

    public UltraSnifferEntity(EntityType<? extends UltraSnifferEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.PROGRESS, ANIMS);
    }

    public static AttributeSupplier.Builder attributes() {
        return attributes(0.3, 900, 30, 85);
    }

    /** Blue in phase 1, ultra in phase 2; it dies back in the Super's plain coat, as upstream's did. */
    public String texture() {
        if (isDeadOrDying()) return "super_sniffer_base";
        return phase2() ? "ultra_sniffer_ultra" : "ultra_sniffer_blue";
    }

    @Override
    protected boolean immuneTo(DamageSource source) {
        return super.immuneTo(source) || (spawning && !source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY));
    }

    @Override
    protected void roll(LivingEntity target, double d) {
        pick(1 + random.nextInt(9), target, d);
    }

    /** Move {@code n} of the table (1-based, upstream's order), if its range holds at {@code d}; the GameTest calls it. */
    void pick(int n, LivingEntity target, double d) {
        switch (n) {
            case 1 -> { if (d <= 10) stomp(); }
            case 2 -> { if (d <= 10) slam(); }
            case 3 -> { if (d >= 7) teleport(); }
            case 4 -> { if (d <= 10) uppercut(); }
            case 5 -> { if (d >= 5) teleportSlam(); }
            case 6 -> { if (d >= 5) galickGun(); }
            case 7 -> { if (d >= 4) dash(); }
            case 8 -> { if (phase2()) flip(); }
            default -> { if (phase2()) counter(); }
        }
    }

    @Override
    protected float dashDamage() {
        return 105F;
    }

    @Override
    protected Supplier<DamageSource> waveDamage() {
        return () -> damageSources().mobAttack(this);
    }

    @Override
    protected void ambient() {
        if (phase2()) {
            if (!spawning) glints(PortParticles.Kind.shiny_glint);
        } else {
            if (tickCount % 16 == 0) neutral(PortSounds.get("super_sniffer_aura"), 2F, 1F);
            if (!spawning) glints(PortParticles.Kind.ultra_glint);
        }
        if (tickCount % 90 == 0) farLightning(-3);
    }

    private SoundEvent snd(String name) {
        return PortSounds.get(name);
    }

    private float pitch(float lo, float hi) {
        return lo + random.nextFloat() * (hi - lo);
    }

    // ---- arrival (§3.2)

    @Override
    public @Nullable SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
                                                  @Nullable SpawnGroupData data) {
        SpawnGroupData out = super.finalizeSpawn(level, difficulty, reason, data);
        arrive();
        return out;
    }

    private void arrive() {
        begin(null, 220);
        step(1, () -> play("spawn"));
        spawning = true;
        invisible(2);
        setNoGravity(true);
        Vec3 at = position();
        PortBoss.announce(server(), at, 24,
                Component.literal("Ultra Sniffer").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD, ChatFormatting.ITALIC), null);
        shake(PortEffects.TREMOR, 24, 161);
        step(161, () -> shake(PortEffects.TREMBLING, 24, 35));
        sound(snd("summon_ultra_sniffer"), 5F, 1F);
        storm(20, 26, 1, 220);
        step(160, () -> {
            setNoGravity(false);
            fling(new Vec3(0, -40, 0));
        });
        step(163, () -> blow(position(), STOMP)); // where it landed: 5 below a summon, the floor under an egg
        step(220, () -> spawning = false);
    }

    // ---- moves (tick offsets are upstream's)

    private void stomp() {
        begin("stomp", 33);
        halt();
        setNoGravity(true);
        double y = getY();
        step(13, () -> sound(snd("super_sniffer_extreme_sniff"), 2F, 1.4F));
        step(26, () -> blow(ahead(y), STOMP));
        step(40, () -> {
            timer = 10;
            setNoGravity(false);
        });
    }

    private void slam() {
        begin("slam", 51);
        setNoGravity(true);
        halt();
        Vec3 start = position();
        step(3, () -> sound(SoundEvents.SNIFFER_HAPPY, 2F, 0.6F));
        step(25, () -> blow(ahead(start.y), SLAM));
        step(33, () -> {
            around(start, 4.0, false).forEach(e -> e.hurt(damageSources().explosion(this, this), 100F));
            spray(smoke(), start.add(0, random.nextDouble() * 6 - 3, 0), 120, 2.3, 0, 2.3, 0.6);
            neutral(SoundEvents.GENERIC_EXPLODE.value(), 3F, 0.9F);
            shake(PortEffects.TREMBLING, 24, 50);
        });
        step(57, () -> timer = 0);
    }

    /** Its blast smoke: blue energy in phase 1, black in phase 2. */
    private net.minecraft.core.particles.SimpleParticleType smoke() {
        return (phase2() ? PortParticles.Kind.bomb_smoke : PortParticles.Kind.blue_energy_smoke).type();
    }

    private void teleport() {
        begin("teleport", 32);
        sound(SoundEvents.SNIFFER_SEARCHING, 2F, 1F);
        step(9, () -> {
            sound(snd("super_sniffer_warp"), 2F, 1F);
            LivingEntity target = getTarget();
            if (alive(target)) teleportNear(target);
        });
        step(32, () -> timer = 35);
    }

    private void uppercut() {
        begin("uppercut", 28);
        LivingEntity target = getTarget();
        if (alive(target)) lookAt(EntityAnchorArgument.Anchor.EYES, target.position());
        neutral(SoundEvents.SNIFFER_HAPPY, 6F, 0.8F);
        step(9, () -> {
            spray(ParticleTypes.POOF, position().add(0, 1, 0), 20, 1, 1, 1, 0.22);
            Vec3 look = getLookAngle();
            fling(new Vec3(look.x * 1.7, 0.1, look.z * 1.7));
        });
        step(12, () -> {
            neutral(SoundEvents.GENERIC_EXPLODE.value(), 6F, 1F);
            spray(smoke(), position().add(0, 0.25, 0), 12, 2, 0.3, 2, 0.1);
            for (LivingEntity e : around(position(), 2.5, false)) {
                level().playSound(null, e.getX(), e.getY(), e.getZ(), snd("super_sniffer_kill"), SoundSource.NEUTRAL, 6F, 1F);
                e.hurt(damageSources().explosion(this, this), 130F);
                launch(e, 2.0);
            }
        });
        step(33, () -> timer = 0);
    }

    private void teleportSlam() {
        begin("teleport_slam", 70);
        setNoGravity(true);
        sound(snd("super_sniffer_random"), 2F, 1.2F);
        step(10, () -> {
            sound(snd("super_sniffer_warp"), 2F, 1F);
            invisible(30);
            LivingEntity target = getTarget();
            if (alive(target)) teleportTo(target.getX(), target.getY() + 12, target.getZ());
        });
        step(43, () -> {
            setNoGravity(false);
            dashing = true;
            fling(new Vec3(0, -40, 0));
        });
        step(44, () -> {
            if (grounded()) blow(position(), SLAM);
        });
        step(76, () -> timer = 35);
        step(87, () -> dashing = false);
    }

    private void galickGun() {
        begin("jump_kamehameha", 178);
        beam = true;
        setNoGravity(true);
        neutral(snd("super_sniffer_extreme_sniff"), 6F, 1F);
        step(16, () -> fling(new Vec3(0, 0.05, 0)));
        step(35, () -> neutral(snd("super_sniffer_beam_charge"), 6F, 1F));
        step(80, () -> {
            neutral(snd("super_sniffer_beam_fire"), 6F, 1F);
            SnifferBeamEntity.fire(this, SnifferBeamEntity.Kind.galick_gun, 15);
        });
        step(145, () -> {
            setNoGravity(false);
            dashing = true;
            fling(new Vec3(0, -40, 0));
        });
        step(147, () -> {
            if (grounded()) blow(position(), SLAM);
        });
        step(175, () -> {
            beam = dashing = false;
            timer = 0;
        });
    }

    private void dash() {
        begin("dash", 77);
        neutral(SoundEvents.SNIFFER_HAPPY, 6F, 1F);
        setNoGravity(true);
        Vec3 start = position();
        step(29, () -> {
            invisible(200);
            LivingEntity target = getTarget();
            if (alive(target)) teleportTo(getX(), target.getY() + 3, getZ());
        });
        step(31, () -> {
            LivingEntity target = getTarget();
            if (alive(target)) {
                sound(snd("ultra_sniffer_teleport"), 4F, pitch(0.9F, 1.1F));
                dashing = true;
                lookAt(EntityAnchorArgument.Anchor.EYES, target.position());
                fling(target.position().subtract(position()).scale(0.25));
            }
            level().playSound(null, start.x, start.y, start.z, snd("bassy_thud"), SoundSource.HOSTILE, 2F, 1.2F);
            level().playSound(null, start.x, start.y, start.z, SoundEvents.SNIFFER_SEARCHING, SoundSource.HOSTILE, 4F, 1F);
            spray(ParticleTypes.POOF, start.add(0, 1, 0), 100, 1, 1, 1, 0.22);
            visible();
        });
        step(58, () -> {
            dashing = false;
            setNoGravity(false);
            fling(getDeltaMovement().scale(0.4));
        });
        step(68, () -> sound(snd("ultra_sniffer_teleport"), 4F, pitch(0.9F, 1.1F)));
        step(82, () -> timer = 30);
    }

    /** Phase 2: it blinks in front of the target and flips through eight strikes around where it looks. */
    private void flip() {
        begin("flip", 140);
        sound(SoundEvents.SNIFFER_HAPPY, 4F, 1.4F);
        setNoGravity(true);
        Vec3 start = position();
        step(33, () -> {
            invisible(200);
            LivingEntity target = getTarget();
            if (!alive(target)) return;
            Vec3 front = clip(target.getEyePosition(), target.getLookAngle().scale(4.5));
            teleportTo(Math.floor(front.x), target.getY(), Math.floor(front.z));
            sound(snd("ultra_sniffer_teleport"), 4F, pitch(0.9F, 1.1F));
        });
        step(37, () -> {
            LivingEntity target = getTarget();
            if (alive(target)) lookAt(EntityAnchorArgument.Anchor.EYES, target.position());
            visible();
        });
        step(48, () -> sound(snd("ultra_sniffer_teleport"), 4F, pitch(1.2F, 1.5F)));
        step(54, () -> {
            for (int i = 0; i < 8; i++) {
                Vec3 look = getLookAngle();
                Vec3 p = clip(getEyePosition(), new Vec3(look.x * len(3.5, 4.5), look.y * len(3.5, 4.5), look.z * len(3.5, 4.5)));
                strike(p.add(len(-1, 1), len(-4.5, -1.5), len(-1, 1)));
            }
        });
        step(122, () -> invisible(200));
        step(123, () -> {
            sound(snd("ultra_sniffer_teleport"), 4F, pitch(0.9F, 1.1F));
            if (alive(getTarget())) teleportTo(start.x, start.y, start.z);
            setNoGravity(false);
        });
        step(125, this::visible);
        step(145, () -> timer = 30);
    }

    /** Phase 2: it blinks behind the target and answers with ten strikes. */
    private void counter() {
        begin("counter", 80);
        sound(SoundEvents.SNIFFER_SEARCHING, 2F, 0.7F);
        double startY = getY();
        step(9, () -> {
            sound(snd("super_sniffer_warp"), 2F, 1F);
            invisible(200);
            LivingEntity target = getTarget();
            if (!alive(target)) return;
            Vec3 behind = clip(target.getEyePosition(), target.getLookAngle().scale(-4.0));
            teleportTo(Math.floor(behind.x), target.getY(), Math.floor(behind.z));
        });
        step(35, this::visible);
        step(40, () -> {
            for (int i = 0; i < 10; i++) {
                Vec3 look = getLookAngle();
                Vec3 p = clip(getEyePosition(), new Vec3(look.x * len(4, 5), look.y * len(4, 5), look.z * len(4, 5)));
                strike(new Vec3(p.x + len(-1, 1), startY + len(1.0, 2.5), p.z + len(-1, 1)));
            }
        });
        step(80, () -> timer = 35);
    }

    private double len(double lo, double hi) {
        return lo + random.nextDouble() * (hi - lo);
    }

    /** Where a line from {@code from} along {@code by} first meets a block, block-aligned as upstream's was. */
    private Vec3 clip(Vec3 from, Vec3 by) {
        var hit = level().clip(new ClipContext(from, from.add(by), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, this));
        return Vec3.atLowerCornerOf(hit.getBlockPos());
    }

    /** A telegraphed strike: a glint marks it, a punch is heard, and 18 to 25 ticks later it lands for 90. */
    private void strike(Vec3 at) {
        spray(PortParticles.Kind.ultra_glint_no_gravity.type(), at, 3, 0.05, 0.05, 0.05, 0.05);
        step(random.nextInt(11), () -> level().playSound(null, at.x, at.y, at.z, snd("ultra_sniffer_punch"),
                SoundSource.HOSTILE, 3F, pitch(0.8F, 1.2F)));
        step(18 + random.nextInt(8), () -> {
            for (LivingEntity e : around(at, 1.0, false)) {
                e.invulnerableTime = 0;
                e.hurt(damageSources().mobAttack(this), 90F);
            }
            int roll = 1 + random.nextInt(3);
            if (roll != 1) roll = 1 + random.nextInt(3);
            String slash = roll == 1 ? "slash1" : roll == 2 ? "slash2" : "slash3";
            level().playSound(null, at.x, at.y, at.z, snd(slash), roll == 3 ? SoundSource.NEUTRAL : SoundSource.PLAYERS,
                    4F, pitch(0.95F, 1.3F));
            spray(PortParticles.Kind.holy_glint.type(), at, 5 + random.nextInt(3), 0.02, 0.02, 0.02, 0.4);
        });
    }

    /** Once a fight: it rises, charges for ten seconds, and holds a beam for over six. */
    @Override
    protected void finisher(LivingEntity target) {
        begin("final_kamehameha", 480);
        beam = true;
        setNoGravity(true);
        sound(snd("ultra_sniffer_extreme_sniff"), 6F, 1F);
        step(16, () -> {
            sound(snd("summon_ultra_sniffer"), 6F, 0.7F);
            fling(new Vec3(0, 0.02, 0));
        });
        step(145, () -> sound(snd("ultra_sniffer_beam_charge"), 6F, 1F));
        step(146, this::halt);
        step(220, () -> {
            sound(snd("super_sniffer_beam_fire"), 6F, 1F);
            SnifferBeamEntity.fire(this, SnifferBeamEntity.Kind.final_kamehameha, 45);
        });
        step(430, () -> setNoGravity(false));
        step(479, () -> {
            beam = false;
            timer = 0;
        });
    }

    // ---- phase change (§3.4) and death

    @Override
    protected void transform() {
        begin("transformation", 180);
        Vec3 fell = position();
        storm(25, 30, 40, 380);
        step(34, () -> {
            spawning = true;
            blow(fell, STOMP);
        });
        step(45, () -> {
            shake(PortEffects.TREMOR, 18, 50);
            invisible(200);
            setNoGravity(true);
            teleportTo(getX(), getY() + 30, getZ());
        });
        step(95, () -> {
            visible();
            setNoGravity(false);
            setHealth(getMaxHealth());
            setPhase2(true);
            neutral(snd("ultra_sniffer_teleport"), 4F, 1F);
            LivingEntity target = getTarget();
            if (alive(target)) teleportNear(target);
            teleportTo(getX(), getY() + 30, getZ());
        });
        step(103, () -> fling(new Vec3(0, -40, 0)));
        step(105, () -> {
            shake(PortEffects.TREMBLING, 18, 30);
            neutral(snd("massive_thud"), 4F, 1F);
            spawning = false;
            blow(fell, STOMP);
        });
        step(180, this::transformed);
    }

    @Override
    protected void deathDone(Vec3 at) {
        spray(PortParticles.Kind.bomb_smoke.type(), at, 100, 1, 1, 1, 0.2);
        level().playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.HOSTILE, 2F, 1F);
        super.deathDone(at);
    }
}
