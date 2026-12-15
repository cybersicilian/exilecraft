package com.cybersicilian.exile_frontier.boss.wyrm;

import com.cybersicilian.exile_frontier.boss.wyrm.CrucibleWyrmEntity.Blow;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * The Wake slop (docs/bosses/17-crucible-wyrm.md § Phase 1; #3145). As the Wyrm's lap brings its head within
 * {@link #NEAR} blocks of a standing deck's middle, the deck's outer two rings hiss and glow ({@link #TELL} ticks);
 * then molten glass slops over them for {@link #SLOP} ticks: 15% and three seconds of fire, once a slop, never a
 * shove. The deck's middle 5 × 5 stays dry. A deck is slopped at most once every {@link #COOL} ticks (every second
 * lap), and never while the Wyrm is coiled, boardable or ridden, so nobody stepping aboard is slopped off the edge.
 */
final class WyrmWake {
    static final int TELL = 30, SLOP = 40, COOL = 600, FIRE = 60, OUTER = 2;
    static final double NEAR = 9.0;
    /** Against the Breach's 30%: 15%. */
    static final float WEIGHT = 0.5F;

    private final CrucibleWyrmEntity wyrm;
    private final int[] tell = new int[WyrmBasin.DECKS], slop = new int[WyrmBasin.DECKS], cool = new int[WyrmBasin.DECKS];
    private final List<Set<UUID>> hit = new ArrayList<>();

    WyrmWake(CrucibleWyrmEntity wyrm) {
        this.wyrm = wyrm;
        for (int i = 0; i < WyrmBasin.DECKS; i++) hit.add(new HashSet<>());
    }

    /** Whether a slop wets the cell {@code ring} cells in from a deck's edge: its outer two rings. */
    static boolean wets(int ring) {
        return ring >= 0 && ring < OUTER;
    }

    void tick(ServerLevel level) {
        WyrmBasin basin = wyrm.basin();
        if (!basin.raised()) return;
        Vec3 home = wyrm.home();
        boolean quiet = wyrm.coil().active() || wyrm.ride().boardable() || wyrm.ride().ridden() || wyrm.under();
        for (int i = 0; i < WyrmBasin.DECKS; i++) {
            if (cool[i] > 0) cool[i]--;
            Vec3 d = WyrmBasin.deck(home, i);
            if (basin.sunk(i)) {
                tell[i] = slop[i] = 0;
                continue;
            }
            if (tell[i] > 0) {
                if (tell[i] % 3 == 0) glow(level, d, 6);
                if (--tell[i] == 0) {
                    slop[i] = SLOP;
                    hit.get(i).clear();
                    WyrmRig.sound(level, d, WyrmRig.S_SLOP, 3.0F, 1.0F);
                }
                continue;
            }
            if (slop[i] > 0) {
                slop[i]--;
                glow(level, d, 10);
                if (slop[i] % 5 != 0) continue;
                for (Player p : wyrm.players(48.0)) {
                    if (!wets(WyrmBasin.ringOf(home, i, p.position())) || Math.abs(p.getY() - d.y) > 1.5) continue;
                    if (!hit.get(i).add(p.getUUID())) continue;
                    if (wyrm.strike(p, Blow.SLOP, WEIGHT, 0.0)) p.setRemainingFireTicks(Math.max(p.getRemainingFireTicks(), FIRE));
                }
                continue;
            }
            if (quiet || cool[i] > 0 || Math.hypot(wyrm.getX() - d.x, wyrm.getZ() - d.z) > NEAR) continue;
            tell[i] = TELL;
            cool[i] = COOL;
            WyrmRig.sound(level, d, WyrmRig.S_WAKE_TELL, 3.0F, 1.0F);
        }
    }

    /** Embers on the deck's outer two rings. */
    private void glow(ServerLevel level, Vec3 deck, int count) {
        for (int n = 0; n < count; n++) {
            double along = (wyrm.getRandom().nextDouble() * 2.0 - 1.0) * (WyrmBasin.HALF + 0.5);
            double out = (WyrmBasin.HALF + 0.5 - wyrm.getRandom().nextDouble() * OUTER) * (wyrm.getRandom().nextBoolean() ? 1.0 : -1.0);
            boolean x = wyrm.getRandom().nextBoolean();
            level.sendParticles(WyrmRig.fx(WyrmRig.P_EMBER), deck.x + (x ? out : along), deck.y + 0.1, deck.z + (x ? along : out),
                    1, 0.1, 0.05, 0.1, 0.01);
        }
    }

    void clear() {
        for (int i = 0; i < WyrmBasin.DECKS; i++) tell[i] = slop[i] = cool[i] = 0;
    }
}
