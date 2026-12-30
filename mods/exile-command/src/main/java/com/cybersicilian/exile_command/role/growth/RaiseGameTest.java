package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CommonsTowns;
import com.cybersicilian.exile_command.role.GapBook;
import com.cybersicilian.exile_command.role.RoleGameTest;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.MarketHalls;
import com.cybersicilian.exile_commons.world.SettlementData;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A town raises a converted Millénaire building (#2519): the smallest one in the loaded data whose first stage has a
 * stall, a work spot and a store, on ground that rises and falls four blocks (more than a builder could once take).
 * The town's builders level the site (cut the hill into the stores, fill the hollow with dirt from them), raise the
 * stage from the barrels, and its points are wired: the stall is where a shopkeeper of its trade stands in a town with
 * no hall, the work spot is one the town's stations are looked for by, and the store holds a container. Runs in its
 * own batch: the building spills past the field template.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class RaiseGameTest {
    /** Where the footprint's corner stands, relative to the test: east of the field. */
    private static final int X0 = 14, Z0 = 0;
    private static final int BUILDERS = 6;

    private RaiseGameTest() {
    }

    /** A blueprint's variant whose first stage this test raises, and that stage's steps. */
    private record Pick(Blueprint blueprint, Blueprint.Variant variant, Blueprint.Stage stage, StageSteps.Steps steps) {
    }

    @GameTest(template = "field", timeoutTicks = 12000, batch = "growth_raise")
    public static void aTownRaisesAConvertedBuildingOnUnevenGroundWithItsPointsWired(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Optional<Pick> found = pick(level);
        if (found.isEmpty()) {
            h.fail("no converted blueprint with a stall, a work spot and a store whose first stage loads");
            return;
        }
        Pick pick = found.get();
        int fx = pick.stage().size().getX(), fz = pick.stage().size().getZ();
        // The site lies past the field template, whose chunks alone the runner keeps ticking: a builder who walked off
        // them froze in mid-stride and the stage never stood. All the test's ground ticks.
        com.cybersicilian.exile_core.gametest.Arena.forceLoad(h, new BlockPos(0, -2, Z0 - 2), new BlockPos(X0 + fx + 2, 16, Z0 + fz + 2));
        ownGround(h, new BlockPos(0, -2, Z0 - 2), new BlockPos(X0 + fx + 2, 16, Z0 + fz + 2));
        fence(h, new BlockPos(0, -2, Z0 - 2), new BlockPos(X0 + fx + 2, 16, Z0 + fz + 2));

        // The ground: dirt over stone, first open at y 2; a hill (open at 5) on the east third, a hollow (open at 1) in
        // the south-west corner. It rises and falls four blocks: past the old limit of two.
        int hillFrom = X0 + fx - Math.max(1, fx / 3);
        for (int x = 0; x <= X0 + fx + 2; x++) {
            for (int z = Z0 - 2; z <= Z0 + fz + 2; z++) {
                for (int y = -2; y <= 16; y++) h.setBlock(x, y, z, y <= 0 ? Blocks.STONE : Blocks.AIR);
                boolean hill = x >= hillFrom, hollow = x < X0 + 2 && z >= Z0 + fz - 3;
                if (!hollow) h.setBlock(x, 1, z, Blocks.DIRT);
                if (hill) for (int y = 2; y <= 4; y++) h.setBlock(x, y, z, Blocks.DIRT);
            }
        }
        BlockPos corner = h.absolutePos(new BlockPos(X0, 0, Z0));
        Sites.Rect rect = new Sites.Rect(corner.getX(), corner.getZ(), corner.getX() + fx, corner.getZ() + fz);
        Optional<Integer> base = Sites.level(level, rect);
        if (base.isEmpty() || base.get() != h.absolutePos(new BlockPos(0, 2, 0)).getY()) {
            h.fail("uneven ground should be taken at its median level (y 2), was " + base);
            return;
        }

        // The town, kept from choosing buildings of its own, and the site started where the test says.
        BlockPos hall = h.absolutePos(new BlockPos(6, 1, 6));
        SettlementData.Town town = SettlementData.get(level.getServer()).found(level, hall, "Raiseby");
        UUID id = town.settlement.id;
        TownBuilds book = TownBuilds.get(level);
        TownBuilds.Town t = book.town(id);
        t.growth.noProjectsUntil = Long.MAX_VALUE;
        BlockPos origin = new BlockPos(corner.getX(), base.get() + pick.stage().ground(), corner.getZ());
        TownBuilds.Site site = book.start(t, pick.blueprint().id(), pick.variant().name(), origin, Rotation.NONE);

        // The stores: the stage's blocks, and dirt for the hollow, in barrels by the field's east edge.
        List<ItemStack> stock = new ArrayList<>();
        pick.steps().cost().forEach((item, n) -> stacks(stock, item, n + 2));
        stacks(stock, Items.DIRT, 64);
        barrels(h, stock);
        List<net.minecraft.world.entity.PathfinderMob> builders = new ArrayList<>();
        for (int i = 0; i < BUILDERS; i++) builders.add(builder(h, new BlockPos(8, 2, 1 + 2 * i)));

        List<StageSteps.Step> steps = StageSteps.turned(pick.steps(), origin, Rotation.NONE, pick.stage().size());
        h.succeedWhen(() -> {
            // Its own work gone, not every work: a finished building lets the town choose again.
            if (t.works.containsKey(site.id) || !site.complete) h.fail("the building is still going up" + progress(h, t, site, builders));
            for (StageSteps.Step s : steps) {
                if (s.phase() != StageSteps.Phase.STRUCTURE) continue;
                BlockState now = level.getBlockState(s.rel());
                boolean dirtFor = s.state().is(GapBook.MENDED_WITH_DIRT) && now.is(Blocks.DIRT);
                if (!now.is(s.state().getBlock()) && !dirtFor) h.fail("the frame lacks " + s.state() + " at " + s.rel() + ": " + now);
            }
            java.util.Set<Long> own = new java.util.HashSet<>();
            for (StageSteps.Step s : steps) own.add(s.rel().asLong());
            for (int x = 0; x < fx; x++) {
                for (int z = 0; z < fz; z++) {
                    for (int y = base.get(); y <= base.get() + 3; y++) {
                        BlockPos p = new BlockPos(corner.getX() + x, y, corner.getZ() + z);
                        if (!own.contains(p.asLong()) && !level.getBlockState(p).canBeReplaced()) h.fail("the hill still stands at " + p);
                    }
                    BlockPos under = new BlockPos(corner.getX() + x, base.get() - 1, corner.getZ() + z);
                    if (!own.contains(under.asLong()) && level.getBlockState(under).canBeReplaced()) h.fail("the hollow was not filled at " + under);
                }
            }
            points(h, level, t, site, id, town, hall, pick.blueprint());
        });
    }

    /** The stage's points stand inside it and are wired: stall to a shopkeeper, work spot to the station search, store to a container. */
    private static void points(GameTestHelper h, ServerLevel level, TownBuilds.Town t, TownBuilds.Site site, UUID id,
                               SettlementData.Town town, BlockPos hall, Blueprint bp) {
        List<SitePoints.At> all = SitePoints.of(site, t.works.get(site.id));
        if (all.isEmpty()) h.fail("a standing stage should give its points");
        Optional<BlockPos> stall = SitePoints.stall(level, id, bp.trades());
        if (stall.isEmpty()) h.fail("the stall should house the building's trade " + bp.trades());
        Townsperson keeper = new Townsperson(UUID.randomUUID(), null);
        keeper.profession = bp.trades().get(0);
        if (town.marketHall == null && !MarketHalls.stalls.apply(town, keeper).equals(stall)) {
            h.fail("a shopkeeper of " + keeper.profession + " should keep the stall in a town with no hall");
        }
        List<BlockPos> work = CommonsTowns.workSpots(level, hall);
        if (work.isEmpty()) h.fail("the town's station search should take the building's work spot");
        boolean container = false;
        for (SitePoints.At p : SitePoints.of(t, SitePoints.STORES)) container |= level.getBlockEntity(p.pos()) instanceof Container;
        if (!container) h.fail("the building's store point should hold a container");
    }

    /** The smallest converted building (fewest blocks in its first stage) with a trade, a stall, a work spot and a store. */
    private static Optional<Pick> pick(ServerLevel level) {
        Pick best = null;
        for (Blueprint bp : Blueprints.INSTANCE.all()) {
            if (bp.trades().isEmpty() || !bp.standsAlone()) continue;
            for (Blueprint.Variant v : bp.variants()) {
                Optional<Blueprint.Stage> st = v.stage(0);
                if (st.isEmpty() || st.get().size().getX() > 12 || st.get().size().getZ() > 12) continue;
                List<String> kinds = st.get().points().stream().map(Blueprint.Point::kind).toList();
                if (kinds.stream().noneMatch(SitePoints.STALL::contains) || kinds.stream().noneMatch(SitePoints.WORK::contains)
                        || kinds.stream().noneMatch(SitePoints.STORES::contains)) continue;
                Optional<StageSteps.Steps> steps = Fittings.steps(level, bp, v, st.get()); // with any fittings (#2451)
                if (steps.isEmpty()) continue;
                if (best == null || steps.get().steps().size() < best.steps().steps().size()) best = new Pick(bp, v, st.get(), steps.get());
            }
        }
        return Optional.ofNullable(best);
    }

    /** How far round a raise test's ground nothing of an earlier test is left: past a town's land and a mender's reach. */
    static final int OWN_GROUND = 160;

    /**
     * Gives a raise test the ground between {@code a} and {@code b} (relative corners) to itself, before it founds its
     * town. Each of these tests runs alone in its batch, but the test world keeps what earlier batches left: their towns
     * (a town's land is 96 blocks round its hall, and the plots stand 17 apart, so a spot on this test's lot read as a
     * finished test's town, whose hall was nearer), their plans and repairs (one book each for the whole world, which
     * every builder within 48 blocks works, repairs first), and their folk and monsters (builders who empty these
     * barrels for another test's plan, a husk that sends the builders to shelter). Those towns are taken off the books
     * (as {@code SettlementData.forget} is for, #2917), the gaps struck off, the units and hostiles removed, and so are
     * their stores: builders fetched from a finished test's barrels, off this test's ticking ground, and froze there.
     */
    public static void ownGround(GameTestHelper h, BlockPos a, BlockPos b) {
        ServerLevel level = h.getLevel();
        BlockPos p = h.absolutePos(a), q = h.absolutePos(b);
        int x0 = Math.min(p.getX(), q.getX()) - OWN_GROUND, x1 = Math.max(p.getX(), q.getX()) + OWN_GROUND;
        int z0 = Math.min(p.getZ(), q.getZ()) - OWN_GROUND, z1 = Math.max(p.getZ(), q.getZ()) + OWN_GROUND;
        SettlementData data = SettlementData.get(level.getServer());
        String dim = level.dimension().location().toString();
        List<UUID> stale = new ArrayList<>();
        for (SettlementData.Town t : data.towns()) {
            if (t.dimension.equals(dim) && t.center.getX() >= x0 && t.center.getX() <= x1 && t.center.getZ() >= z0 && t.center.getZ() <= z1) {
                stale.add(t.settlement.id);
            }
        }
        stale.forEach(data::forget);
        var yards = com.cybersicilian.exile_core.storage.StockpileData.get(level);   // roped stockpiles are stores too
        for (var yard : yards.all()) {
            if (yard.maxX() >= x0 && yard.minX() <= x1 && yard.maxZ() >= z0 && yard.minZ() <= z1) {
                yards.removeByStake(com.cybersicilian.exile_core.storage.StockpileData.block(yard.stakeA()));
            }
        }
        for (int cx = x0 >> 4; cx <= x1 >> 4; cx++) {
            for (int cz = z0 >> 4; cz <= z1 >> 4; cz++) {
                // What a builder could reach is loaded to be cleared; past that only what is loaded already.
                boolean near = cx >= (x0 + 64) >> 4 && cx <= (x1 - 64) >> 4 && cz >= (z0 + 64) >> 4 && cz <= (z1 - 64) >> 4;
                net.minecraft.world.level.chunk.LevelChunk chunk = near ? level.getChunk(cx, cz) : level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                List<BlockPos> stores = new ArrayList<>();
                chunk.getBlockEntities().forEach((pos, be) -> {
                    if (be instanceof Container) stores.add(pos.immutable());
                });
                for (BlockPos pos : stores) {
                    if (level.getBlockEntity(pos) instanceof Container c) c.clearContent();   // so nothing spills
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        BlockPos mid = new BlockPos((x0 + x1) / 2, p.getY(), (z0 + z1) / 2);
        int reach = Math.max(x1 - x0, z1 - z0);   // a circle round the middle that holds the whole box
        com.cybersicilian.exile_command.role.PlanBook plans = com.cybersicilian.exile_command.role.PlanBook.get(level);
        for (GapBook.Gap g : plans.within(mid, reach)) plans.clear(g.pos());
        com.cybersicilian.exile_command.role.DamageLedger damage = com.cybersicilian.exile_command.role.DamageLedger.get(level);
        for (GapBook.Gap g : damage.within(mid, reach)) damage.clear(g.pos());
        net.minecraft.world.phys.AABB box = new net.minecraft.world.phys.AABB(x0, level.getMinBuildHeight(), z0, x1 + 1, level.getMaxBuildHeight(), z1 + 1);
        for (net.minecraft.world.entity.PathfinderMob m : level.getEntitiesOfClass(net.minecraft.world.entity.PathfinderMob.class, box,
                e -> com.cybersicilian.exile_command.role.Roles.unit(e) || e instanceof net.minecraft.world.entity.monster.Enemy)) {
            m.discard();
        }
    }

    /**
     * Walls the ground between {@code a} and {@code b} in with barriers: it stands two blocks over the world round it, so
     * folk who strolled off its edge could not climb back, and froze where no chunk ticks.
     */
    public static void fence(GameTestHelper h, BlockPos a, BlockPos b) {
        for (int x = a.getX() - 1; x <= b.getX() + 1; x++) {
            for (int z = a.getZ() - 1; z <= b.getZ() + 1; z++) {
                if (x >= a.getX() && x <= b.getX() && z >= a.getZ() && z <= b.getZ()) continue;
                for (int y = 1; y <= 8; y++) h.setBlock(x, y, z, Blocks.BARRIER);
            }
        }
    }

    /** Loads every chunk of the town's ground, which the room ledger reads only whole. */
    public static void loadTown(ServerLevel level, BlockPos hall) {
        int r = SettlementData.TOWN_RADIUS;
        for (int cx = (hall.getX() - r) >> 4; cx <= (hall.getX() + r) >> 4; cx++) {
            for (int cz = (hall.getZ() - r) >> 4; cz <= (hall.getZ() + r) >> 4; cz++) level.getChunk(cx, cz);
        }
    }

    /** A builder of the town the test founded, standing at {@code at}. */
    static net.minecraft.world.entity.PathfinderMob builder(GameTestHelper h, BlockPos at) {
        com.cybersicilian.exile_commons.world.TownspersonEntity b = h.spawn(RoleGameTest.townsperson(), at);
        b.setOutfit("builder");
        return b;
    }

    /**
     * How far a site's work has got and what its builders are at, for a "still going up" message: the step the work has
     * handed on, the spots waiting on a builder and what the stores lack for them, whether the ground is ready and the
     * plan book full, and each builder's task, place and whether its chunk ticks.
     */
    static String progress(GameTestHelper h, TownBuilds.Town t, TownBuilds.Site site,
                           List<? extends net.minecraft.world.entity.PathfinderMob> builders) {
        ServerLevel level = h.getLevel();
        StringBuilder out = new StringBuilder(" (");
        TownBuilds.Work w = t.works.get(site.id);
        if (w == null) {
            out.append("no work under way, the site ").append(site.complete ? "complete" : "not complete");
        } else {
            com.cybersicilian.exile_command.role.PlanBook plans = com.cybersicilian.exile_command.role.PlanBook.get(level);
            List<GapBook.Gap> waiting = new ArrayList<>();
            for (long p : w.outstanding) plans.at(BlockPos.of(p)).ifPresent(waiting::add);
            out.append("step ").append(w.cursor).append(" of ")
                    .append(BuildWork.job(level, site, w).map(j -> j.steps().size()).orElse(-1))
                    .append(w.grounded ? "" : ", ground not ready").append(", ").append(w.outstanding.size())
                    .append(" spots waiting on builders, ").append(w.skipped).append(" skipped, ")
                    .append(com.cybersicilian.exile_command.role.DamageLedger.get(level).within(site.origin, 32).size())
                    .append(" repairs pending within 32, plan book ").append(plans.size())
                    .append('/').append(com.cybersicilian.exile_command.role.PlanBook.CAP).append(", origin loaded ")
                    .append(level.isLoaded(site.origin)).append(", the stores lack ").append(GapBook.lacking(level, waiting));
        }
        out.append("; builders:");
        for (net.minecraft.world.entity.PathfinderMob b : builders) out.append(RoleGameTest.doing(h, b));
        return out.append(')').toString();
    }

    static void stacks(List<ItemStack> out, Item item, int n) {
        int max = new ItemStack(item).getMaxStackSize();
        for (int left = n; left > 0; left -= max) out.add(new ItemStack(item, Math.min(max, left)));
    }

    /** Barrels along the field's east edge, filled in turn. */
    static void barrels(GameTestHelper h, List<ItemStack> stock) {
        int i = 0;
        for (int z = 0; i < stock.size(); z++) {
            BlockPos at = new BlockPos(11, 1, z);
            h.setBlock(at, Blocks.BARREL);
            BarrelBlockEntity b = (BarrelBlockEntity) h.getBlockEntity(at);
            for (int slot = 0; slot < b.getContainerSize() && i < stock.size(); slot++) b.setItem(slot, stock.get(i++));
        }
    }
}
