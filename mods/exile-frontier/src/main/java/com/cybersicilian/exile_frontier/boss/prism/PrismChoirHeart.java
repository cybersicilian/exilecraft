package com.cybersicilian.exile_frontier.boss.prism;

import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Phase 3, the Heart (docs/bosses/19-prism-choir.md, #3101): the bare heart's Lighthouse, a beam 2 blocks up that turns
 * 3° a tick for one turn (two, opposite, from 10%: the Twin); its Keynote on an inner mirror between sweeps, which
 * returned reels it; its Flare, a white wash for anyone facing it without a tinted lens ({@link TintedLensItem});
 * and a Solo from each bell that survived the Octave,
 * one every {@link #SOLO_EVERY} ticks. A Lighthouse beam that passes a home-facing pane is returned: the heart loses
 * {@link #RETURN_SHARE} of its health and reels 20 ticks, and the light pushes that pane a step off home.
 *
 * <p>Dissonant's Discord ({@link PrismChoirDiscord}, #3199): once the heart is split, a Lighthouse beam returned by a
 * glazed rim pane lights the shard of its tint instead of taking the 1%, and the Keynote sings at two opposite inner
 * mirrors at once. The Flare's wash is drawn on the screens of those it catches ({@link #wash}).
 */
public final class PrismChoirHeart {
    static final int SWEEP_TELL = 40, SWEEP_TICKS = 120, SWEEP_EVERY = 300, KEYNOTE_TELL = 40, KEYNOTE_EVERY = 200;
    public static final int FLARE_WASH = 60;
    static final int FLARE_TELL = 40, FLARE_EVERY = 460, SOLO_EVERY = 240, RETURN_REEL = 20;
    static final int KEYNOTE_REEL = 40;
    /** The wash at its whitest: never quite opaque, so a tell's shape still shows through it. */
    public static final float WASH_PEAK = 0.92F;
    static final double TURN = Math.toRadians(3.0), FLARE_CONE = Math.cos(Math.toRadians(70.0));
    static final float SWEEP = 0.25F, KEYNOTE = 0.25F, RETURN_SHARE = 0.01F, TWIN_AT = 0.10F;

    private final PrismChoirEntity choir;
    private final PrismBelfry belfry;
    private final ChoirBeams beams;
    private final PrismChoirOctave octave;
    private int sweepIn = 60, keynoteIn = 140, flareIn = 240, soloIn = SOLO_EVERY, soloNext;
    private int sweepTell, sweepLeft, flareTell, quiet;
    private double angle;
    private boolean twin;
    private final Set<UUID> swept = new HashSet<>();
    private final Set<BlockPos> returnedBy = new HashSet<>();
    private final PrismChoirDiscord discord;

    PrismChoirHeart(PrismChoirEntity choir, PrismBelfry belfry, ChoirBeams beams, PrismChoirOctave octave) {
        this.choir = choir;
        this.belfry = belfry;
        this.beams = beams;
        this.octave = octave;
        this.discord = new PrismChoirDiscord(choir, belfry);
    }

    PrismChoirDiscord discord() {
        return discord;
    }

    boolean sweeping() {
        return sweepTell > 0 || sweepLeft > 0;
    }

    void tick(ServerLevel level, List<Player> fighters) {
        beams.tick(level, this::ended);
        discord.tick(level);
        tickSweep(level, fighters);
        tickFlare(level, fighters);
        if (quiet > 0) quiet--;
        if (choir.windingUp() || quiet > 0) return;
        if (!sweeping() && flareTell == 0 && --sweepIn <= 0) {
            sweepIn = SWEEP_EVERY;
            startSweep(level, fighters);
            return;
        }
        if (!sweeping() && !beams.any() && --keynoteIn <= 0) {
            keynoteIn = KEYNOTE_EVERY;
            keynote(level);
        }
        if (!sweeping() && flareTell == 0 && --flareIn <= 0) {
            flareIn = FLARE_EVERY;
            flareTell = FLARE_TELL;
            choir.act(PrismChoirRig.Act.FLARE);
            BossSound.play(level, choir.position(), PrismChoirRig.S_HYMN, 3.0F, 2.0F);
        }
        List<Integer> survivors = octave.survivors();
        if (!survivors.isEmpty() && --soloIn <= 0 && !fighters.isEmpty()) {
            soloIn = SOLO_EVERY / survivors.size();
            int bell = survivors.get(soloNext++ % survivors.size());
            Player p = fighters.get(choir.getRandom().nextInt(fighters.size()));
            beams.start(new ChoirBeams.Beam(ChoirBeams.Kind.SOLO, bell, PrismBelfry.TINTS[bell], null, p,
                    PrismChoirSong.SOLO, PrismChoirSong.SOLO_TELL, PrismChoirSong.SOLO_HOLD, 0, p.position()));
        }
    }

    /** A beam of the Heart's ended: a returned Keynote reels it {@link #KEYNOTE_REEL} ticks (it takes 150%). */
    void ended(ChoirBeams.Beam b) {
        if (b.kind == ChoirBeams.Kind.KEYNOTE && b.returned) {
            choir.act(PrismChoirRig.Act.KEYNOTE_REEL);
            choir.reelFor(KEYNOTE_REEL);
        }
    }

    // ---- the Lighthouse ----

    private void startSweep(ServerLevel level, List<Player> fighters) {
        twin = choir.getHealth() <= choir.getMaxHealth() * TWIN_AT;
        Player p = fighters.isEmpty() ? null : fighters.get(choir.getRandom().nextInt(fighters.size()));
        angle = p == null ? 0.0 : Math.atan2(p.getZ() - choir.getZ(), p.getX() - choir.getX()) + Math.PI / 2.0;
        sweepTell = SWEEP_TELL;
        swept.clear();
        returnedBy.clear();
        choir.act(twin ? PrismChoirRig.Act.SWEEP_TWIN : PrismChoirRig.Act.SWEEP);
        BossSound.play(level, choir.position(), PrismChoirRig.S_HYMN, 3.0F, 0.6F);
    }

    private void tickSweep(ServerLevel level, List<Player> fighters) {
        if (sweepTell > 0) {
            if (sweepTell % 4 == 0) {
                for (Vec3 dir : dirs()) PrismBelfry.draw(level, trace(level, dir), PrismBelfry.WHITE, false);
            }
            if (--sweepTell == 0) sweepLeft = SWEEP_TICKS;
            return;
        }
        if (sweepLeft <= 0) return;
        sweepLeft--;
        angle += TURN;
        for (Vec3 dir : dirs()) {
            LightBeam.Trace t = trace(level, dir);
            PrismBelfry.draw(level, t, PrismBelfry.WHITE, true);
            switch (t.end()) {
                case RETURNED -> {
                    BlockPos pane = t.firstPane();
                    if (pane != null && returnedBy.add(pane)) {
                        // Split, a glazed rim pane bends the beam home to the shard of its tint and lights it.
                        if (!discord.light(level, pane)) {
                            choir.setHealth(Math.max(1.0F, choir.getHealth() - choir.getMaxHealth() * RETURN_SHARE));
                        }
                        choir.reelFor(RETURN_REEL);
                        belfry.knock(level, pane, 1); // the light pushes that pane a step off home
                        BossSound.play(level, choir.position(), PrismChoirRig.S_RETURNED, 3.0F, 1.2F);
                    }
                }
                case PLAYER -> {
                    Player p = t.player();
                    if (p != null && swept.add(p.getUUID())) beams.strike(level, p, SWEEP, "prism_choir_beam", ChoirBeams.GRACE);
                }
                case STOPPED -> belfry.shatter(level, BlockPos.containing(t.points().get(t.points().size() - 1)));
                default -> {
                }
            }
        }
        if (sweepLeft == 0) quiet = 20;
    }

    private Vec3[] dirs() {
        Vec3 a = new Vec3(Math.cos(angle), 0.0, Math.sin(angle));
        return twin ? new Vec3[]{a, a.scale(-1.0)} : new Vec3[]{a};
    }

    /** One Lighthouse beam: from 2 blocks out of the heart, at pane height, out along {@code dir}. Home: the heart. */
    private LightBeam.Trace trace(ServerLevel level, Vec3 dir) {
        Vec3 hub = new Vec3(choir.getX(), belfry.mirrorY() + LightBeam.PANE_UP, choir.getZ());
        return LightBeam.trace(level, hub.add(dir.scale(2.0)), hub.add(dir.scale(LightBeam.REACH)), hub, belfry.mirrorY());
    }

    // ---- the Keynote ----

    private void keynote(ServerLevel level) {
        List<BlockPos> inner = belfry.inner();
        if (inner.isEmpty()) return;
        int at = choir.getRandom().nextInt(inner.size());
        choir.act(PrismChoirRig.Act.KEYNOTE);
        // Split (Dissonant), it sings at two opposite inner mirrors at once.
        int voices = discord.split() && inner.size() >= 2 ? 2 : 1;
        for (int v = 0; v < voices; v++) {
            BlockPos mirror = inner.get((at + v * inner.size() / 2) % inner.size());
            belfry.knock(level, mirror, 1 + choir.getRandom().nextInt(2));
            beams.start(new ChoirBeams.Beam(ChoirBeams.Kind.KEYNOTE, -1, PrismBelfry.WHITE, mirror, null, KEYNOTE,
                    KEYNOTE_TELL, PrismChoirSong.HOLD, 0, belfry.pane(mirror)));
        }
    }

    // ---- the Flare ----

    private void tickFlare(ServerLevel level, List<Player> fighters) {
        if (flareTell <= 0 || --flareTell > 0) return;
        Vec3 heart = choir.position().add(0.0, 1.0, 0.0);
        for (Player p : fighters) {
            Vec3 to = heart.subtract(p.getEyePosition()).normalize();
            if (p.getViewVector(1.0F).dot(to) < FLARE_CONE || behindPane(level, p.getEyePosition(), heart)) continue;
            if (TintedLensItem.shaded(p)) continue; // a tinted lens over the eyes: the Flare is only bright (#3454)
            // A white wash over their screen, fading over 60 ticks (client/PrismFlareOverlay).
            if (p instanceof net.minecraft.server.level.ServerPlayer sp) choir.wash(sp);
        }
        BossSound.play(level, heart, PrismChoirRig.S_FLARE, 3.0F, 1.0F);
        quiet = 20; // the next tell never starts until 20 ticks after it
    }

    /**
     * How white the Flare's wash is {@code age} ticks after it lands, 0 to {@link #WASH_PEAK}: half gone by tick 20,
     * all gone at {@link #FLARE_WASH}.
     */
    public static float wash(float age) {
        if (age < 0.0F || age >= FLARE_WASH) return 0.0F;
        float left = age < 20.0F ? 1.0F - 0.5F * age / 20.0F : 0.5F * (1.0F - (age - 20.0F) / (FLARE_WASH - 20.0F));
        return WASH_PEAK * left;
    }

    /** Whether a mirror's pane stands between {@code eye} and {@code heart}. */
    private boolean behindPane(ServerLevel level, Vec3 eye, Vec3 heart) {
        for (BlockPos m : belfry.mirrors()) {
            Vec3 pane = belfry.pane(m);
            Vec3 seg = heart.subtract(eye);
            double t = Math.max(0.0, Math.min(1.0, pane.subtract(eye).dot(seg) / seg.lengthSqr()));
            Vec3 near = eye.add(seg.scale(t));
            if (near.distanceTo(pane) <= LightBeam.HALF_PANE) return true;
        }
        return false;
    }
}
