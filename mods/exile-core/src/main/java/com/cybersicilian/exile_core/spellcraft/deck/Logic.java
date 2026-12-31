package com.cybersicilian.exile_core.spellcraft.deck;

import com.cybersicilian.exile.rules.spellcraft.LogicCard;
import com.cybersicilian.exile.rules.spellcraft.Shot;
import com.cybersicilian.exile.rules.spellcraft.Subject;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.event.NicheMods;
import com.cybersicilian.exile_core.spellcraft.Stains;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Logic cards in the world (docs/progression/spellcraft.md, § 2a; #1477): Branch, Seek and Repeat. Each reads a
 * {@link Subject} built here from what a spell reached (a Trigger's hit, an Expiry's end) or, cast from the caster,
 * from what they look at within {@link Follows#REACH}. Only the cards that play are fired, so only they cost
 * Resonance; found cards' charges are spent once per cast, as for every deck. A deck that decides trains Programming,
 * once per caster per Minecraft day.
 */
final class Logic {
    private Logic() {}

    /** How far Seek looks for its mark, in blocks. */
    static final int SEEK_RANGE = 16;
    private static final ResourceLocation PROGRAM = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "logic_card");

    /** A Repeat still playing: what it reads each beat and how many plays it has left. */
    private static final class Running {
        final DeckRuntime.Cast cast;
        final Shot.Repeat repeat;
        final float strength;
        final Entity mark;
        final Origin origin;
        int left;
        int ticks = Follows.BEAT;

        Running(DeckRuntime.Cast cast, Shot.Repeat repeat, Origin origin, Entity mark, float strength) {
            this.cast = cast;
            this.repeat = repeat;
            this.origin = origin;
            this.mark = mark;
            this.strength = strength;
            this.left = repeat.card().count() - 1;
        }
    }

    private static final List<Running> RUNNING = new ArrayList<>();
    private static final Map<UUID, Long> PAID = new HashMap<>();

    static void init() {
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> tick());
    }

    // ------------------------------------------------------------------ the three cards

    static List<Projectile> branch(DeckRuntime.Cast c, Shot.Branch b, Origin from, float strength) {
        decided(c.caster());
        if (b.card().passes(subject(c.caster(), from))) return DeckRuntime.walk(c, b.then(), from, strength);
        return b.otherwise().map(o -> DeckRuntime.walk(c, o, from, strength)).orElse(List.of());
    }

    static List<Projectile> seek(DeckRuntime.Cast c, Shot.Seek s, Origin from, float strength) {
        return mark(c.caster(), s.card(), from).map(o -> DeckRuntime.walk(c, s.then(), o, strength)).orElse(List.of());
    }

    static List<Projectile> repeat(DeckRuntime.Cast c, Shot.Repeat r, Origin from, float strength) {
        int fired = c.cards().fired(), fizzles = c.cards().fizzles();
        List<Projectile> out = DeckRuntime.walk(c, r.shot(), from, strength);
        if (c.cards().fired() == fired || c.cards().fizzles() != fizzles) return out;
        Entity mark = from.hit().filter(h -> h instanceof EntityHitResult).map(h -> ((EntityHitResult) h).getEntity())
                .orElse(null);
        RUNNING.add(new Running(c, r, from, mark, strength));
        return out;
    }

    private static void tick() {
        if (RUNNING.isEmpty()) return;
        for (Running r : List.copyOf(RUNNING)) {
            ServerPlayer p = r.cast.caster();
            if (p.isRemoved() || r.mark != null && r.mark.isRemoved()) {
                RUNNING.remove(r);
                continue;
            }
            if (--r.ticks > 0) continue;
            Origin at = r.origin.atCaster() ? Origin.caster(p)
                    : r.mark != null ? Origin.at(r.mark.getBoundingBox().getCenter(), r.origin.dir(),
                            Optional.of(new EntityHitResult(r.mark))) : r.origin;
            if (!r.repeat.card().passes(subject(p, at))) {
                RUNNING.remove(r);
                continue;
            }
            int fired = r.cast.cards().fired(), fizzles = r.cast.cards().fizzles();
            DeckRuntime.walk(r.cast, r.repeat.shot(), at, r.strength);
            decided(p);
            r.ticks = Follows.BEAT;
            if (--r.left <= 0 || r.cast.cards().fired() == fired || r.cast.cards().fizzles() != fizzles) {
                RUNNING.remove(r);
            }
        }
    }

    /** A deck took a branch or a repeat: Programming, once per caster per Minecraft day. */
    private static void decided(ServerPlayer p) {
        long day = p.serverLevel().getDayTime() / 24000L;
        Long last = PAID.put(p.getUUID(), day);
        if (last == null || last != day) NicheActs.credit(p, NicheMods.PROGRAM, PROGRAM, 0);
    }

    // ------------------------------------------------------------------ reading the world

    /** What a check reads at {@code from}: the struck creature or block, or what the caster looks at. */
    static Subject subject(ServerPlayer caster, Origin from) {
        Optional<HitResult> hit = from.atCaster()
                ? Follows.sight(caster, from).hit()
                : from.hit();
        if (hit.isEmpty()) return Subject.NOTHING;
        return switch (hit.get()) {
            case EntityHitResult e -> read(caster, e.getEntity());
            case BlockHitResult b -> read(caster.serverLevel(), b.getBlockPos());
            default -> Subject.NOTHING;
        };
    }

    static Subject read(ServerPlayer caster, Entity e) {
        if (!(e instanceof LivingEntity l) || !l.isAlive()) return Subject.NOTHING;
        boolean ally = l == caster || l.isAlliedTo(caster)
                || l instanceof OwnableEntity o && caster.getUUID().equals(o.getOwnerUUID());
        boolean foe = !ally && (l instanceof Enemy || l instanceof Mob m && m.getTarget() == caster
                || l instanceof Player && caster.getLastHurtByMob() == l);
        return Subject.of(new Subject.Creature(foe, ally, l instanceof Player,
                l.getType().is(EntityTypeTags.UNDEAD), l.getType().is(EntityTypeTags.ARTHROPOD),
                l.getHealth() / Math.max(1f, l.getMaxHealth()), Stains.on(l), l instanceof Animal));
    }

    static Subject read(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) return Subject.NOTHING;
        BlockState s = level.getBlockState(pos);
        if (s.isAir()) return Subject.NOTHING;
        Set<Subject.Ground> g = EnumSet.noneOf(Subject.Ground.class);
        if (s.is(Tags.Blocks.ORES)) g.add(Subject.Ground.ORE);
        if (s.is(BlockTags.LOGS)) g.add(Subject.Ground.LOG);
        if (s.getBlock() instanceof CropBlock crop)
            g.add(crop.isMaxAge(s) ? Subject.Ground.RIPE_CROP : Subject.Ground.GROWING_CROP);
        var fluid = s.getFluidState();
        if (!fluid.isEmpty()) g.add(Subject.Ground.LIQUID);
        if (fluid.is(FluidTags.WATER)) g.add(Subject.Ground.WATER);
        if (fluid.is(FluidTags.LAVA)) g.add(Subject.Ground.LAVA);
        // Read the control itself. Probing all its neighbours would both change the question and make Seek expensive.
        if (s.hasProperty(BlockStateProperties.POWERED) || s.hasProperty(BlockStateProperties.POWER)) {
            boolean on = s.getOptionalValue(BlockStateProperties.POWERED).orElse(false)
                    || s.getOptionalValue(BlockStateProperties.POWER).orElse(0) > 0;
            g.add(on ? Subject.Ground.POWERED : Subject.Ground.UNPOWERED);
        }
        return g.isEmpty() ? Subject.NOTHING : Subject.of(g);
    }

    /** Seek's mark: the nearest creature or block within {@link #SEEK_RANGE} that passes, as an origin aimed at it. */
    static Optional<Origin> mark(ServerPlayer caster, LogicCard card, Origin from) {
        ServerLevel level = caster.serverLevel();
        Vec3 here = from.pos();
        if (card.check().ofGround()) {
            return nearestBlock(level, here, card).map(pos -> {
                        Vec3 at = Vec3.atCenterOf(pos);
                        Vec3 dir = towards(here, at);
                        return Origin.at(at.subtract(dir.scale(1.5)), dir, Optional.of(new BlockHitResult(at,
                                Direction.getNearest(-dir.x, -dir.y, -dir.z), pos, false)));
                    });
        }
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(here, here).inflate(SEEK_RANGE),
                        e -> e != caster && e.isAlive() && e.distanceToSqr(here) <= SEEK_RANGE * SEEK_RANGE
                                && card.passes(read(caster, e))).stream()
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(here)))
                .map(e -> {
                    Vec3 at = e.getBoundingBox().getCenter();
                    Vec3 dir = towards(here, at);
                    return Origin.at(at.subtract(dir.scale(Math.max(1.5, e.getBbWidth()))), dir,
                            Optional.of(new EntityHitResult(e, at)));
                });
    }

    /** Manhattan order finds nearby candidates quickly, but the nearest block centre wins, including on diagonals. */
    private static Optional<BlockPos> nearestBlock(ServerLevel level, Vec3 here, LogicCard card) {
        BlockPos centre = BlockPos.containing(here);
        double best = SEEK_RANGE * SEEK_RANGE;
        BlockPos found = null;
        for (BlockPos pos : BlockPos.withinManhattan(centre, SEEK_RANGE, SEEK_RANGE, SEEK_RANGE)) {
            int distance = pos.distManhattan(centre);
            // The origin can be at most 1.5 taxicab units from the centre of its own block.
            if (distance > 1.5 + Math.sqrt(3 * best)) break;
            double d = pos.distToCenterSqr(here);
            if (d > best || (d == best && found != null) || !card.passes(read(level, pos))) continue;
            found = pos.immutable();
            best = d;
        }
        return Optional.ofNullable(found);
    }

    private static Vec3 towards(Vec3 from, Vec3 to) {
        Vec3 d = to.subtract(from);
        return d.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : d.normalize();
    }
}
