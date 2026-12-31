package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile_command.compat.CommonsTowns;
import com.cybersicilian.exile.rules.command.BuildQueue;
import com.cybersicilian.exile.rules.command.StreetPlan;
import com.cybersicilian.exile.rules.command.MaterialBill;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Rotation;

/**
 * Buildings as plans (docs/plans/command-post-rts.md phase 7, #1925): from the post's view a commander stamps one of
 * the pack's templates (the blueprints under {@code command_blueprints/stamp/}, {@code tools/command/stamp_blueprints.py})
 * on the town's ground, turned a quarter at a time. The stamp starts a site in the town's {@link TownBuilds} as growth
 * would, so the same builders level its ground, take down what stands in the way and raise it from the stores
 * ({@link TownGrowth#work}); a stamp the stores can't pay yet waits, its lack shown in the tray. When the raised room
 * holds a feature's block (a smithy's smeltery, a mill's millstone) Commons counts the feature and the next tier opens
 * (#29, {@code TownFeatures}). Templates open with the town's act, not its tier: the smithy and the mill are how a town
 * reaches the Town tier, so tier-gating them would lock it out.
 */
public final class Stamps {
    /** The folder under {@code command_blueprints/} the post's tray offers. */
    public static final String FOLDER = "stamp/";
    /** Free ground kept round a stamped building's footprint from its neighbours. */
    static final int MARGIN = 1;
    private static final Rotation[] BY_TURNS = {Rotation.NONE, Rotation.CLOCKWISE_90, Rotation.CLOCKWISE_180, Rotation.COUNTERCLOCKWISE_90};

    private Stamps() {
    }

    /** A template as the tray offers it: the blueprint, the variant a town of its act raises, and that variant's first stage. */
    public record Template(Blueprint blueprint, Blueprint.Variant variant, Blueprint.Stage first) {
        /** Its footprint's x and z extent once turned {@code turns} quarters clockwise. */
        public int[] footprint(int turns) {
            return StageSteps.footprint(first.size(), rotation(turns));
        }
    }

    public static boolean stampable(Blueprint bp) {
        return bp.id().getPath().startsWith(FOLDER);
    }

    public static Rotation rotation(int turns) {
        return BY_TURNS[Math.floorMod(turns, 4)];
    }

    /**
     * The town round {@code post}, if one stands there: where two towns' ground overlaps, the one whose hall is nearer,
     * as Commons reads a spot's town ({@code SettlementData.townAt}). The first town on the books that held the spot
     * was once taken, so a stamp could go on the books of a town a hundred blocks off whose land ended under it.
     */
    public static Optional<CommonsTowns.View> townAt(ServerLevel level, BlockPos post) {
        CommonsTowns.View best = null;
        double bestD = Double.MAX_VALUE;
        for (CommonsTowns.View t : CommonsTowns.in(level)) {
            if (!t.contains(post.getX(), post.getZ())) continue;
            double dx = t.hall().getX() - post.getX(), dz = t.hall().getZ() - post.getZ(), d = dx * dx + dz * dz;
            if (d < bestD) {
                best = t;
                bestD = d;
            }
        }
        return Optional.ofNullable(best);
    }

    /** The templates a town of {@code act} may stamp, by id: each with the first variant whose first stage is within the act. */
    public static List<Template> catalogue(int act) {
        List<Template> out = new ArrayList<>();
        for (Blueprint bp : Blueprints.INSTANCE.all()) {
            if (!stampable(bp)) continue;
            for (Blueprint.Variant v : bp.variants()) {
                Optional<Blueprint.Stage> first = v.stage(0).filter(s -> s.act() <= act);
                if (first.isPresent()) {
                    out.add(new Template(bp, v, first.get()));
                    break;
                }
            }
        }
        out.sort(Comparator.comparing(t -> t.blueprint().id().toString()));
        return out;
    }

