package com.cybersicilian.exile_frontier.boss.concord;

import com.cybersicilian.exile.rules.boss.ConcordRules;
import com.cybersicilian.exile_frontier.boss.FrontierBoss;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * An engine's yoke into the Concord Engine's fight (#2074; {@code docs/bosses/25-concord-engine.md} § Build plan, the
 * "coupled bosses" primitive: several boss entities that hand one fight and one bar between them). The Sapper
 * Leviathan, the Crane Foreman and the Iron Harrier each hold one. Idle ({@link Mode#NONE}) it changes nothing: every
 * question answers as the engine's own fight would. Once the Muster Yard's dais yokes the engine
 * ({@link #join}), the engine keeps its own attacks, clips, parts and lever, and asks here for what the Concord
 * decides: whether it may start a blow (one wind-up at a time across the engines), whom the worm hunts, how long a
 * knot or a floored Harrier holds, who is in the fight. It tells the Concord when its lever is pulled, and it never
 * dies of its own: its health is a share of the Concord's one bar.
 *
 * <p>Server side only; on a client every answer is the idle one.
 */
public final class Muster {
    /** How the engine stands in the Concord's fight. */
    public enum Mode {
        /** Not in a Concord's fight: its own boss. */
        NONE,
        /** Yoked into the coupled body: held at full health, each blow on it passed to the Concord's bar. */
        COUPLED,
        /** Split off in the Muster (or fighting on alone): its health is its share of the bar. */
        APART,
        /** Its share is spent: it lies in its third, out of the recouple. */
        SPENT,
        /** Kept out of the recouple by its own verb: it lies in its third. */
        OUT,
        /** The Concord has fallen: its death clip plays and it goes with it. */
        FALLING
    }

    /** Ticks an engine whose Concord is gone waits before it leaves too. */
    private static final int ORPHAN_TICKS = 200;

    private final FrontierBoss engine;
    private final ConcordRules.Engine kind;
    private @Nullable UUID concord;
    private Mode mode = Mode.NONE;
    /** Its health when it went apart: the whole of its share. */
    private float pool;
    /** Held in place by the Concord this tick's stage: on the collar, on the perch. */
    private boolean held;
    private int orphaned;
    private boolean laidDown;

    public Muster(FrontierBoss engine, ConcordRules.Engine kind) {
        this.engine = engine;
        this.kind = kind;
    }

    public ConcordRules.Engine kind() {
        return kind;
    }

    public Mode mode() {
        return mode;
    }

    /** Whether it fights in a Concord's fight at all. */
    public boolean on() {
        return mode != Mode.NONE;
    }

    public boolean coupled() {
        return mode == Mode.COUPLED;
    }

    public boolean apart() {
        return mode == Mode.APART;
    }

    /** Lying in its third: spent, kept out, or falling with the Concord. */
    public boolean down() {
        return mode == Mode.SPENT || mode == Mode.OUT || mode == Mode.FALLING;
    }

    /** The Concord it is yoked to, while that stands in this world. */
    public @Nullable ConcordEngineEntity concord() {
        if (concord == null || !(engine.level() instanceof ServerLevel level)) return null;
        return level.getEntity(concord) instanceof ConcordEngineEntity c && c.isAlive() ? c : null;
    }

    // ---- what the Concord sets ----

    /** Yokes the engine: its own bar goes, and it never despawns or resets of its own. */
    void join(ConcordEngineEntity to) {
        concord = to.getUUID();
        mode = Mode.COUPLED;
        held = true;
        laidDown = false;
        engine.barShown(false);
        engine.setPersistenceRequired();
    }

    void couple() {
        mode = Mode.COUPLED;
        laidDown = false;
        engine.setHealth(engine.getMaxHealth());
    }

    /** Split off with {@code pool} health: the whole of its share of the bar. */
    void apart(float pool) {
        mode = Mode.APART;
        held = false;
        laidDown = false;
        this.pool = Math.max(2.0F, pool);
        engine.setHealth(this.pool);
    }

    void keepOut() {
        mode = Mode.OUT;
        held = false;
    }

    void hold(boolean held) {
        this.held = held;
    }

    /** The Concord has fallen: the engine's death clip plays; the Concord removes it when its own ends. */
    void fall() {
        if (mode == Mode.NONE || mode == Mode.FALLING) return;
        mode = Mode.FALLING;
        held = false;
        engine.dropBlows();
        engine.level().broadcastEntityEvent(engine, EntityEvent.DEATH);
    }

    /** How much of its share is left, 0 to 1. */
    float left() {
        if (mode != Mode.APART) return 0.0F;
        return Math.max(0.0F, Math.min(1.0F, (engine.getHealth() - 1.0F) / (pool - 1.0F)));
    }

    // ---- what the engine asks ----

    /** Whether the Concord holds it in place: on the worm's collar, folded on its perch. */
    public boolean held() {
        return on() && held;
    }

    /** Whether its own phase changes run: on its own, or apart in the Muster. Coupled, the Concord sets its phase. */
    public boolean ownPhases() {
        return mode == Mode.NONE || mode == Mode.APART;
    }

    /** Whether it may start a blow now: always on its own; mustered, when the Concord's director lets it. */
    public boolean mayAct() {
        if (mode == Mode.NONE) return true;
        if (down()) return false;
        ConcordEngineEntity c = concord();
        return c != null && c.mayAct(engine, kind);
    }

    /** Whether its own finisher may start: not while the Concord's (Fed to the Worm) has the body. */
    public boolean finishes() {
        if (mode == Mode.NONE) return true;
        if (down()) return false;
        ConcordEngineEntity c = concord();
        return c != null && !c.feeds();
    }

    /** A blow it refuses outright: lying in its third, or one the Concord's yard refuses (a scene, from outside the rim). */
    public boolean refuses(DamageSource source) {
        if (mode == Mode.NONE || engine.level().isClientSide) return false;
        if (down()) return true;
        ConcordEngineEntity c = concord();
        return c == null || !c.takesBlows(source);
    }

    /**
     * Its death, held: mustered, it never dies of its own. Coupled it is put back on its feet (the blow goes to the
     * Concord's bar); apart, its share is spent and it lies in its third. True when the death was held.
     */
    public boolean holdsDeath() {
        if (mode == Mode.NONE) return false;
        engine.setHealth(1.0F);
        if (mode == Mode.APART) {
            mode = Mode.SPENT;
            held = false;
            ConcordEngineEntity c = concord();
            if (c != null) c.spentNow(kind);
        }
        return true;
    }

    /** Its lever was pulled at {@code at} (a stall, a knot, an overreach): the Concord springs that coupling. */
    public void lever(ConcordRules.Lever lever, Vec3 at) {
        ConcordEngineEntity c = mode == Mode.COUPLED ? concord() : null;
        if (c != null) c.pulled(lever, at);
    }

    /** Whom the worm's lunge goes for: its own target, or the lamp's mark while the perch holds. */
    public @Nullable LivingEntity quarry(@Nullable LivingEntity own) {
        ConcordEngineEntity c = mode == Mode.COUPLED ? concord() : null;
        return c != null ? c.quarry(own) : own;
    }

    /** Whether the Harrier sees for the worm now: bait does not draw it. */
    public boolean seen() {
        ConcordEngineEntity c = mode == Mode.COUPLED ? concord() : null;
        return c != null && c.sees();
    }

    /** Players in the fight: the Muster Yard's. */
    public List<Player> players() {
        ConcordEngineEntity c = concord();
        return c != null ? c.players() : List.of();
    }

    /** Ticks its own sprung state lasts (a knot, a floored Harrier): {@code own}, or as long as a coupling stays sprung. */
    public int sprungTicks(int own) {
        return mode == Mode.COUPLED ? ConcordRules.SPRUNG_TICKS : own;
    }

    /**
     * Server, at the top of the engine's own step. True when it does nothing this tick: lying in its third (its blows
     * called off once, steam off its couplings), or left behind by a Concord that is gone (it leaves too).
     */
    public boolean idles(ServerLevel level) {
        if (mode == Mode.NONE) return false;
        if (concord() == null && mode != Mode.FALLING) {
            if (++orphaned >= ORPHAN_TICKS) engine.discard();
            return true;
        }
        orphaned = 0;
        if (!down()) return false;
        if (!laidDown) {
            laidDown = true;
            engine.dropBlows();
            engine.getNavigation().stop();
        }
        if (mode != Mode.FALLING && engine.tickCount % 10 == 0) {
            Vec3 at = engine.getBoundingBox().getCenter();
            level.sendParticles(ConcordRig.fx(ConcordRig.P_PALL), at.x, at.y, at.z, 2, engine.getBbWidth() / 4.0,
                    engine.getBbHeight() / 4.0, engine.getBbWidth() / 4.0, 0.01);
        }
        return true;
    }

    public void save(CompoundTag tag) {
        if (mode == Mode.NONE || concord == null) return;
        CompoundTag t = new CompoundTag();
        t.putUUID("Concord", concord);
        t.putString("Mode", mode.name());
        t.putFloat("Pool", pool);
        t.putBoolean("Held", held);
        tag.put("Muster", t);
    }

    public void load(CompoundTag tag) {
        if (!tag.contains("Muster")) return;
        CompoundTag t = tag.getCompound("Muster");
        concord = t.getUUID("Concord");
        try {
            mode = Mode.valueOf(t.getString("Mode"));
        } catch (IllegalArgumentException unknown) {
            mode = Mode.COUPLED;
        }
        pool = t.getFloat("Pool");
        held = t.getBoolean("Held");
        engine.barShown(false);
    }
}
