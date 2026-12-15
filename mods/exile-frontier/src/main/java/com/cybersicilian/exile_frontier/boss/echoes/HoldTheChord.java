package com.cybersicilian.exile_frontier.boss.echoes;

import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Hold the Chord (docs/bosses/21-echoes.md § The memorable moment; #3111): the Broken Chord's scene as phase 2 begins.
 * The heart rises {@link #RISE} blocks and draws one circle of radius {@link #R} at the well with a pip for every
 * player; the four notes circle it at radius {@link #NOTES_R}. For {@link #LENGTH} ticks the pips fill while everyone is
 * inside and drain while anyone is out; {@link #NEED} ticks of full house wins ({@link #NEED_SOLO} alone).
 * <ul>
 *   <li>Every {@link #ARP_EVERY} ticks two notes dive into the circle on radius-2 circles under players (20%): step
 *   within the circle, not out of it.</li>
 *   <li>Every {@link #DISCORD_EVERY} ticks a Discord mark lands on one player (never alone). They carry it out of the
 *   circle, where it falls off them, and come back; still on them at the end of its {@link #DISCORD_FUSE}-tick fuse, it
 *   bursts for 30% on everyone else within 5.</li>
 * </ul>
 * Win: the chord holds, the plates blow off with one great chord, and the heart lies Struck for {@link #STRUCK} ticks
 * (200% damage taken). Lose: a 40% burst within 8 and no Struck window. Either way the slab then splits.
 */
final class HoldTheChord {
    static final int LENGTH = 300, NEED = 160, NEED_SOLO = 100, ARP_EVERY = 60, ARP_TELL = 25, ARP_GAP = 8,
            DISCORD_EVERY = 100, DISCORD_FUSE = 60, STRUCK = 160, RISE_TICKS = 20;
    static final double R = 4.0, NOTES_R = 7.0, RISE = 6.0;

    private final EchoEntity chord;
    private final ChordFight fight;
    private final Vec3 centre;
    private int t, full, arp = -1, fuse = -1;
    private boolean won;
    private @Nullable UUID marked;
    private final List<Vec3> dives = new ArrayList<>();

    HoldTheChord(EchoEntity chord, ChordFight fight) {
        this.chord = chord;
        this.fight = fight;
        this.centre = chord.shard().well();
    }

    boolean won() {
        return won;
    }

    /** One tick of the scene; true when it has ended. */
    boolean tick(ServerLevel level, List<Player> players) {
        t++;
        if (t == 1) {
            chord.act("hold_the_chord");
            BossSound.play(level, centre, "boss.broken_chord.hold", 4.0F, 1.0F);
        }
        double up = RISE * Math.min(1.0, (double) t / RISE_TICKS);
        chord.setPos(centre.x, centre.y + up, centre.z);
        placeNotes();
        List<Player> in = new ArrayList<>();
        for (Player p : players) if (inside(p, R)) in.add(p);
        boolean house = !players.isEmpty() && in.size() == players.size();
        full = Math.max(0, full + (house ? 1 : -1));
        int need = players.size() <= 1 ? NEED_SOLO : NEED;
        if (t % 4 == 0) {
            ChordFight.ring(level, centre, R, EchoesRig.fx(EchoesRig.P_MOTE));
            ChordFight.pips(level, centre, R, Math.max(1, players.size()), in.size());
            // the fill, as a second ring closing on the centre
            ChordFight.ring(level, centre, Math.max(0.3, R * (1.0 - (double) full / need)), EchoesRig.fx(EchoesRig.P_STARFIRE));
        }
        if (house && t % 20 == 0) BossSound.play(level, centre, "boss.broken_chord.pip", 1.5F, 0.8F + 0.1F * in.size());
        tickArpeggio(level, players);
        tickDiscord(level, players);
        if (full >= need) return end(level, players, true);
        return t >= LENGTH && end(level, players, false);
    }

    private boolean inside(Player p, double r) {
        double dx = p.getX() - centre.x, dz = p.getZ() - centre.z;
        return dx * dx + dz * dz <= r * r && Math.abs(p.getY() - centre.y) <= 3.0;
    }

    /** Notes 0 and 1 dive; 2 carries the discord; all circle the circle between. */
    private void placeNotes() {
        for (int i = 0; i < ChordFight.NOTES; i++) {
            if (i < dives.size() && arp >= 0) continue;
            if (i == 2 && marked != null) continue;
            double a = Math.toRadians(t * 3.0 + i * 90.0);
            fight.note(i).glide(centre.add(Math.cos(a) * NOTES_R, 1.0, Math.sin(a) * NOTES_R));
        }
    }

    private void tickArpeggio(ServerLevel level, List<Player> players) {
        if (arp < 0 && t % ARP_EVERY == 0 && !players.isEmpty()) {
            arp = 0;
            dives.clear();
            for (int i = 0; i < Math.min(2, players.size()); i++) {
                dives.add(players.get((i + chord.getRandom().nextInt(players.size())) % players.size()).position());
                BossSound.play(level, centre, "boss.broken_chord.arpeggio", 1.5F, 1.0F + 0.2F * i);
            }
        }
        if (arp < 0) return;
        arp++;
        for (int i = 0; i < dives.size(); i++) {
            Vec3 at = dives.get(i);
            int lands = ARP_TELL + i * ARP_GAP;
            if (arp < lands - ARP_GAP) {
                fight.note(i).glide(centre.add((i - 0.5) * 1.5, RISE + 2.0, 0.0));
            } else if (arp < lands) {
                fight.note(i).glide(at.add(0.0, 6.0 * (double) (lands - arp) / ARP_GAP, 0.0));
            } else if (arp == lands) {
                fight.note(i).glide(at);
                fight.note(i).strike();
                BossSound.play(level, at, "boss.broken_chord.dive", 2.0F, 1.0F + 0.2F * i);
                for (Player p : players) {
                    if (Math.hypot(p.getX() - at.x, p.getZ() - at.z) <= ChordFight.DIVE_R && Math.abs(p.getY() - at.y) <= 3.0) {
                        chord.strike(p, "broken_chord_dive", ChordFight.DIVE);
                    }
                }
            }
            if (arp < lands && arp % 3 == 0) ChordFight.ring(level, at, ChordFight.DIVE_R, EchoesRig.fx(EchoesRig.P_SPARK));
        }
        if (arp >= ARP_TELL + dives.size() * ARP_GAP + 10) {
            arp = -1;
            dives.clear();
        }
    }

    private void tickDiscord(ServerLevel level, List<Player> players) {
        if (marked == null) {
            if (t % DISCORD_EVERY != 0 || players.size() < 2 || t + DISCORD_FUSE > LENGTH) return;
            Player m = players.get(chord.getRandom().nextInt(players.size()));
            marked = m.getUUID();
            fuse = DISCORD_FUSE;
            BossSound.play(level, m.position(), "boss.broken_chord.discord", 2.0F, 0.8F);
            return;
        }
        Player m = level.getPlayerByUUID(marked);
        if (m == null || !m.isAlive() || !players.contains(m)) {
            marked = null;
            return;
        }
        Vec3 at = m.position();
        double a = Math.toRadians(t * 6.0);
        fight.note(2).glide(at.add(Math.cos(a) * ChordFight.DISCORD_R, 1.0, Math.sin(a) * ChordFight.DISCORD_R));
        if (t % 4 == 0) ChordFight.ring(level, at, ChordFight.DISCORD_R, EchoesRig.fx(EchoesRig.P_SPARK));
        if (!inside(m, R + 1.0)) { // carried out: it falls off them
            marked = null;
            level.sendParticles(EchoesRig.fx(EchoesRig.P_SPARK), at.x, at.y + 1.0, at.z, 20, 0.5, 0.8, 0.5, 0.1);
            BossSound.play(level, at, "boss.broken_chord.pip", 2.0F, 0.6F);
            return;
        }
        if (--fuse > 0) return;
        marked = null;
        fight.note(2).strike();
        BossSound.play(level, at, "boss.broken_chord.discord", 3.0F, 0.6F);
        for (Player p : players) {
            if (p != m && p.distanceToSqr(m) <= ChordFight.DISCORD_R * ChordFight.DISCORD_R) {
                chord.strike(p, "broken_chord_discord", ChordFight.DISCORD);
            }
        }
    }

    private boolean end(ServerLevel level, List<Player> players, boolean held) {
        won = held;
        chord.setPos(centre.x, centre.y, centre.z);
        if (held) {
            BossSound.play(level, centre, "boss.broken_chord.held", 5.0F, 0.8F);
            level.sendParticles(EchoesRig.fx(EchoesRig.P_SHARD), centre.x, centre.y + 1.5, centre.z, 60, 1.5, 1.5, 1.5, 0.3);
            BossImpact.shake(level, centre, 32.0, 0.6F, 20);
            fight.strike(STRUCK, ChordFight.STRUCK_HIT);
        } else {
            BossSound.play(level, centre, "boss.broken_chord.burst", 5.0F, 0.5F);
            ChordFight.ring(level, centre, ChordFight.BURST_R, EchoesRig.fx(EchoesRig.P_STARFIRE));
            for (Player p : players) if (inside(p, ChordFight.BURST_R)) chord.strike(p, "broken_chord_burst", ChordFight.BURST);
        }
        return true;
    }
}
