package com.cybersicilian.exile_core.spellcraft.deck;

import com.cybersicilian.exile.rules.spellcraft.Shot;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Trigger, Timer and Expiry in the world (docs/progression/spellcraft.md, Cards and decks): the second shot of a
 * {@link Shot.Follow} waits on the first's spell. When the first spawned a projectile it is followed: Trigger goes off
 * where it hits (NeoForge's impact event, or a mod's own through {@link #impact}), Timer where it is after a beat,
 * Expiry where it ends. A spell with no projectile "reaches" what the caster's line of sight strikes. Any mod's
 * projectile works, so Iron's named spells can carry follow-ups as well as Ars sentences.
 */
public final class Follows {
    private Follows() {}

    /** Ticks in a Timer's beat. */
    public static final int BEAT = 10;
    /** How far a spell with no projectile reaches, in blocks. */
    static final double REACH = 32;
    /** How long a carrier is followed before it's let go, in ticks. */
    private static final int LIFE = 200;

    private static final class Pending {
        final DeckRuntime.Cast cast;
        final Projectile carrier;
        final Shot.When when;
        final Shot then;
        final float strength;
        Origin last;
        int ticks;

        Pending(DeckRuntime.Cast cast, Projectile carrier, Shot.When when, Shot then, Origin last, float strength, int ticks) {
            this.cast = cast;
            this.carrier = carrier;
            this.when = when;
            this.then = then;
            this.last = last;
            this.strength = strength;
            this.ticks = ticks;
        }
    }

    private static final List<Pending> PENDING = new ArrayList<>();

    static void init() {
        NeoForge.EVENT_BUS.addListener((ProjectileImpactEvent e) -> impact(e.getProjectile(), e.getRayTraceResult()));
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> tick());
    }

    /** Waits for {@code carrier} (null: a spell with no projectile, cast from {@code from}) to set {@code then} off. */
    static void track(DeckRuntime.Cast cast, Projectile carrier, Shot.When when, Shot then, Origin from, float strength) {
        if (carrier != null) {
            Origin at = Origin.at(carrier.position(), carrier.getDeltaMovement(), Optional.empty());
            PENDING.add(new Pending(cast, carrier, when, then, at, strength, when == Shot.When.AFTER_BEAT ? BEAT : LIFE));
            return;
        }
        Origin reached = reach(cast.caster().serverLevel(), cast, from);
        if (when == Shot.When.ON_HIT && reached.hit().isEmpty()) return;
        PENDING.add(new Pending(cast, null, when, then, reached, strength, when == Shot.When.AFTER_BEAT ? BEAT : 1));
    }

    /** A projectile struck {@code hit}: a Trigger riding on it goes off there. */
    public static void impact(Projectile pr, HitResult hit) {
        if (hit.getType() == HitResult.Type.MISS) return;
        for (Pending p : List.copyOf(PENDING)) {
            if (p.carrier != pr || p.when != Shot.When.ON_HIT) continue;
            PENDING.remove(p);
            Vec3 dir = pr.getDeltaMovement();
            Vec3 at = hit instanceof BlockHitResult ? hit.getLocation().subtract(dir.normalize().scale(0.3)) : hit.getLocation();
            go(p, Origin.at(at, dir, Optional.of(hit)));
        }
    }

    private static void tick() {
        if (PENDING.isEmpty()) return;
        for (Pending p : List.copyOf(PENDING)) {
            if (p.cast.caster().isRemoved()) {
                PENDING.remove(p);
                continue;
            }
            if (p.carrier == null) {
                if (--p.ticks <= 0) {
                    PENDING.remove(p);
                    go(p, p.last);
                }
                continue;
            }
            if (p.carrier.isRemoved()) {
                PENDING.remove(p);
                if (p.when != Shot.When.ON_HIT) go(p, p.last);
                continue;
            }
            p.last = Origin.at(p.carrier.position(), p.carrier.getDeltaMovement(), Optional.empty());
            if (--p.ticks > 0) continue;
            PENDING.remove(p);
            if (p.when != Shot.When.ON_HIT) go(p, p.last);
        }
    }

    private static void go(Pending p, Origin at) {
        DeckRuntime.walk(p.cast, p.then, at, p.strength);
    }

    /** What the caster's line from {@code from} strikes within {@link #REACH}: an entity, a block, or the end of it. */
    static Origin reach(ServerLevel level, DeckRuntime.Cast cast, Origin from) {
        return reach(level, cast.caster(), from, ClipContext.Fluid.NONE);
    }

    /** The same line, stopping at liquids too when {@code fluid} says so (a logic card's check can read them). */
    static Origin reach(ServerLevel level, net.minecraft.server.level.ServerPlayer caster, Origin from,
                        ClipContext.Fluid fluid) {
        Vec3 start = from.pos(), end = start.add(from.dir().scale(REACH));
        BlockHitResult block = level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, fluid, caster));
        Vec3 stop = block.getType() == HitResult.Type.MISS ? end : block.getLocation();
        EntityHitResult entity = ProjectileUtil.getEntityHitResult(level, caster, start, stop,
                new AABB(start, stop).inflate(1), e -> e.isPickable() && e != caster);
        if (entity != null) return Origin.at(entity.getLocation(), from.dir(), Optional.of(entity));
        if (block.getType() == HitResult.Type.MISS) return Origin.at(end, from.dir(), Optional.empty());
        return Origin.at(block.getLocation().subtract(from.dir().scale(0.3)), from.dir(), Optional.of(block));
    }
}