    /** The templates {@code town} may stamp: the copies it captured ({@link TownTemplates}, #3188), then the pack's for its act. */
    public static List<Template> catalogue(ServerLevel level, CommonsTowns.View town) {
        List<Template> out = new ArrayList<>();
        for (Blueprint bp : TownTemplates.get(level).of(town.id())) {
            Blueprint.Variant v = bp.variants().get(0);
            out.add(new Template(bp, v, v.stages().get(0)));
        }
        out.addAll(catalogue(town.act()));
        return out;
    }

    public static Optional<Template> template(ServerLevel level, CommonsTowns.View town, ResourceLocation id) {
        return catalogue(level, town).stream().filter(t -> t.blueprint().id().equals(id)).findFirst();
    }

    /** A stamped site's timber stays fixed even if a different wood becomes more plentiful later. */
    public static Optional<Template> template(ServerLevel level, CommonsTowns.View town, ResourceLocation id, String variant) {
        var base = template(level, town, id);
        if (variant.isEmpty()) return base;
        return base.flatMap(t -> choices(t, town.act()).stream().filter(c -> c.variant().name().equals(variant)).findFirst());
    }

    public static List<Template> choices(Template base, int act) {
        if (!base.blueprint().tags().contains("local_timber")) return List.of(base);
        List<Template> out = new ArrayList<>();
        for (var variant : base.blueprint().variants()) {
            if (out.size() == 16) break;
            if (!variant.name().matches("[a-z_]{1,32}")) continue;
            variant.stage(0).filter(s -> s.act() <= act && s.size().equals(base.first().size()))
                    .ifPresent(s -> out.add(new Template(base.blueprint(), variant, s)));
        }
        return out;
    }

    /** Quantities are net of public stock and earlier jobs. Keep item counts distinct from raw inputs. */
    public record TimberNeed(int blocks, int logs, int stone) {}

    public static TimberNeed timberShortage(ServerLevel level, Template t, Inventory stock) {
        var stage = Fittings.steps(level, t.blueprint(), t.variant(), t.first());
        if (stage.isEmpty()) return new TimberNeed(0, 0, 0);
        return timberShortage(t, stock, stage.get().cost());
    }

