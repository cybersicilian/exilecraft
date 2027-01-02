package com.cybersicilian.exile_core.power.beam.optics;

import com.cybersicilian.exile.rules.power.OpticalPulse;
import com.cybersicilian.exile_core.power.thaumic.LensSpell;
import com.cybersicilian.exile_core.power.beam.BeamWork;
import com.cybersicilian.exile_core.spellcraft.deck.Origin;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Finish the tick's paid inputs together. A pulse can visit any given device at most once. */
final class BeamRouter {
    private static final Map<ServerLevel, BeamRouter> PENDING = new IdentityHashMap<>();
    private static final int MAX_DEVICES = 32;
    private final ServerLevel level;
    private final ArrayDeque<Arrival> inputs = new ArrayDeque<>();
    private final Map<OpticEntity, List<Arrival>> joins = new LinkedHashMap<>();
    private final Set<OpticEntity> emitted = new HashSet<>();
    private final Map<OpticEntity, Integer> unused = new HashMap<>();
    private final long time;

    private BeamRouter(ServerLevel level) {
        this.level = level;
        time = level.getGameTime();
    }

    record Route(BlockPos source, String identity) {
        static Route start(BlockPos source, BlockPos target, Direction entry) {
            return new Route(source, RouteIdentity.start(source.asLong())).through(target, entry);
        }

        static Route combine(BlockPos source, List<Arrival> shots, BlockPos pos, Direction outlet) {
            var parts = shots.stream().map(shot -> shot.ray.route.identity).toList();
            return new Route(source, RouteIdentity.combine(parts)).through(pos, outlet);
        }
        Route through(BlockPos pos, Direction face) {
            return new Route(source, RouteIdentity.through(identity, pos.asLong(), face.get3DDataValue()));
        }
    }
    private record Arrival(BlockPos target, Direction entry, Ray ray) {}
    private record Pattern(OpticEntity lens, LensSpell spell, Direction exit) {}
    private record Ray(long power, long original, Route route, int range, int hops, Pattern pattern,
                       Map<OpticEntity, Integer> funds, Set<BlockPos> seen) {
        Ray branch(BlockPos pos, Direction exit, int index, int count) {
            Map<OpticEntity, Integer> split = new HashMap<>();
            funds.forEach((injector, amount) -> split.put(injector, (int)OpticalPulse.share(amount, index, count)));
            return new Ray(OpticalPulse.share(power, index, count), original, route.through(pos, exit),
                    range, hops, pattern, split, seen);
        }
    }

    static void enqueue(ServerLevel level, BlockPos target, Direction entry, long power, BlockPos source, int range, int hops) {
        var route = Route.start(source, target, entry);
        var ray = new Ray(power, power, route, range, hops, null, Map.of(), Set.of());
        PENDING.computeIfAbsent(level, BeamRouter::new).inputs.add(new Arrival(target, entry, ray));
    }

    static void finish(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var router = PENDING.remove(level);
        if (router != null) router.flush();
    }

