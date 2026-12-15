package com.cybersicilian.exile_frontier.boss.concord;

import com.cybersicilian.exile.rules.boss.ConcordRules;
import com.cybersicilian.exile.rules.boss.ConcordRules.Engine;
import com.cybersicilian.exile_frontier.boss.FrontierBoss;
import com.cybersicilian.exile_frontier.boss.concord.ConcordYard.Third;
import com.cybersicilian.exile_frontier.boss.foreman.CraneForemanEntity;
import com.cybersicilian.exile_frontier.boss.foreman.ForemanRegistry;
import com.cybersicilian.exile_frontier.boss.harrier.HarrierRegistry;
import com.cybersicilian.exile_frontier.boss.harrier.IronHarrierEntity;
import com.cybersicilian.exile_frontier.boss.leviathan.LeviathanRegistry;
import com.cybersicilian.exile_frontier.boss.leviathan.SapperLeviathanEntity;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Concord's conductor across its four entities (docs/bosses/25-concord-engine.md § Attacks and the phases,
 * § Build plan; #2074): it calls the three engines out of their bays, keeps one wind-up at a time between them with
 * {@link ConcordRules#TELL_GAP} ticks between tells, hands the bar to the engines at the Split in equal shares, and
 * at the recouple decides who reached the cradle ({@link ConcordRules#reaches}) and who was kept out by its own verb.
 *
 * <p>The engines are the Sapper Leviathan, the Crane Foreman and the Iron Harrier themselves, yoked
 * ({@link Muster}): the same three entities through the couple, the Split and the recouple, so a boom struck off or
 * a wing torn stays so. Nothing is despawned and made again.
 */
final class MusterDirector {
    /** Where the worm lies coiled from its anchor (the Leviathan's own rest), and each engine's march in the couple. */
    static final double WORM_REST = 10.0;
    /** The recouple's last steps into the cradle, once the horn has ended. */
    static final int MARCH_IN = 40;

    private final ConcordEngineEntity concord;
    private final Map<Engine, UUID> ids = new EnumMap<>(Engine.class);
    private final Map<Engine, Vec3> from = new EnumMap<>(Engine.class);
    /** Each engine's share of the bar while it is apart. */
    private final Map<Engine, Float> shares = new EnumMap<>(Engine.class);
    /** Ticks since any engine was winding a blow. */
    private int quiet = ConcordRules.TELL_GAP;

    MusterDirector(ConcordEngineEntity concord) {
        this.concord = concord;
    }

    // ---- the four entities ----

    boolean called() {
        return !ids.isEmpty();
    }

    @Nullable FrontierBoss engine(Engine kind) {
        UUID id = ids.get(kind);
        if (id == null || !(concord.level() instanceof ServerLevel level)) return null;
        return level.getEntity(id) instanceof FrontierBoss boss && !boss.isRemoved() ? boss : null;
    }

    @Nullable SapperLeviathanEntity worm() {
        return engine(Engine.LEVIATHAN) instanceof SapperLeviathanEntity w ? w : null;
    }

    @Nullable CraneForemanEntity crane() {
        return engine(Engine.FOREMAN) instanceof CraneForemanEntity c ? c : null;
    }

    @Nullable IronHarrierEntity harrier() {
        return engine(Engine.HARRIER) instanceof IronHarrierEntity h ? h : null;
    }

    /** An engine's yoke, or null for anything that is not one of the three. */
    static @Nullable Muster musterOf(@Nullable FrontierBoss engine) {
        if (engine instanceof SapperLeviathanEntity w) return w.muster();
        if (engine instanceof CraneForemanEntity c) return c.muster();
        if (engine instanceof IronHarrierEntity h) return h.muster();
        return null;
    }

    @Nullable Muster muster(Engine kind) {
        return musterOf(engine(kind));
    }

    /** The engine's own third of the yard. */
    static Third third(Engine kind) {
        return kind == Engine.LEVIATHAN ? Third.SPOIL : kind == Engine.FOREMAN ? Third.WORK : Third.FLIGHT;
    }

    /** The engines still on their feet: neither spent nor kept out. */
    Set<Engine> standing() {
        Set<Engine> out = EnumSet.noneOf(Engine.class);
        for (Engine kind : Engine.values()) {
            Muster m = muster(kind);
            if (m != null && !m.down()) out.add(kind);
        }
        return out;
    }

    // ---- the call ----

    /** The yard's three bays open: each engine wakes in its own, yoked, facing the cradle. */
    void call(ServerLevel level, ConcordYard yard) {
        for (Engine kind : Engine.values()) {
            FrontierBoss engine = switch (kind) {
                case LEVIATHAN -> LeviathanRegistry.SAPPER_LEVIATHAN.get().create(level);
                case FOREMAN -> ForemanRegistry.CRANE_FOREMAN.get().create(level);
                case HARRIER -> HarrierRegistry.IRON_HARRIER.get().create(level);
            };
            if (engine == null) continue;
            Vec3 bay = yard.bay(third(kind)).add(0.0, kind == Engine.HARRIER ? 4.0 : 0.0, 0.0);
            float yaw = (float) (Mth.atan2(yard.middle().z - bay.z, yard.middle().x - bay.x) * Mth.RAD_TO_DEG) - 90.0F;
            engine.moveTo(bay.x, bay.y, bay.z, yaw, 0.0F);
            Muster m = musterOf(engine);
            if (m != null) m.join(concord);
            if (engine instanceof CraneForemanEntity crane) crane.setCentre(yard.middle());
            if (engine instanceof IronHarrierEntity harrier) harrier.musterDeck(yard.middle());
            level.addFreshEntity(engine);
            ids.put(kind, engine.getUUID());
            if (engine instanceof SapperLeviathanEntity w) w.musterWake();
            else if (engine instanceof CraneForemanEntity c) c.musterWake();
            else if (engine instanceof IronHarrierEntity h) h.musterWake();
        }
    }

    // ---- one wind-up at a time ----

    void tick() {
        boolean winding = false;
        for (Engine kind : Engine.values()) {
            FrontierBoss e = engine(kind);
            Muster m = musterOf(e);
            if (e != null && m != null && !m.down() && e.windingUp()) winding = true;
        }
        quiet = winding ? 0 : quiet + 1;
    }

    /** Whether no engine winds a blow now. */
    boolean quiet() {
        return quiet > 0;
    }

    /**
     * Whether {@code who} may start a blow: no other engine is winding one, and {@code gap} ticks have passed since the
     * last tell ended. An engine that is itself mid-move (its own chains of wind-ups) is not held by its own.
     */
    boolean mayStart(FrontierBoss who, int gap) {
        if (who.windingUp()) return true;
        return quiet >= gap;
    }

    // ---- the march into the cradle ----

    /** Notes where each of {@code body} stands, for {@link #march} to carry it from. */
    void marchFrom(Set<Engine> body) {
        from.clear();
        for (Engine kind : body) {
            FrontierBoss e = engine(kind);
            if (e != null) from.put(kind, e.position());
        }
    }

    /**
     * Carries each of {@code body} {@code t} (0 to 1) of the way from where it stood to its place in the coupled body:
     * the worm to its coil beside the cradle, the crane to the worm's collar, the Harrier in one turn round the mast
     * to its perch.
     */
    void march(ConcordYard yard, Set<Engine> body, double t) {
        double u = Mth.clamp(t, 0.0, 1.0);
        double eased = u * u * (3.0 - 2.0 * u);
        Vec3 coil = yard.middle().add(yard.aheadWay().scale(WORM_REST));
        for (Engine kind : body) {
            FrontierBoss e = engine(kind);
            Vec3 start = from.get(kind);
            if (e == null || start == null) continue;
            Vec3 to = switch (kind) {
                case LEVIATHAN -> coil;
                case FOREMAN -> concord.seat(body, coil);
                case HARRIER -> concord.perch(concord.seat(body, coil));
            };
            Vec3 at = start.lerp(to, eased);
            if (kind == Engine.HARRIER) { // it circles once and settles
                double a = eased * Math.PI * 2.0, r = 6.0 * Math.sin(eased * Math.PI);
                at = at.add(Math.cos(a) * r, 2.0 * Math.sin(eased * Math.PI), Math.sin(a) * r);
            }
            e.setPos(at.x, at.y, at.z);
            e.setDeltaMovement(Vec3.ZERO);
        }
    }

    // ---- the Split ----

    /**
     * The couplings left throw open: what is left of the bar is handed to {@code body} in equal shares, and each goes
     * to its own ground with its own phase-two kit (its own health set at the top of that phase, so its own set piece
     * opens it).
     */
    void split(ServerLevel level, ConcordYard yard, Set<Engine> body, double barLeft) {
        shares.clear();
        float share = (float) ConcordRules.share(barLeft, body.size());
        for (Engine kind : body) {
            FrontierBoss e = engine(kind);
            Muster m = musterOf(e);
            if (e == null || m == null) continue;
            shares.put(kind, share);
            m.apart(e.getMaxHealth() * ConcordEngineEntity.SPLIT_POOL);
            if (e instanceof SapperLeviathanEntity worm) worm.musterRein(1.0);
            if (e instanceof CraneForemanEntity crane) {
                Vec3 down = concord.thrownTo(yard, e.position());
                crane.musterRide(down, crane.getYRot());
                crane.setCentre(yard.ground(Third.WORK));
            }
        }
    }

    /** What is left of the bar while the engines are apart: each one's share by how much of its pool it still has. */
    float barApart() {
        float sum = 0.0F;
        for (Map.Entry<Engine, Float> e : shares.entrySet()) {
            Muster m = muster(e.getKey());
            if (m != null && m.apart()) sum += e.getValue() * m.left();
        }
        return sum;
    }

    /** Apart, each engine hunts on its own ground: the nearest player in its third, or the nearest at all. */
    void steer(ConcordYard yard) {
        for (Engine kind : shares.keySet()) {
            FrontierBoss e = engine(kind);
            Muster m = musterOf(e);
            if (e == null || m == null || !m.apart()) continue;
            Player best = null;
            boolean bestHome = false;
            for (Player p : concord.players()) {
                boolean home = yard.third(p.position()) == third(kind);
                if (best == null || home && !bestHome || home == bestHome && p.distanceToSqr(e) < best.distanceToSqr(e)) {
                    best = p;
                    bestHome = home;
                }
            }
            if (best != null) e.setTarget(best);
        }
    }

    // ---- the recouple ----

    /**
     * The horn has ended: who reached the cradle. An engine whose share is spent is out; so is a Harrier floored by a
     * stall, a Foreman with two booms knotted and a Leviathan caught at full stretch, each kept out by its own verb
     * and left lying in its third. With all three kept out, the one with the most of its share left gets back up and
     * fights on alone. Returns the engines that go on.
     */
    Set<Engine> reached() {
        Set<Engine> gone = EnumSet.noneOf(Engine.class);
        for (Engine kind : Engine.values()) {
            Muster m = muster(kind);
            if (m == null || m.down()) gone.add(kind);
        }
        IronHarrierEntity harrier = harrier();
        CraneForemanEntity crane = crane();
        SapperLeviathanEntity worm = worm();
        Set<Engine> in = ConcordRules.reaches(gone, harrier != null && harrier.grounded(),
                crane != null && crane.knotted() != 0, worm != null && worm.stretched());
        Set<Engine> kept = EnumSet.allOf(Engine.class);
        kept.removeAll(gone);
        kept.removeAll(in);
        if (in.isEmpty() && !kept.isEmpty()) {
            Engine last = null;
            float most = -1.0F;
            for (Engine kind : kept) {
                Muster m = muster(kind);
                float left = m != null ? m.left() * shares.getOrDefault(kind, 0.0F) : 0.0F;
                if (left > most) {
                    most = left;
                    last = kind;
                }
            }
            kept.remove(last);
            in = EnumSet.of(last);
        }
        for (Engine kind : kept) {
            Muster m = muster(kind);
            if (m != null) m.keepOut();
        }
        return in;
    }

    /** The engines in {@code alone} fight on apart with what is left of the bar between them, from the health they have. */
    void alone(Set<Engine> alone, double barLeft) {
        shares.clear();
        float share = (float) ConcordRules.share(barLeft, alone.size());
        for (Engine kind : alone) {
            FrontierBoss e = engine(kind);
            Muster m = musterOf(e);
            if (e == null || m == null) continue;
            shares.put(kind, share);
            m.apart(e.getHealth());
        }
    }

    void save(CompoundTag tag) {
        CompoundTag t = new CompoundTag();
        for (Engine kind : Engine.values()) {
            if (ids.containsKey(kind)) t.putUUID(kind.name(), ids.get(kind));
            if (shares.containsKey(kind)) t.putFloat(kind.name() + "Share", shares.get(kind));
        }
        tag.put("Muster", t);
    }

    void load(CompoundTag tag) {
        CompoundTag t = tag.getCompound("Muster");
        for (Engine kind : Engine.values()) {
            if (t.hasUUID(kind.name())) ids.put(kind, t.getUUID(kind.name()));
            if (t.contains(kind.name() + "Share")) shares.put(kind, t.getFloat(kind.name() + "Share"));
        }
    }
}
