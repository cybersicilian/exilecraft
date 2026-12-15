package com.cybersicilian.exile_frontier.boss.prism;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Every beam the Choir sings, told and then held (#3101): a Hymn or a Duet half on a mirror, a Solo down a thread to a
 * player, the Keynote from the bare heart, each bell's Octave beam. While told, its thread and the drawn path show in
 * its tint, the path redrawn as the pane turns; while held, it is traced every tick: a player it meets is struck once,
 * a shard it meets shatters, and a pane that faces its singer sends it back, <b>returned</b>, which ends it.
 */
final class ChoirBeams {
    enum Kind { HYMN, SOLO, KEYNOTE, OCTAVE }

    /** A Solo's aim turns at most this far a tick after its player (2°). */
    static final double SOLO_TURN = Math.toRadians(2.0);
    /** After any of the Choir's blows a player is spared its others this long. */
    static final int GRACE = 10;

    static final class Beam {
        final Kind kind;
        final int bell; // -1: the heart
        final int tint;
        final @Nullable BlockPos mirror;
        final @Nullable Player target;
        final float share;
        final int tell, hold;
        final int group;
        int age;
        boolean returned, ended;
        /** Hollow: a player stood within {@link PrismChoirSong#CAMP} blocks of its mirror when its tell began. */
        boolean camped;
        Vec3 aim;
        final Set<UUID> struck = new HashSet<>();

        Beam(Kind kind, int bell, int tint, @Nullable BlockPos mirror, @Nullable Player target, float share, int tell,
                int hold, int group, Vec3 aim) {
            this.kind = kind;
            this.bell = bell;
            this.tint = tint;
            this.mirror = mirror;
            this.target = target;
            this.share = share;
            this.tell = tell;
            this.hold = hold;
            this.group = group;
            this.aim = aim;
        }

        boolean firing() {
            return age >= tell;
        }
    }

    private final PrismChoirEntity choir;
    private final PrismBelfry belfry;
    private final List<Beam> beams = new ArrayList<>();
    private final Map<UUID, Long> graceUntil = new HashMap<>();
    private int groups;

    ChoirBeams(PrismChoirEntity choir, PrismBelfry belfry) {
        this.choir = choir;
        this.belfry = belfry;
    }

    boolean any() {
        return !beams.isEmpty();
    }

    /** Every beam told or held now. */
    List<Beam> all() {
        return List.copyOf(beams);
    }

    boolean singing(int bell) {
        return beams.stream().anyMatch(b -> b.bell == bell);
    }

    boolean onMirror(BlockPos pos) {
        return beams.stream().anyMatch(b -> pos.equals(b.mirror));
    }

    int newGroup() {
        return ++groups;
    }

    /** Where bell {@code bell}'s beam leaves from toward flat bearing {@code toward}: the hoop turns it onto that line. */
    Vec3 bellAt(Vec3 toward) {
        Vec3 hub = choir.position().add(0.0, 1.0, 0.0);
        Vec3 flat = new Vec3(toward.x - hub.x, 0.0, toward.z - hub.z);
        return flat.lengthSqr() < 1.0E-6 ? hub : hub.add(flat.normalize().scale(3.6));
    }

    Vec3 heartAt() {
        return choir.position().add(0.0, 0.8, 0.0);
    }

    /** Starts a beam; a bell's sings at once (its aim clip, its band glowing). */
    void start(Beam beam) {
        beams.add(beam);
        if (beam.bell >= 0) choir.sing(beam.bell, true);
        if (choir.level() instanceof ServerLevel level) {
            BossSound.play(level, choir.position(), PrismChoirRig.S_HYMN, 2.5F, 0.8F + 0.1F * Math.max(0, beam.bell));
        }
    }

    /** Called with every beam that ends: returned or not. */
    void tick(ServerLevel level, Consumer<Beam> ended) {
        for (Beam beam : List.copyOf(beams)) {
            beam.age++;
            if (beam.target != null && (!beam.target.isAlive() || beam.target.isSpectator())) beam.ended = true;
            Vec3 source = source(beam);
            Vec3 toward = toward(beam, source);
            if (beam.age == beam.tell) fire(level, beam);
            // Home is the singer; a Solo before the Heart counts a pane facing the centre as home, as the notch shows.
            Vec3 home = beam.kind == Kind.SOLO && !choir.heartFree() ? choir.position().add(0.0, 1.0, 0.0) : source;
            LightBeam.Trace trace = LightBeam.trace(level, source, toward, home, belfry.mirrorY());
            if (!beam.firing()) {
                if (beam.age % 4 == 0) PrismBelfry.draw(level, trace, beam.tint, false);
            } else if (!beam.ended) {
                PrismBelfry.draw(level, trace, beam.tint, true);
                land(level, beam, trace);
            }
            if (beam.ended || beam.age >= beam.tell + beam.hold) {
                beams.remove(beam);
                if (beam.mirror != null) belfry.lock(level, beam.mirror, false);
                if (beam.bell >= 0 && !singing(beam.bell)) choir.sing(beam.bell, false);
                ended.accept(beam);
            }
        }
    }

    private void fire(ServerLevel level, Beam beam) {
        if (beam.mirror != null) belfry.lock(level, beam.mirror, true);
        if (beam.bell >= 0) choir.act(PrismChoirRig.Bellwise.HYMN_FIRE, beam.bell);
        BossSound.play(level, choir.position(), PrismChoirRig.S_HYMN, 3.0F, 1.4F);
    }

    private void land(ServerLevel level, Beam beam, LightBeam.Trace trace) {
        switch (trace.end()) {
            case RETURNED -> {
                beam.returned = true;
                beam.ended = true;
                BossSound.play(level, choir.position(), PrismChoirRig.S_RETURNED, 3.0F, 1.0F);
                level.sendParticles(PrismChoirRig.fx(PrismChoirRig.P_GLINT), choir.getX(), choir.getY() + 1.0,
                        choir.getZ(), 30, 2.0, 0.5, 2.0, 0.1);
                choir.finisher().free(); // a returned beam frees whoever the Held Note holds
            }
            case PLAYER -> {
                Player p = trace.player();
                if (p != null && beam.struck.add(p.getUUID())) strike(level, p, beam.share, "prism_choir_beam", GRACE);
            }
            case STOPPED -> {
                List<Vec3> pts = trace.points();
                belfry.shatter(level, BlockPos.containing(pts.get(pts.size() - 1)));
            }
            default -> {
            }
        }
    }

    private Vec3 source(Beam beam) {
        if (beam.bell < 0) return heartAt();
        Vec3 at = beam.mirror != null ? belfry.pane(beam.mirror) : beam.target != null ? beam.target.position() : beam.aim;
        return bellAt(at);
    }

    /** Where it points: its mirror's pane, or a Solo's aim turning after its player. */
    private Vec3 toward(Beam beam, Vec3 source) {
        if (beam.mirror != null) return belfry.pane(beam.mirror);
        if (beam.target == null) return beam.aim;
        Vec3 want = beam.target.position().add(0.0, beam.target.getBbHeight() * 0.55, 0.0);
        if (!beam.firing()) {
            beam.aim = want;
            return want;
        }
        double have = Math.atan2(beam.aim.z - source.z, beam.aim.x - source.x);
        double goal = Math.atan2(want.z - source.z, want.x - source.x);
        double turn = Math.max(-SOLO_TURN, Math.min(SOLO_TURN, wrap(goal - have)));
        double a = have + turn, r = Math.hypot(want.x - source.x, want.z - source.z);
        beam.aim = new Vec3(source.x + Math.cos(a) * r, want.y, source.z + Math.sin(a) * r);
        return beam.aim;
    }

    private static double wrap(double a) {
        while (a > Math.PI) a -= 2 * Math.PI;
        while (a < -Math.PI) a += 2 * Math.PI;
        return a;
    }

    /** Ends every beam at once (the Octave starts, the fight ends), unlocking their panes. */
    void stopAll(ServerLevel level) {
        for (Beam beam : beams) {
            if (beam.mirror != null) belfry.lock(level, beam.mirror, false);
            if (beam.bell >= 0) choir.sing(beam.bell, false);
        }
        beams.clear();
    }

    /** {@code share} of {@code p}'s health as the Choir's {@code type}, unless {@code p} is in grace; then grace. */
    boolean strike(ServerLevel level, Player p, float share, String type, int grace) {
        long now = level.getGameTime();
        Long until = graceUntil.get(p.getUUID());
        if (until != null && until > now) return false;
        graceUntil.put(p.getUUID(), now + grace);
        p.hurt(damage(type), p.getMaxHealth() * share);
        return true;
    }

    DamageSource damage(String name) {
        ResourceKey<DamageType> key = ResourceKey.create(Registries.DAMAGE_TYPE, ExileFrontier.id(name));
        return new DamageSource(choir.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(key), choir);
    }
}