    static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) PENDING.remove(level);
    }

    private void flush() {
        try {
            while (!inputs.isEmpty() || !joins.isEmpty()) {
                while (!inputs.isEmpty()) receive(inputs.remove());
                var batch = new LinkedHashMap<>(joins);
                joins.clear();
                batch.forEach(this::combine);
            }
        } finally {
            unused.forEach((injector, units) -> { if (units > 0) injector.add(units); });
        }
    }

    private void receive(Arrival shot) {
        var pos = shot.target;
        var ray = shot.ray;
        if (ray.power <= 0 || ray.seen.size() >= MAX_DEVICES || ray.seen.contains(pos)
                || !level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof OpticEntity device)) return;
        if (!device.receive(time)) return;
        var path = new HashSet<>(ray.seen);
        path.add(pos);
        var funds = new HashMap<>(ray.funds);
        var pattern = ray.pattern;
        switch (device.kind) {
            case INJECTOR -> {
                if (!unused.containsKey(device)) {
                    int amount = device.reserve();
                    unused.put(device, amount);
                    funds.put(device, amount);
                }
            }
            case LENS -> {
                LensSpell spell = device.spell(shot.entry);
                if (device.inscribed(shot.entry)) pattern = spell == null ? null : new Pattern(device, spell, shot.entry.getOpposite());
            }
            case COMBINER -> {
                if (shot.entry == device.outlet || emitted.contains(device)) return;
                joins.computeIfAbsent(device, k -> new ArrayList<>()).add(shot);
                return;
            }
            default -> {}
        }
        var next = new Ray(ray.power, ray.original, ray.route, ray.range, ray.hops, pattern, funds, path);
        var exits = device.kind == Optics.Kind.REFRACTOR ? device.exits(shot.entry) : List.of(shot.entry.getOpposite());
        for (int i = 0; i < exits.size(); i++)
            forward(pos, exits.get(i), next.branch(pos, exits.get(i), i, exits.size()));
    }

    private void combine(OpticEntity device, List<Arrival> shots) {
        if (device.isRemoved() || !emitted.add(device)) return;
        var pos = device.getBlockPos();
        var seen = new HashSet<BlockPos>();
        seen.add(pos);
        var funds = new HashMap<OpticEntity, Integer>();
        Pattern pattern = null;
        long power = 0, original = 0;
        int range = Integer.MAX_VALUE, hops = Integer.MAX_VALUE;
        BlockPos source = null;
        for (var shot : shots) {
            var ray = shot.ray;
            seen.addAll(ray.seen);
            ray.funds.forEach((injector, units) -> funds.merge(injector, units, Integer::sum));
            power = Math.addExact(power, ray.power);
            original = Math.max(original, ray.original);
            range = Math.min(range, ray.range);
            hops = Math.min(hops, ray.hops);
            if (shot.entry == device.priority) pattern = ray.pattern;
            if (shots.size() == 1) source = ray.route.source;
        }
        var route = Route.combine(source, shots, pos, device.outlet);
        forward(pos, device.outlet, new Ray(power, original, route, range, hops, pattern, funds, seen));
    }

    private void forward(BlockPos from, Direction face, Ray ray) {
        if (ray.power <= 0) return;
        var points = new ArrayList<Vec3>();
        BlockPos target = BeamRelay.trace(level, from, face, ray.range, ray.hops, points);
        boolean relay = target != null && level.getBlockEntity(target) instanceof OpticEntity;
        var hit = illuminate(points, target, relay, ray);
        if (ray.pattern != null && !ray.funds.isEmpty())
            cast(ray, from, face, hit, relay);
        if (BeamWork.work(level, points, ray.power) > 0 || target == null) return;
        if (relay) {
            Vec3 toward = points.get(points.size() - 2).subtract(target.getCenter());
            inputs.add(new Arrival(target, Direction.getNearest(toward), ray));
        } else {
            BeamRelay.power(level, target, ray.power, ray.route.source);
        }
    }

    /** Find the first actual crossing along the bent path, independent of entity iteration order. */
    private HitResult illuminate(List<Vec3> points, BlockPos target, boolean relay, Ray ray) {
        HitResult hit = null;
        boolean burn = time % 10 == 0;
        boolean draw = time % 4 == 0;
        boolean seek = ray.pattern != null && !ray.funds.isEmpty()
                && ray.pattern.spell.delivery() != LensSpell.Delivery.END;
        for (int i = 1; i < points.size(); i++) {
            Vec3 a = points.get(i - 1), b = points.get(i);
            if (draw) {
                int steps = Math.min(64, (int)Math.ceil(a.distanceTo(b) * 2));
                for (int j = 1; j <= steps; j++) {
                    Vec3 point = a.lerp(b, (double)j / steps);
                    var particle = ray.pattern == null ? ParticleTypes.END_ROD : ParticleTypes.ENCHANT;
                    level.sendParticles(particle, point.x, point.y, point.z, 1, 0, 0, 0, 0);
                }
            }
            if (!burn && (!seek || hit != null)) continue;
            boolean find = seek && hit == null;
            double nearest = Double.POSITIVE_INFINITY;
            for (var entity : level.getEntitiesOfClass(LivingEntity.class, new AABB(a, b).inflate(.5), LivingEntity::isAlive)) {
                var crossing = entity.getBoundingBox().inflate(.1).clip(a, b);
                if (crossing.isEmpty()) continue;
                if (find) {
                    double distance = a.distanceToSqr(crossing.get());
                    if (distance < nearest) {
                        nearest = distance;
                        hit = new EntityHitResult(entity, crossing.get());
                    }
                }
                if (burn) entity.hurt(level.damageSources().lightningBolt(), BeamRelay.damage * ray.power / ray.original);
            }
        }
        if (hit != null || target == null || relay) return hit;
        Vec3 toward = points.get(points.size() - 2).subtract(target.getCenter());
        Direction entry = Direction.getNearest(toward);
        return new BlockHitResult(target.getCenter().add(Vec3.atLowerCornerOf(entry.getNormal()).scale(.5)), entry, target, false);
    }

    private void cast(Ray ray, BlockPos from, Direction face, HitResult hit, boolean relay) {
        var pattern = ray.pattern;
        if (pattern.lens.isRemoved()) return;
        boolean valid = switch (pattern.spell.delivery()) {
            // A later engraving can still replace this projectile until the route ends.
            case PROJECTILE -> !relay;
            case HIT -> hit != null;
            case SELF -> hit instanceof EntityHitResult;
            case END -> !relay && hit instanceof BlockHitResult;
        };
        if (!valid) return;
        var charge = pattern.lens.charge(ray.route, pattern.exit.getOpposite(), time);
        if (charge == null || charge.ready > time) return;
        int cost = pattern.spell.cost();
        if (cost <= 0) return;
        for (var feed : ray.funds.entrySet()) {
            int take = ChargeDebit.take(cost, charge.units, feed.getValue(), unused.getOrDefault(feed.getKey(), 0));
            charge.units += take;
            if (take > 0) pattern.lens.setChanged();
            unused.merge(feed.getKey(), -take, Integer::sum);
        }
        if (charge.units < cost) return;
        Vec3 direction = Vec3.atLowerCornerOf(face.getNormal());
        Vec3 origin = from.getCenter().add(direction.scale(.51));
        if (pattern.spell.delivery() == LensSpell.Delivery.PROJECTILE) {
            direction = Vec3.atLowerCornerOf(pattern.exit.getNormal());
            origin = pattern.lens.getBlockPos().getCenter().add(direction.scale(.51));
        } else if (pattern.spell.delivery() == LensSpell.Delivery.END) {
            origin = hit.getLocation().subtract(direction.scale(.1));
        }
        if (pattern.spell.resolve(level, Origin.at(origin, direction, Optional.ofNullable(hit)))) {
            charge.units -= cost;
            charge.ready = time + Math.max(1, pattern.spell.cooldown());
            pattern.lens.setChanged();
        }
    }
}
