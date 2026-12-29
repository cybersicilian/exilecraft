package com.cybersicilian.exile_frontier.boss.aether;

import com.cybersicilian.exile_frontier.boss.GroundLane;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.boss.layer.LayerRegistry;
import com.cybersicilian.exile_frontier.boss.layer.LayerShot;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Keeper of Suns (docs/bosses/aether-side-bosses.md § The Keeper of Suns; #734), laid over the tagged blaze. Its
 * verb is looking away when it flares: a Glare burns and dazzles every player whose view is within 60° of it,
 * wherever they stand and whatever is between, so you turn your back on the hum and fight by the floor's marks. This
 * class hovers it and runs the glare ({@link #facing}), the ember volley, sunspots, the ember dive that answers
 * melee, phase two's reflection (a second glare from the glass 40 ticks after its own) and burning glass, and Noon in
 * the dome, where the only safe facing is toward the one dark pane as it walks round the glass. Vanilla's brain is
 * off, so it never throws a fireball of vanilla's.
 */
public final class SunKeeper extends KeeperFight {
    public static final String KIND = "keeper_of_suns";
    static final double GLARE = 60.0, DOME = 12.0;

    enum State { HOVER, SHIFT, DIVE, NOON, GUTTER }

    State state = State.HOVER;
    private long nextGlare, nextVolley, nextSpot, nextGlass;
    private final List<Long> struck = new ArrayList<>();
    private Vec3 drift = Vec3.ZERO;
    private boolean noonDone, rising;
    /** Where the reflection sits on the glass, as a bearing about the hall's middle (phase two on). */
    private double reflection = Double.NaN;
    /** Burning glass under way: the lane, how far the band has run, and who it has burned. */
    private @Nullable GroundLane glass;
    private double glassAt;
    private final Set<UUID> burned = new HashSet<>();
    /** Hollow: the way each player turned at the last glares. */
    private final Map<UUID, float[]> turned = new HashMap<>();

    public SunKeeper(UUID boss) {
        super(boss, BossEvent.BossBarColor.YELLOW);
    }

    @Override
    public String kind() {
        return KIND;
    }

    @Override
    int order() {
        return 2;
    }

    @Override
    int act() {
        return 7;
    }

    @Override
    float scale() {
        return 2.0F;
    }

    @Override
    boolean ownBrain() {
        return false;
    }

    @Override
    void woke(ServerLevel level, Mob mob, long now) {
        nextGlare = now + 160;
        nextVolley = now + 60;
        nextSpot = now + 120;
        nextGlass = now + 200;
        drift = home().add(4.0, 2.5, 0);
    }

    /** The glare rule: whether {@code player}'s view is within {@code degrees} of {@code source}, walls or no walls. */
    public static boolean facing(Player player, Vec3 source, double degrees) {
        Vec3 to = source.subtract(player.getEyePosition());
        if (to.lengthSqr() < 1.0E-4) return true;
        return player.getLookAngle().dot(to.normalize()) >= Math.cos(Math.toRadians(degrees));
    }

    private Vec3 pane(double bearing) {
        return home().add(Math.cos(bearing) * DOME, 9.0, Math.sin(bearing) * DOME);
    }

    @Override
    void fight(ServerLevel level, Mob mob, long now, List<ServerPlayer> in) {
        float health = health(mob);
        boolean dissonant = dissonant(level);
        band(level, mob, in);
        switch (state) {
            case HOVER -> {
                if (phase == 1 && health <= 0.5F) {
                    state = State.SHIFT;
                    stateTicks = 0;
                    dropBlows();
                    return;
                }
                if (phase == 2 && dissonant && health <= 0.25F) phase = 3;
                if (!noonDone && phase >= 2 && health <= (dissonant ? 0.1F : 0.25F)) {
                    noonDone = true;
                    state = State.NOON;
                    stateTicks = 0;
                    dropBlows();
                    return;
                }
                hover(level, mob, now, in);
            }
            case SHIFT -> { // one pane opposite it lights white: its reflection
                glide(mob, home().add(0, 6.0, 0), 0.3);
                if (stateTicks == 1) {
                    reflection = Math.atan2(home().z - mob.getZ(), home().x - mob.getX());
                    BossSound.play(level, pane(reflection), "boss.keeper.glare_hum", 3.0F, 1.4F);
                }
                level.sendParticles(ParticleTypes.END_ROD, pane(reflection).x, pane(reflection).y, pane(reflection).z, 3, 0.6, 0.6, 0.6, 0.0);
                if (stateTicks >= 60) {
                    phase = 2;
                    state = State.HOVER;
                }
            }
            case DIVE -> {
                Vec3 under = new Vec3(mob.getX(), floor(), mob.getZ());
                if (stateTicks <= 20) glide(mob, mob.position().add(0, 0.1, 0), 0.1);
                else if (glide(mob, under, 1.2) || stateTicks > 40) {
                    for (ServerPlayer p : in) {
                        if (p.distanceToSqr(under) <= 9.0 + 1.0) strike(mob, p, "keeper_dive", 0.2F, true);
                    }
                    level.sendParticles(ParticleTypes.LAVA, under.x, under.y + 0.2, under.z, 20, 1.5, 0.1, 1.5, 0.0);
                    state = State.HOVER;
                }
            }
            case NOON -> noon(level, mob, now, in);
            case GUTTER -> { // the dial goes dark and it sinks to the floor, at half again the hurt
                glide(mob, new Vec3(mob.getX(), floor(), mob.getZ()), 0.4);
                if (stateTicks >= 100) state = State.HOVER;
            }
        }
    }

    private void hover(ServerLevel level, Mob mob, long now, List<ServerPlayer> in) {
        if (age % 100 == 0) {
            double a = level.random.nextDouble() * Math.PI * 2;
            drift = home().add(Math.cos(a) * 5.0, 2.5, Math.sin(a) * 5.0);
        }
        glide(mob, rising ? new Vec3(drift.x, floor() + 9.0, drift.z) : drift, 0.25);
        if (in.isEmpty()) return;
        boolean solo = in.size() <= 1;
        ServerPlayer target = in.get(level.random.nextInt(in.size()));
        face(mob, target.position());
        if (now >= nextGlare && director.admit(null, now, 30)) {
            nextGlare = now + (solo ? 260 : 200);
            rising = true;
            glare(level, mob, null, 30);
            if (phase >= 2 && !Double.isNaN(reflection)) glare(level, mob, pane(reflection), 70);
            if (phase >= 3) {
                glare(level, mob, pane(reflection + Math.PI * 2 / 3), 30);
                glare(level, mob, pane(reflection - Math.PI * 2 / 3), 30);
            }
            windup(75, null, () -> rising = false);
        }
        if (now >= nextVolley && director.admit(target.getUUID(), now, 20)) {
            nextVolley = now + 80;
            volley(level, mob, target);
        }
        if (now >= nextSpot && director.admit(null, now, 25)) {
            nextSpot = now + 160;
            int spots = Math.min(in.size(), in.size() >= 8 ? 4 : 1 + level.random.nextInt(3));
            List<ServerPlayer> order = new ArrayList<>(in);
            for (int i = 0; i < spots; i++) {
                ServerPlayer p = order.remove(level.random.nextInt(order.size()));
                sunspot(level, mob, new Vec3(p.getX(), floor(), p.getZ()));
            }
        }
        if (phase >= 2 && glass == null && now >= nextGlass && director.admit(null, now, 30)) {
            nextGlass = now + 300;
            Vec3 through = new Vec3(target.getX(), floor(), target.getZ());
            double a = level.random.nextDouble() * Math.PI;
            Vec3 dir = new Vec3(Math.cos(a), 0, Math.sin(a));
            GroundLane lane = new GroundLane(through.subtract(dir.scale(12.0)), through.add(dir.scale(12.0)), 1.5, ParticleTypes.END_ROD);
            windup(30, lane, () -> {
                glass = lane;
                glassAt = 0.0;
                burned.clear();
            });
        }
    }

    /**
     * A Glare from {@code source} (null: the Keeper itself) after {@code tell} ticks of hum and brightening. Everyone
     * facing it is hit and dazzled. In Dissonant's last quarter the glares come from three points, and only a view
     * pitched at the floor is safe.
     */
    private void glare(ServerLevel level, Mob mob, @Nullable Vec3 source, int tell) {
        BossSound.play(level, source == null ? mob.position() : source, "boss.keeper.glare_hum", 4.0F, source == null ? 1.0F : 1.3F);
        windup(tell, (lvl, progress) -> {
            Vec3 at = source == null ? mob.getEyePosition() : source;
            lvl.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 2 + (int) (progress * 6), 0.8, 0.8, 0.8, 0.02);
        }, () -> {
            Vec3 at = source == null ? mob.getEyePosition() : source;
            BossSound.play(level, at, "boss.keeper.glare_flash", 4.0F, 1.0F);
            level.sendParticles(ParticleTypes.FLASH, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
            boolean hollow = hollow(level);
            for (ServerPlayer p : fighters(level)) {
                boolean safe = phase >= 3 ? p.getXRot() >= 50.0F : !facing(p, at, GLARE);
                if (!safe) dazzle(mob, p);
                if (hollow && source == null) sameWay(level, mob, p);
            }
        });
    }

    private void dazzle(Mob mob, ServerPlayer p) {
        if (strike(mob, p, "keeper_glare", 0.25F, false)
                && !com.cybersicilian.exile_core.character.Characters.has(p, "undazzled")) p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, false, false));
    }

    /** Hollow: turn the same way three times and the next glare puts a sunspot where you look. */
    private void sameWay(ServerLevel level, Mob mob, ServerPlayer p) {
        float[] seen = turned.computeIfAbsent(p.getUUID(), id -> new float[] {p.getYRot(), 0});
        if (Math.abs(Mth.wrapDegrees(p.getYRot() - seen[0])) <= 45.0F) seen[1]++;
        else {
            seen[0] = p.getYRot();
            seen[1] = 1;
        }
        if (seen[1] >= 4) {
            seen[1] = 0;
            Vec3 look = p.getLookAngle().multiply(1, 0, 1);
            Vec3 at = look.lengthSqr() < 0.01 ? p.position() : p.position().add(look.normalize().scale(5.0));
            sunspot(level, mob, new Vec3(at.x, floor(), at.z));
        }
    }

    private void volley(ServerLevel level, Mob mob, ServerPlayer target) {
        UUID id = target.getUUID();
        for (int i = 0; i < 3; i++) {
            windup(20 + i * 8, null, () -> {
                if (!(level.getEntity(id) instanceof ServerPlayer quarry) || !quarry.isAlive()) return;
                Vec3 from = mob.getEyePosition();
                Vec3 way = quarry.position().add(0, 1.0, 0).subtract(from).normalize().scale(0.9);
                LayerShot.fire(level, LayerRegistry.SUN_EMBER.get(), from, way, 60).reach(0.3).trail(ParticleTypes.FLAME)
                        .strikes(e -> e instanceof Player p && p.isAlive() && !p.isSpectator(), (shot, hit) -> {
                            if (strike(mob, (Player) hit, "sun_ember", 0.1F, true)) hit.setRemainingFireTicks(60);
                        });
            });
        }
    }

    private void sunspot(ServerLevel level, Mob mob, Vec3 at) {
        windup(25, new GroundMark(at, 2.0, ParticleTypes.END_ROD), () -> {
            level.sendParticles(ParticleTypes.FLAME, at.x, at.y + 0.3, at.z, 30, 1.0, 0.3, 1.0, 0.02);
            for (ServerPlayer p : fighters(level)) {
                if (Math.abs(p.getY() - at.y) <= 3.0 && (p.getX() - at.x) * (p.getX() - at.x) + (p.getZ() - at.z) * (p.getZ() - at.z) <= 4.0) {
                    strike(mob, p, "keeper_sunspot", 0.2F, false);
                }
            }
        });
    }

    /** Burning glass: a band of focused light runs its lane at 0.3 blocks a tick. */
    private void band(ServerLevel level, Mob mob, List<ServerPlayer> in) {
        if (glass == null) return;
        GroundLane lane = glass;
        Vec3 dir = lane.to().subtract(lane.from()).normalize();
        Vec3 at = lane.from().add(dir.scale(glassAt));
        Vec3 side = new Vec3(-dir.z, 0, dir.x);
        for (double s = -1.5; s <= 1.5; s += 0.5) {
            level.sendParticles(ParticleTypes.FLAME, at.x + side.x * s, at.y + 0.2, at.z + side.z * s, 1, 0.1, 0.1, 0.1, 0.0);
        }
        for (ServerPlayer p : in) {
            if (!inLane(lane, p.position()) || Math.abs(p.getY() - at.y) > 3.0) continue;
            double along = (p.getX() - lane.from().x) * dir.x + (p.getZ() - lane.from().z) * dir.z;
            if (Math.abs(along - glassAt) <= 1.0 && burned.add(p.getUUID())) strike(mob, p, "keeper_glass", 0.2F, false);
        }
        glassAt += 0.3;
        if (glassAt > 24.0) glass = null;
    }

    /**
     * Noon in the dome: it rises to the crown, three reflections light, and one pane stays dark and walks round the
     * glass over 300 ticks. Six glares come in turn; each time the only safe facing is toward the dark pane. After
     * the sixth it gutters.
     */
    private void noon(ServerLevel level, Mob mob, long now, List<ServerPlayer> in) {
        glide(mob, home().add(0, DOME, 0), 0.3);
        double dark = stateTicks / 300.0 * Math.PI * 2;
        Vec3 pane = pane(dark);
        if (age % 2 == 0) {
            level.sendParticles(ParticleTypes.LARGE_SMOKE, pane.x, pane.y, pane.z, 6, 1.0, 1.0, 1.0, 0.0);
            for (int k = 1; k <= 3; k++) {
                Vec3 lit = pane(dark + k * Math.PI / 2);
                level.sendParticles(ParticleTypes.END_ROD, lit.x, lit.y, lit.z, 2, 0.8, 0.8, 0.8, 0.0);
            }
        }
        if (stateTicks % 50 == 20 && stateTicks <= 300) BossSound.play(level, mob.position(), "boss.keeper.glare_hum", 4.0F, 1.0F);
        if (stateTicks % 50 == 0 && stateTicks <= 300) {
            BossSound.play(level, mob.position(), "boss.keeper.glare_flash", 4.0F, 1.0F);
            level.sendParticles(ParticleTypes.FLASH, mob.getX(), mob.getY(), mob.getZ(), 1, 0.0, 0.0, 0.0, 0.0);
            for (ServerPlayer p : in) {
                if (!facing(p, new Vec3(pane.x, p.getEyeY(), pane.z), 45.0)) dazzle(mob, p);
            }
        }
        if (stateTicks > 300) {
            BossSound.play(level, mob.position(), "boss.keeper.gutter", 4.0F, 1.0F);
            state = State.GUTTER;
            stateTicks = 0;
        }
    }

    @Override
    public float bossHurt(ServerLevel level, Mob mob, DamageSource source, float amount) {
        if (dormant) return super.bossHurt(level, mob, source, amount);
        if (state == State.SHIFT || state == State.NOON) return 0.0F;
        if (state == State.GUTTER) return amount * 1.5F;
        if (state == State.HOVER && source.getEntity() instanceof Player && !source.is(DamageTypeTags.IS_PROJECTILE)) {
            long now = level.getGameTime();
            struck.add(now);
            struck.removeIf(at -> now - at > 60);
            if (struck.size() >= 3) { // struck in melee three times in 60 ticks: the ember dive
                struck.clear();
                state = State.DIVE;
                stateTicks = 0;
                Vec3 under = new Vec3(mob.getX(), floor(), mob.getZ());
                windup(20, new GroundMark(under, 3.0, ParticleTypes.FLAME), () -> {});
            }
        }
        return amount;
    }

    @Override
    void reset(ServerLevel level, @Nullable Mob mob) {
        state = State.HOVER;
        noonDone = false;
        rising = false;
        reflection = Double.NaN;
        glass = null;
        struck.clear();
        turned.clear();
    }

    @Override
    public CompoundTag save(HolderLookup.Provider registries) {
        CompoundTag tag = super.save(registries);
        tag.putBoolean("NoonDone", noonDone);
        if (!Double.isNaN(reflection)) tag.putDouble("Reflection", reflection);
        return tag;
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        super.load(tag, registries);
        noonDone = tag.getBoolean("NoonDone");
        reflection = tag.contains("Reflection") ? tag.getDouble("Reflection") : phase >= 2 ? 0.0 : Double.NaN;
        drift = home().add(4.0, 2.5, 0);
    }
}