    public static TimberNeed timberShortage(Template t, Inventory stock, Map<Item, Integer> bill) {
        String wood = MaterialBill.species(t.variant().name());
        int blocks = 0;
        for (String raw : List.of(wood + "_log", wood + "_planks", wood + "_stairs", "cobblestone", "cobblestone_stairs")) {
            var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace(raw));
            long available = Math.max(0L, -stock.balance(raw, Map.of()));
            blocks += (int) Math.max(0L, bill.getOrDefault(item, 0) - available);
        }
        return new TimberNeed(blocks, (int) (stock.logs(wood, bill) - stock.logs(wood, Map.of())),
                (int) (stock.rock(bill) - stock.rock(Map.of())));
    }

    /** Reuse one survey of stores and outstanding bills for every stamp and every length of street. */
    public record Inventory(Map<ResourceLocation, Long> stock, Map<Item, Integer> claims) {
        public static Inventory of(ServerLevel level, CommonsTowns.View town) {
            var builds = TownBuilds.get(level).town(town.id());
            return new Inventory(TownGrowth.stores(level, builds, town.hall()), TownGrowth.claims(level, builds));
        }

        private long balance(String raw, Map<Item, Integer> order) {
            var id = ResourceLocation.withDefaultNamespace(raw);
            var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(id);
            return (long) order.getOrDefault(item, 0) + claims.getOrDefault(item, 0) - stock.getOrDefault(id, 0L);
        }

        private long logs(String wood, Map<Item, Integer> order) {
            return MaterialBill.logs(balance(wood + "_log", order), balance(wood + "_planks", order),
                    balance(wood + "_stairs", order));
        }

        private long rock(Map<Item, Integer> order) {
            return MaterialBill.stone(balance("cobblestone", order), balance("cobblestone_stairs", order));
        }

        /** Existing orders reserve the first harvest. A row of houses cannot all claim the same stand. */
        public int timber(String wood, int standing) {
            return (int) Math.max(0L, standing - logs(wood, Map.of()));
        }

        public int stone(int blocks) {
            return (int) Math.max(0L, blocks - rock(Map.of()));
        }

        public List<Integer> shortages(ServerLevel level, Template t) {
            var steps = Fittings.steps(level, t.blueprint(), t.variant(), t.first());
            if (steps.isEmpty()) return List.of();
            return shortages(steps.get().cost());
        }

        /** Only stock not already owed to previous orders may be quoted. */
        public long free(Item item) {
            var key = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(item);
            return Math.max(0L, stock.getOrDefault(key, 0L) - claims.getOrDefault(item, 0));
        }

        public List<Integer> shortages(Map<Item,Integer> cost) {
            List<Integer> gaps = new ArrayList<>();
            for (int i = 1; i <= StreetPlan.LIMIT; i++) {
                long missing = 0;
                for (var line : cost.entrySet()) {
                    missing += Math.max(0L, (long) i * line.getValue() - free(line.getKey()));
                }
                gaps.add((int) Math.min(missing, Integer.MAX_VALUE));
            }
            return List.copyOf(gaps);
        }
    }

    /** What the town's stores lack to raise {@code t}, after what its works under way still owe, by item; empty when they can. */
    public static Map<Item, Integer> lacking(ServerLevel level, CommonsTowns.View town, Template t) {
        Optional<StageSteps.Steps> steps = Fittings.steps(level, t.blueprint(), t.variant(), t.first());
        if (steps.isEmpty()) return Map.of(net.minecraft.world.item.Items.BARRIER, 1); // no structure: it can't be raised
        TownBuilds.Town builds = TownBuilds.get(level).town(town.id());
        return TownGrowth.lacking(steps.get().cost(), TownGrowth.stores(level, builds, town.hall()), TownGrowth.claims(level, builds));
    }

    /**
     * Where {@code t} stands when stamped centred on ({@code x}, {@code z}) and turned {@code turns}: its footprint all
     * on the town's land, clear of the hall and (by {@link #MARGIN}) of the town's other buildings and cut rooms, on
     * ground the builders can level ({@link Sites#origin}); empty when it can't stand there.
     */
    public static Optional<Sites.Placement> placement(ServerLevel level, CommonsTowns.View town, Template t, int x, int z, int turns) {
        return placement(level, town, t, x, z, turns, null);
    }

    private static Optional<Sites.Placement> placement(ServerLevel level, CommonsTowns.View town, Template t,
                                                        int x, int z, int turns, @javax.annotation.Nullable TownBuilds.Site self) {
        int[] fp = t.footprint(turns);
        int x0 = x - fp[0] / 2, z0 = z - fp[1] / 2;
        Sites.Rect rect = new Sites.Rect(x0, z0, x0 + fp[0], z0 + fp[1]);
        for (int cx = rect.x0(); cx < rect.x1(); cx++) {
            for (int cz = rect.z0(); cz < rect.z1(); cz++) if (!town.contains(cx, cz)) return Optional.empty();
        }
        BlockPos hall = town.hall();
        List<Sites.Rect> taken = new ArrayList<>();
        taken.add(new Sites.Rect(hall.getX() - 1, hall.getZ() - 1, hall.getX() + 2, hall.getZ() + 2));
        TownBuilds.get(level).existing(town.id()).ifPresent(b -> {
            for (TownBuilds.Site s : b.sites.values()) if (s != self) Sites.rect(s).ifPresent(taken::add);
            taken.addAll(Sites.cut(b));
        });
        for (int[] shop : CommonsTowns.shops(level, town.id()))
            taken.add(new Sites.Rect(shop[0], shop[1], shop[2], shop[3]));
        if (taken.stream().anyMatch(r -> r.overlaps(rect, MARGIN))) return Optional.empty();
        return Sites.origin(level, rect, LiveGround.of(level, town), t.first())
                .map(y -> new Sites.Placement(new BlockPos(rect.x0(), y, rect.z0()), rotation(turns)));
    }

    /** A visible, fully loaded street. Check its shore rim as the ground survey samples that too. */
    public static int street(ServerLevel level, CommonsTowns.View town, Template t, int turns,
                             StreetPlan.Lot start, StreetPlan.Lot end, java.util.function.Predicate<BlockPos> visible) {
        return street(level, town, t, turns, start, end, visible, false);
    }

    public static int street(ServerLevel level, CommonsTowns.View town, Template t, int turns, StreetPlan.Lot start,
                             StreetPlan.Lot end, java.util.function.Predicate<BlockPos> visible, boolean draft) {
        if (turns < 0 || turns > 3) return 0;
        var plan = StreetPlan.draw(t.first().size().getX(), t.first().size().getZ(), turns, start, end);
        if (plan.tooLong() || Fittings.steps(level, t.blueprint(), t.variant(), t.first()).isEmpty()) return 0;
        Optional<List<Sites.Placement>> survey = plan.survey(lot -> survey(level, town, t, turns, lot, visible, null));
        if (survey.isEmpty()) return 0;
        TownBuilds book = TownBuilds.get(level);
        TownBuilds.Town settlement = book.town(town.id());
        for (var lot : survey.get()) {
            var site = book.start(settlement, t.blueprint().id(), t.variant().name(), lot.origin(), lot.rotation());
            if (draft) settlement.works.get(site.id).policy = BuildQueue.Policy.DRAFT;
        }
        return survey.get().size();
    }

    private static Optional<Sites.Placement> survey(ServerLevel level, CommonsTowns.View town, Template t, int turns,
                                                     StreetPlan.Lot lot, java.util.function.Predicate<BlockPos> visible,
                                                     @javax.annotation.Nullable TownBuilds.Site self) {
        int[] fp = t.footprint(turns);
        int x = lot.x() - fp[0] / 2, z = lot.z() - fp[1] / 2;
        BlockPos low = new BlockPos(x - 1, town.hall().getY(), z - 1);
        BlockPos high = new BlockPos(x + fp[0], town.hall().getY(), z + fp[1]);
        if (!level.hasChunksAt(low, high) || !level.getWorldBorder().isWithinBounds(low)
                || !level.getWorldBorder().isWithinBounds(high) || !town.contains(lot.x(), lot.z())) return Optional.empty();
        int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, lot.x(), lot.z());
        if (!visible.test(new BlockPos(lot.x(), y - 1, lot.z()))) return Optional.empty();
        return placement(level, town, t, lot.x(), lot.z(), turns, self);
    }

    /** Land, the view or the catalogue may have changed since a draft was drawn. Never silently move its foundation. */
    static boolean ready(ServerLevel level, CommonsTowns.View town, TownBuilds.Site site,
                         java.util.function.Predicate<BlockPos> visible) {
        var t = template(level, town, site.blueprint, site.variant).filter(a -> site.variant.equals(a.variant().name())).orElse(null);
        if (t == null || site.stage != 0 || site.complete || Fittings.steps(level, t.blueprint(), t.variant(), t.first()).isEmpty())
            return false;
        int turns = java.util.Arrays.asList(BY_TURNS).indexOf(site.rotation);
        if (turns < 0) return false;
        int[] fp = t.footprint(turns);
        var lot = new StreetPlan.Lot(site.origin.getX() + fp[0] / 2, site.origin.getZ() + fp[1] / 2);
        return survey(level, town, t, turns, lot, visible, site).filter(p -> site.origin.equals(p.origin())).isPresent();
    }

    /** Stamps {@code t} there: a new site and its first work in the town's builds; empty when it can't stand there. */
    public static Optional<TownBuilds.Site> stamp(ServerLevel level, CommonsTowns.View town, Template t, int x, int z, int turns) {
        Optional<Sites.Placement> at = placement(level, town, t, x, z, turns);
        if (at.isEmpty()) return Optional.empty();
        TownBuilds book = TownBuilds.get(level);
        return Optional.of(book.start(book.town(town.id()), t.blueprint().id(), t.variant().name(), at.get().origin(), at.get().rotation()));
    }
}
