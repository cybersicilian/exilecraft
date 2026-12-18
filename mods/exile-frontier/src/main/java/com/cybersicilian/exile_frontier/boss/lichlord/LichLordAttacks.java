package com.cybersicilian.exile_frontier.boss.lichlord;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_frontier.boss.GroundLane;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.boss.lichlord.LichLordEntity.Blow;
import com.cybersicilian.exile_frontier.boss.lichlord.LichLordRig.Act;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Lich Lord's attacks (docs/bosses/33-lich-lord.md § Attacks). Each figure is a share of an on-band player's
 * health and is halved on a Kept player ({@code LichLordEntity.strike}); every one aims at whoever is most alone.
 *
 * <ul>
 *   <li><b>Pale Lance</b> ({@link #LANCE}%): the sceptre levels ({@link LichLordRig#LANCE_TELL} ticks) and a thread of
 *   light joins him to the player most alone. Step beside someone and the thread breaks: it re-aims once, then fires
 *   down the line to where its mark last stood.</li>
 *   <li><b>Sunder</b> ({@link #SUNDER}%): a line drawn across the floor between the players (30 ticks), then a wall of
 *   ribs along it for {@link #WALL_STANDS} ticks. A few blows break a rib; or walk round its end.</li>
 *   <li><b>Grasp of the Unmourned</b> ({@link #GRASP}%): circles under the three players most alone (26 ticks); whoever
 *   is still in one is held {@link #GRASP_HOLD} ticks, unless Kept. Gone with his asking hand.</li>
 *   <li><b>Banish</b> (phase two on, {@link #BANISH}%): a crimson thread to one player (40 ticks, twice that with his
 *   crown broken), then they are thrown to the oubliette. Break the line of sight and it fails.</li>
 *   <li><b>Long Night</b> (phase two on): the court goes dark for six seconds after 60 ticks' warning, and the Lance
 *   fires twice in it.</li>
 *   <li><b>Mass Grave</b> (Hollow's counter, {@link #MASS_GRAVE}%): once he has watched three players fight in one
 *   knot, a circle under any such knot (30 ticks). Company is within five blocks, not on one tile.</li>
 * </ul>
 */
final class LichLordAttacks {
    enum Move { LANCE, SUNDER, GRASP, BANISH, LONG_NIGHT, MASS_GRAVE }

    static final int REST = 40, REST_LATE = 28, NIGHT_EVERY = 500;
    static final float LANCE = 16.0F, SUNDER = 10.0F, GRASP = 12.0F, BANISH = 8.0F, MASS_GRAVE = 20.0F;
    static final double LANCE_REACH = 40.0, LANCE_WIDTH = 1.0, SUNDER_HALF = 14.0, SUNDER_WIDTH = 1.0, GRASP_RADIUS = 1.8,
            MASS_RADIUS = 2.5, KNOT = 2.0;
    static final int GRASP_MARKS = 3, GRASP_HOLD = 40, WALL_STANDS = 160, WALL_HIGH = 3, KNOTS_TO_LEARN = 5;

    private final LichLordEntity lord;
    private int cooldown = 60;
    private int nightLances;
    private long lastNight = -NIGHT_EVERY;
    /** Sunder's ribs standing, each with the game time it falls at. */
    private final Map<BlockPos, Long> walls = new HashMap<>();
    /** The Hollow counter: how often he has seen three players in one knot, and whether he has learned from it. */
    private int knots;
    private boolean massGrave;

    LichLordAttacks(LichLordEntity lord) {
        this.lord = lord;
    }

    boolean learned() {
        return massGrave;
    }

    void learn(boolean learned) {
        massGrave = learned;
    }

    void tick(ServerLevel level) {
        if (lord.busy()) return;
        if (level.getGameTime() % 20 == 0) watchKnots(level);
        if (cooldown > 0) {
            cooldown--;
            return;
        }
        LivingEntity target = lord.getTarget();
        if (target == null || !target.isAlive()) return;
        Move move = pick(level);
        cooldown = move != null && perform(level, move) ? (lord.phase() >= 3 ? REST_LATE : REST) : 10;
        if (nightLances > 0 && lord.night()) cooldown = 14; // the Lance comes twice in the dark
    }

    private @Nullable Move pick(ServerLevel level) {
        if (nightLances > 0 && lord.night()) return Move.LANCE;
        int phase = lord.phase();
        int here = lord.players(LichLordEntity.PRESENT).size();
        List<Move> deck = new ArrayList<>();
        add(deck, Move.LANCE, 3);
        add(deck, Move.SUNDER, 2);
        add(deck, Move.GRASP, lord.parts().broken(LichLordRig.ASKING_HAND) ? 0 : 2);
        add(deck, Move.BANISH, phase >= 2 && !lord.banishedAny() && here > 0 ? 2 : 0);
        add(deck, Move.LONG_NIGHT, phase >= 2 && !lord.night() && level.getGameTime() - lastNight >= NIGHT_EVERY ? 1 : 0);
        add(deck, Move.MASS_GRAVE, massGrave && knot() != null ? 3 : 0);
        return deck.isEmpty() ? null : deck.get(lord.getRandom().nextInt(deck.size()));
    }

    private static void add(List<Move> deck, Move move, int weight) {
        for (int i = 0; i < weight; i++) deck.add(move);
    }

    private boolean perform(ServerLevel level, Move move) {
        return switch (move) {
            case LANCE -> paleLance(level);
            case SUNDER -> sunder(level);
            case GRASP -> grasp(level);
            case BANISH -> banish(level);
            case LONG_NIGHT -> longNight(level);
            case MASS_GRAVE -> massGrave(level);
        };
    }

    private long now() {
        return lord.level().getGameTime();
    }

    private static void thread(ServerLevel level, Vec3 from, Vec3 to, ParticleOptions mote) {
        int steps = Math.max(2, (int) (from.distanceTo(to) * 2.0));
        for (int i = 0; i <= steps; i++) {
            Vec3 at = from.lerp(to, i / (double) steps);
            level.sendParticles(mote, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    /** How far {@code p} is from the segment {@code a} to {@code b}, on the floor. */
    private static double fromLine(Vec3 p, Vec3 a, Vec3 b) {
        double abx = b.x - a.x, abz = b.z - a.z, len = abx * abx + abz * abz;
        double t = len < 1.0E-6 ? 0.0 : Mth.clamp(((p.x - a.x) * abx + (p.z - a.z) * abz) / len, 0.0, 1.0);
        double dx = p.x - (a.x + abx * t), dz = p.z - (a.z + abz * t);
        return Math.sqrt(dx * dx + dz * dz);
    }

    // ---- Pale Lance ----

    private boolean paleLance(ServerLevel level) {
        List<Player> order = lord.mostAlone();
        if (order.isEmpty()) return false;
        Player first = order.get(0);
        if (!lord.director().admit(first.getUUID(), now(), LichLordRig.LANCE_TELL)) return false;
        if (nightLances > 0) nightLances--;
        lord.face(first.position());
        lord.act(Act.LANCE);
        BossSound.play(level, lord.sceptreAt(), LichLordRig.S_LANCE, 2.5F, 0.7F);
        Player[] mark = {first};
        boolean[] reaimed = {false}, locked = {false};
        Vec3[] aim = {first.position().add(0.0, 1.0, 0.0)};
        GroundTell tell = (lvl, progress) -> {
            if (!locked[0]) {
                if (mark[0].isAlive() && lord.kept(mark[0])) { // the thread breaks on company
                    Player next = null;
                    if (!reaimed[0]) {
                        for (Player p : lord.mostAlone()) {
                            if (p != mark[0] && !lord.kept(p)) {
                                next = p;
                                break;
                            }
                        }
                    }
                    if (next != null) {
                        reaimed[0] = true;
                        mark[0] = next;
                        lord.face(next.position());
                    } else {
                        locked[0] = true; // nobody else is alone: it fires where its mark stood
                    }
                }
                if (!locked[0] && mark[0].isAlive()) aim[0] = mark[0].position().add(0.0, 1.0, 0.0);
                if (progress >= 0.8) locked[0] = true;
            }
            thread(lvl, lord.sceptreAt(), aim[0], LichLordRig.fx(LichLordRig.P_THREAD));
        };
        lord.windUp(LichLordRig.LANCE_TELL, tell, () -> {
            Vec3 from = lord.sceptreAt();
            Vec3 dir = aim[0].subtract(from);
            if (dir.lengthSqr() < 1.0E-4) return;
            Vec3 to = from.add(dir.normalize().scale(Math.min(LANCE_REACH, dir.length() + 3.0)));
            thread(level, from, to, LichLordRig.fx(LichLordRig.P_FIRE));
            BossSound.play(level, to, LichLordRig.S_LANCE, 2.5F, 1.4F);
            for (Player p : lord.players(LANCE_REACH)) {
                Vec3 body = p.position().add(0.0, 1.0, 0.0);
                if (fromLine(body, from, to) <= LANCE_WIDTH && Math.abs(body.y - aim[0].y) <= 2.0) {
                    lord.strike(p, Blow.LANCE, LANCE, p.position().subtract(lord.position()), 0.5);
                }
            }
        });
        return true;
    }

    // ---- Sunder ----

    private boolean sunder(ServerLevel level) {
        if (!lord.director().admit(null, now(), LichLordRig.SUNDER_TELL)) return false;
        List<Player> here = lord.players(LichLordEntity.PRESENT);
        if (here.isEmpty()) return false;
        // Through the middle of the two players farthest apart, across the line between them; alone, between him and you.
        Vec3 a = here.get(0).position(), b = lord.position();
        double widest = -1.0;
        for (Player p : here) {
            for (Player q : here) {
                double d = p.distanceToSqr(q);
                if (p != q && d > widest) {
                    widest = d;
                    a = p.position();
                    b = q.position();
                }
            }
        }
        Vec3 mid = a.add(b).scale(0.5);
        Vec3 along = new Vec3(-(b.z - a.z), 0.0, b.x - a.x);
        along = along.lengthSqr() < 1.0E-4 ? new Vec3(1.0, 0.0, 0.0) : along.normalize();
        double floor = lord.getY();
        Vec3 from = new Vec3(mid.x - along.x * SUNDER_HALF, floor, mid.z - along.z * SUNDER_HALF);
        Vec3 to = new Vec3(mid.x + along.x * SUNDER_HALF, floor, mid.z + along.z * SUNDER_HALF);
        lord.face(mid);
        lord.act(Act.SUNDER);
        BossSound.play(level, mid, LichLordRig.S_SUNDER, 2.5F, 0.8F);
        lord.windUp(LichLordRig.SUNDER_TELL, new GroundLane(from, to, SUNDER_WIDTH, LichLordRig.fx(LichLordRig.P_ASH)), () -> {
            for (Player p : lord.players(LichLordEntity.PRESENT)) {
                if (fromLine(p.position(), from, to) <= SUNDER_WIDTH && Math.abs(p.getY() - floor) <= 3.0) {
                    lord.strike(p, Blow.SUNDER, SUNDER, p.position().subtract(mid), 0.6);
                }
            }
            raiseWall(level, from, to);
        });
        return true;
    }

    /** The ribs along Sunder's line: laid only in air, never on a creature, and only over something solid. */
    private void raiseWall(ServerLevel level, Vec3 from, Vec3 to) {
        long falls = now() + WALL_STANDS;
        int steps = (int) (from.distanceTo(to) * 2.0);
        for (int i = 0; i <= steps; i++) {
            Vec3 at = from.lerp(to, i / (double) steps);
            BlockPos foot = BlockPos.containing(at.x, at.y + 0.1, at.z);
            if (level.getBlockState(foot.below()).isAir()) continue;
            if (!level.getEntitiesOfClass(LivingEntity.class, new AABB(foot).expandTowards(0.0, WALL_HIGH - 1.0, 0.0), e -> e != lord).isEmpty()) continue;
            for (int y = 0; y < WALL_HIGH; y++) {
                BlockPos rib = foot.above(y);
                if (!level.getBlockState(rib).isAir()) break;
                level.setBlock(rib, LichLordRegistry.RIB_WALL.get().defaultBlockState(), Block.UPDATE_ALL);
                walls.put(rib, falls);
            }
        }
    }

    void clearWalls(ServerLevel level) {
        for (BlockPos rib : walls.keySet()) {
            if (level.getBlockState(rib).is(LichLordRegistry.RIB_WALL.get())) level.setBlock(rib, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        walls.clear();
    }

    void tickHazards(ServerLevel level) {
        if (walls.isEmpty() || level.getGameTime() % 10 != 0) return;
        long now = level.getGameTime();
        for (Iterator<Map.Entry<BlockPos, Long>> it = walls.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<BlockPos, Long> rib = it.next();
            if (rib.getValue() > now) continue;
            if (level.getBlockState(rib.getKey()).is(LichLordRegistry.RIB_WALL.get())) {
                level.setBlock(rib.getKey(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                level.sendParticles(LichLordRig.fx(LichLordRig.P_ASH), rib.getKey().getX() + 0.5, rib.getKey().getY() + 0.5,
                        rib.getKey().getZ() + 0.5, 3, 0.2, 0.2, 0.2, 0.02);
            }
            it.remove();
        }
    }

    // ---- Grasp of the Unmourned ----

    private boolean grasp(ServerLevel level) {
        if (!lord.director().admit(null, now(), LichLordRig.GRASP_TELL)) return false;
        List<Player> order = lord.mostAlone();
        if (order.isEmpty()) return false;
        List<GroundMark> marks = new ArrayList<>(GRASP_MARKS);
        for (int i = 0; i < Math.min(GRASP_MARKS, order.size()); i++) {
            marks.add(new GroundMark(order.get(i).position(), GRASP_RADIUS, LichLordRig.fx(LichLordRig.P_ASH)));
        }
        GroundTell all = (lvl, progress) -> marks.forEach(m -> m.draw(lvl, progress));
        lord.act(Act.GRASP);
        BossSound.play(level, lord.position(), LichLordRig.S_GRASP, 2.5F, 0.8F);
        lord.windUp(LichLordRig.GRASP_TELL, all, () -> {
            for (GroundMark m : marks) {
                level.sendParticles(LichLordRig.fx(LichLordRig.P_ASH), m.at().x, m.at().y + 0.6, m.at().z, 24, GRASP_RADIUS * 0.4, 0.6, GRASP_RADIUS * 0.4, 0.04);
                for (Player p : lord.players(LichLordEntity.PRESENT)) {
                    if (p.position().distanceToSqr(m.at()) > GRASP_RADIUS * GRASP_RADIUS) continue;
                    boolean kept = lord.kept(p);
                    if (lord.strike(p, Blow.GRASP, GRASP, Vec3.ZERO, 0.0) && !kept) { // a Kept player is let go at once
                        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, GRASP_HOLD, 6));
                        p.addEffect(new MobEffectInstance(MobEffects.JUMP, GRASP_HOLD, 128, false, false));
                    }
                }
            }
        });
        return true;
    }

    // ---- Banish ----

    private boolean banish(ServerLevel level) {
        List<Player> here = lord.players(LichLordEntity.LEASH + 2.0);
        here.removeIf(lord::isBanished);
        if (here.isEmpty()) return false;
        int marks = Math.min(lord.phase() >= 3 ? 2 : 1, Math.max(1, here.size() - 1)); // never the whole group at once
        List<Player> marked = new ArrayList<>(marks);
        for (int i = 0; i < marks; i++) marked.add(here.remove(lord.getRandom().nextInt(here.size())));
        int tell = lord.parts().broken(LichLordRig.CROWN) ? LichLordRig.BANISH_TELL * 2 : LichLordRig.BANISH_TELL;
        if (!lord.director().admit(marked.get(0).getUUID(), now(), tell)) return false;
        lord.face(marked.get(0).position());
        lord.act(Act.BANISH);
        BossSound.play(level, lord.position(), LichLordRig.S_NIGHT, 2.5F, 1.3F);
        GroundTell threads = (lvl, progress) -> {
            for (Player p : marked) {
                if (p.isAlive()) thread(lvl, lord.sceptreAt(), p.position().add(0.0, 1.0, 0.0), LichLordRig.CRIMSON);
            }
        };
        lord.windUp(tell, threads, () -> {
            for (Player p : marked) {
                if (!p.isAlive() || p.distanceToSqr(lord) > LichLordEntity.PRESENT * LichLordEntity.PRESENT || !lord.hasLineOfSight(p)) continue;
                lord.strike(p, Blow.BANISH, BANISH, Vec3.ZERO, 0.0);
                if (p.isAlive()) lord.banish(level, p);
            }
        });
        return true;
    }

    // ---- Long Night ----

    private boolean longNight(ServerLevel level) {
        if (!lord.director().admit(null, now(), LichLordRig.NIGHT_TELL)) return false;
        lastNight = now();
        lord.act(Act.LONG_NIGHT);
        BossSound.play(level, lord.position(), LichLordRig.S_NIGHT, 3.0F, 0.6F);
        GroundTell closing = (lvl, progress) -> {
            double r = PaleCourt.RADIUS * (1.0 - progress);
            Vec3 c = lord.position();
            for (int i = 0; i < 32; i++) {
                double a = Math.PI * 2.0 * i / 32.0;
                lvl.sendParticles(LichLordRig.fx(LichLordRig.P_ASH), c.x + Math.cos(a) * r, c.y + 0.2, c.z + Math.sin(a) * r, 1, 0.0, 0.0, 0.0, 0.0);
            }
        };
        lord.windUp(LichLordRig.NIGHT_TELL, closing, () -> {
            lord.beginNight();
            nightLances = 2;
            for (Player p : lord.players(LichLordEntity.PRESENT)) {
                p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, LichLordEntity.NIGHT, 0, false, false));
            }
        });
        return true;
    }

    // ---- Mass Grave (the Hollow counter) ----

    /** The middle of three players standing within {@link #KNOT} blocks of one of them, or null. */
    private @Nullable Vec3 knot() {
        List<Player> here = lord.players(LichLordEntity.PRESENT);
        for (Player p : here) {
            Vec3 sum = Vec3.ZERO;
            int by = 0;
            for (Player o : here) {
                if (o.distanceToSqr(p) <= KNOT * KNOT) {
                    sum = sum.add(o.position());
                    by++;
                }
            }
            if (by >= 3) return sum.scale(1.0 / by);
        }
        return null;
    }

    /** In a Hollow world he learns from a group that fights as one knot, and says so. */
    private void watchKnots(ServerLevel level) {
        if (massGrave || !Resonance.hollow(level.getServer()) || knot() == null) return;
        if (++knots < KNOTS_TO_LEARN) return;
        massGrave = true;
        Cue.say(lord, Component.translatable("exile_frontier.boss.lich_lord.mass_grave"));
    }

    private boolean massGrave(ServerLevel level) {
        Vec3 at = knot();
        if (at == null || !lord.director().admit(null, now(), LichLordRig.MASS_GRAVE_TELL)) return false;
        lord.face(at);
        lord.act(Act.GRASP);
        BossSound.play(level, at, LichLordRig.S_GRASP, 2.5F, 0.6F);
        lord.windUp(LichLordRig.MASS_GRAVE_TELL, new GroundMark(at, MASS_RADIUS, LichLordRig.fx(LichLordRig.P_FIRE)), () -> {
            level.sendParticles(LichLordRig.fx(LichLordRig.P_ASH), at.x, at.y + 0.6, at.z, 40, MASS_RADIUS * 0.4, 0.8, MASS_RADIUS * 0.4, 0.05);
            for (Player p : lord.players(LichLordEntity.PRESENT)) {
                if (p.position().distanceToSqr(at) <= MASS_RADIUS * MASS_RADIUS) {
                    lord.strike(p, Blow.MASS_GRAVE, MASS_GRAVE, p.position().subtract(at), 0.4);
                }
            }
        });
        return true;
    }
}
