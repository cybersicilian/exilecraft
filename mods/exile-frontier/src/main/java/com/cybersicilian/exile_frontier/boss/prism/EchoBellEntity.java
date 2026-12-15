package com.cybersicilian.exile_frontier.boss.prism;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * An echo bell (docs/bosses/19-prism-choir.md § Adds, #3199): a small bronze-glass bell, a reflection of the Tolling
 * Ring's loose bells, that falls from the dome in the Choir's phase 2. It drifts {@link #DRIFT} ticks to a named
 * mirror (a line of motes drawn to it), clings to the pane and <b>fogs</b> it ({@link ChoirMirrorBlock#FOGGED}: a
 * fogged pane absorbs beams and returns nothing; hymns never sing at one). Every {@link #TOLL_EVERY} ticks it tolls a
 * bronze ring of radius {@link #RADIUS} round its mirror, told {@link #TELL} ticks ahead by a ding and the ring on the
 * floor: it catches only players on the ground, so a jump clears it. Two hits from on-band gear kill it (30 health),
 * and the pane clears when it goes. It has no mind of its own: it never moves once it clings and nothing pushes it.
 *
 * <p>Stand-ins: it is drawn as a small block of glass ({@code client/EchoBellRenderer}) until the bell's own model is
 * lent from the Tolling Ring, and it tolls in the Choir's bronze voice. Not compiled.
 */
public class EchoBellEntity extends Mob {
    static final int DRIFT = 40, TOLL_EVERY = 60, TELL = 20;
    static final double RADIUS = 4.0;
    /** Its toll's share of a player's health. */
    static final float SHARE = 0.08F;
    /** How far from a Choir it may hang before it drops off (the fight left it behind). */
    private static final double CHOIR_REACH = 48.0;
    static final String BLOW = "prism_choir_echo";

    private @Nullable BlockPos mirror;
    private @Nullable Vec3 from;
    private int drifted, tollIn = TOLL_EVERY;

    public EchoBellEntity(EntityType<? extends EchoBellEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 30.0).add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.0);
    }

    /** Drops one from {@code at} (under the dome) toward {@code mirror}; null if it could not be made. */
    static @Nullable EchoBellEntity fall(ServerLevel level, Vec3 at, BlockPos mirror) {
        EchoBellEntity bell = FrontierRegistries.ECHO_BELL.get().create(level);
        if (bell == null) return null;
        bell.mirror = mirror.immutable();
        bell.from = at;
        bell.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        level.addFreshEntity(bell);
        BossSound.play(level, at, PrismChoirRig.S_TOLL, 1.5F, 1.9F); // the small bronze ding from the dome
        return bell;
    }

    /** The mirror it is bound for, or clings to. */
    @Nullable BlockPos mirror() {
        return mirror;
    }

    /** Every echo bell within {@code reach} of {@code at}. */
    static List<EchoBellEntity> near(ServerLevel level, Vec3 at, double reach) {
        return level.getEntitiesOfClass(EchoBellEntity.class,
                new net.minecraft.world.phys.AABB(at, at).inflate(reach), EchoBellEntity::isAlive);
    }

    /** The Octave begins, the Choir falls or the fight resets: every echo bell drops off and its pane clears. */
    static void dropAll(ServerLevel level, Vec3 at) {
        for (EchoBellEntity bell : near(level, at, CHOIR_REACH)) bell.dropOff(level);
    }

    private void dropOff(ServerLevel level) {
        level.sendParticles(PrismChoirRig.fx(PrismChoirRig.P_SHARD), getX(), getY() + 0.4, getZ(), 12, 0.3, 0.3, 0.3, 0.08);
        discard();
    }

    /** Where it clings: over its pane. */
    private Vec3 perch() {
        return mirror == null ? position() : Vec3.atBottomCenterOf(mirror).add(0.0, LightBeam.PANE_UP + 1.1, 0.0);
    }

    @Override
    public void tick() {
        super.tick();
        setDeltaMovement(Vec3.ZERO);
        if (!(level() instanceof ServerLevel level)) return;
        if (mirror == null || !(level.getBlockState(mirror).getBlock() instanceof ChoirMirrorBlock)
                || level.getEntitiesOfClass(PrismChoirEntity.class, getBoundingBox().inflate(CHOIR_REACH),
                        c -> c.isAlive() && c.phase() == 2).isEmpty()) {
            dropOff(level); // its mirror sank, or no Choir is in its second phase here
            return;
        }
        Vec3 perch = perch();
        if (drifted < DRIFT) {
            drifted++;
            Vec3 start = from == null ? position() : from;
            double t = drifted / (double) DRIFT;
            Vec3 at = start.lerp(perch, t * t * (3.0 - 2.0 * t));
            setPos(at.x, at.y, at.z);
            if (drifted % 4 == 0) line(level, at, perch);
            if (drifted == DRIFT) fog(level, true);
            return;
        }
        if (position().distanceToSqr(perch) > 1.0E-4) setPos(perch.x, perch.y, perch.z);
        fog(level, true);
        if (tickCount % 10 == 0) {
            level.sendParticles(PrismChoirRig.fx(PrismChoirRig.P_MOTE), perch.x, perch.y - 1.0, perch.z, 3, 0.5, 0.5, 0.5, 0.0);
        }
        tollIn--;
        Vec3 floor = Vec3.atBottomCenterOf(mirror);
        if (tollIn == TELL) BossSound.play(level, perch, PrismChoirRig.S_TOLL, 1.5F, 1.9F);
        if (tollIn <= TELL && tollIn > 0) {
            new GroundMark(floor, RADIUS, PrismChoirRig.fx(PrismChoirRig.P_RING)).draw(level, 1.0 - tollIn / (double) TELL);
        }
        if (tollIn <= 0) {
            tollIn = TOLL_EVERY;
            toll(level, floor);
        }
    }

    /** The bronze ring: {@link #SHARE} to every player on the ground within {@link #RADIUS} of its mirror. */
    private void toll(ServerLevel level, Vec3 floor) {
        BossSound.play(level, floor, PrismChoirRig.S_TOLL, 2.0F, 1.5F);
        level.sendParticles(PrismChoirRig.fx(PrismChoirRig.P_RING), floor.x, floor.y + 0.1, floor.z, 24, RADIUS / 2.0, 0.0,
                RADIUS / 2.0, 0.02);
        for (Player p : level.getEntitiesOfClass(Player.class, new net.minecraft.world.phys.AABB(floor, floor)
                .inflate(RADIUS, 2.0, RADIUS), pl -> !pl.isSpectator() && !pl.isCreative() && pl.isAlive())) {
            if (caught(p.onGround(), p.position().subtract(floor))) p.hurt(blow(), p.getMaxHealth() * SHARE);
        }
    }

    /** Whether the toll catches someone {@code off} from the mirror's foot: on the ground and within the ring. */
    static boolean caught(boolean onGround, Vec3 off) {
        return onGround && off.x * off.x + off.z * off.z <= RADIUS * RADIUS;
    }

    private DamageSource blow() {
        ResourceKey<DamageType> key = ResourceKey.create(Registries.DAMAGE_TYPE, ExileFrontier.id(BLOW));
        return new DamageSource(level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(key), this);
    }

    private void line(ServerLevel level, Vec3 a, Vec3 b) {
        Vec3 d = b.subtract(a);
        int n = Math.max(1, (int) (d.length() / 0.6));
        for (int i = 0; i <= n; i++) {
            Vec3 p = a.add(d.scale(i / (double) n));
            level.sendParticles(PrismChoirRig.fx(PrismChoirRig.P_MOTE), p.x, p.y, p.z, 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    private void fog(ServerLevel level, boolean on) {
        if (mirror != null) PrismBelfry.fog(level, mirror, on);
    }

    /** Killed, dropped off or unloaded: its pane clears (it fogs it again when it comes back). */
    @Override
    public void remove(RemovalReason reason) {
        if (level() instanceof ServerLevel level && drifted >= DRIFT) fog(level, false);
        super.remove(reason);
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void pushEntities() {
    }

    @Override
    public void knockback(double strength, double x, double z) {
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (mirror != null) tag.put("Mirror", NbtUtils.writeBlockPos(mirror));
        tag.putInt("Drifted", drifted);
        tag.putInt("TollIn", tollIn);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        mirror = NbtUtils.readBlockPos(tag, "Mirror").orElse(null);
        drifted = tag.getInt("Drifted");
        tollIn = tag.contains("TollIn") ? tag.getInt("TollIn") : TOLL_EVERY;
    }
}
