package com.cybersicilian.exile_command.role;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CommonsTowns;
import com.cybersicilian.exile_command.compat.CoreWork;
import com.cybersicilian.exile_command.role.growth.RaiseGameTest;
import com.cybersicilian.exile_command.role.work.WorkGoals;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.gametest.Arena;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A town of fifty (Ian, 2026-12-17: "NPC towns and villages to support seamlessly up to 50 NPCs"): fifty townsfolk of
 * every common trade at work round one hall, with the barrels, crates, stations and beds such a town has. What they cost
 * is read as the server thread's own CPU time inside their ticks, so a busy machine doesn't count against them, and is
 * logged by trade ({@code CROWD}); the test holds the whole crowd to a share of the 50 ms tick.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class CrowdGameTest {
    private static final org.slf4j.Logger LOG = com.mojang.logging.LogUtils.getLogger();
    private static final int SIDE = 72, FOLK = 50;
    /** Ticks they settle in (paths, first scans), then ticks measured. */
    private static final int WARM = 600, MEASURE = 1200;
    /** The most fifty townsfolk may cost a tick, in milliseconds of CPU. */
    private static final double BUDGET = 8.0;
    private static final String[] TRADES = {"farmer", "builder", "smith", "cook", "farmer", "cook", "tailor", "mason", "fisher",
            "woodcutter", "builder", "cleric", "brewer", "shepherd", "miner", "fletcher", "smith", "scribe", "", ""};

    /** A town hard at work: trades with a district to work or a station to stand at, and a few to haul for them. */
    private static final String[] BUSY = {"farmer", "woodcutter", "cook", "farmer", "mason", "smith", "farmer", "woodcutter", "shepherd", "cook",
            "farmer", "mason", "", "farmer", "woodcutter", "cook", "farmer", "mason", "shepherd", "woodcutter", "", "farmer", "cook", "mason", ""};

    private CrowdGameTest() {
    }

    /** CPU time and ticks of one trade's people. */
    private static final class Spent {
        long nanos;
        int ticks;
        long worst;
    }

    private static final Map<String, Spent> SPENT = new TreeMap<>();
    private static volatile BlockPos measured;
    private static long began;
    private static boolean listening;

    private static void listen() {
        if (listening) return;
        listening = true;
        var cpu = ManagementFactory.getThreadMXBean();
        NeoForge.EVENT_BUS.addListener((EntityTickEvent.Pre e) -> {
            if (measured != null && e.getEntity() instanceof TownspersonEntity) began = cpu.getCurrentThreadCpuTime();
        });
        NeoForge.EVENT_BUS.addListener((EntityTickEvent.Post e) -> {
            if (measured == null || !(e.getEntity() instanceof TownspersonEntity t) || !t.blockPosition().closerThan(measured, SIDE)) return;
            long took = cpu.getCurrentThreadCpuTime() - began;
            Spent s = SPENT.computeIfAbsent(t.outfit().isEmpty() ? "none" : t.outfit(), k -> new Spent());
            s.nanos += took;
            s.ticks++;
            s.worst = Math.max(s.worst, took);
        });
    }

    @GameTest(template = "field", timeoutTicks = 4000, batch = "crowd")
    public static void aTownOfFiftyWorksWithinItsShareOfTheTick(GameTestHelper h) {
        crowd(h, "CROWD", TRADES, false);
    }

    /** The same fifty with fields, woodlots, pastures and roads to work, so most of them are busy at once. */
    @GameTest(template = "field", timeoutTicks = 4000, batch = "crowd_busy", skyAccess = true)
    public static void aBusyTownOfFiftyWorksWithinItsShareOfTheTick(GameTestHelper h) {
        crowd(h, "BUSY", BUSY, true);
    }

    private static void crowd(GameTestHelper h, String label, String[] trades, boolean busy) {
        BlockPos a = new BlockPos(0, -2, 0), b = new BlockPos(SIDE, 8, SIDE);
        Arena.forceLoad(h, a, b);
        RaiseGameTest.ownGround(h, a, b);
        RaiseGameTest.fence(h, a, b);
        for (int x = 0; x <= SIDE; x++) for (int z = 0; z <= SIDE; z++) {
            h.setBlock(x, 0, z, Blocks.STONE);
            for (int y = 1; y <= 8; y++) h.setBlock(x, y, z, Blocks.AIR);
        }
        ServerLevel level = h.getLevel();
        BlockPos hall = h.absolutePos(new BlockPos(SIDE / 2, 1, SIDE / 2));
        SettlementData.Town town = SettlementData.get(level.getServer()).found(level, hall, "Fiftyfold");
        RoleGameTest.workingHours(town);
        furnish(h, level);
        if (busy) districts(h, town, hall);
        for (int i = 0; i < FOLK; i++) {
            String trade = trades[i % trades.length];
            CommonsTowns.settle(level, h.absolutePos(new BlockPos(16 + i % 10 * 4, 1, 14 + i / 10 * 9)), trade.isEmpty() ? null : trade, "plains");
        }
        listen();
        h.runAfterDelay(WARM, () -> {
            SPENT.clear();
            measured = hall;
        });
        h.runAfterDelay(WARM + MEASURE, () -> {
            measured = null;
            double total = 0;
            int ticks = 0;
            StringBuilder by = new StringBuilder();
            for (Map.Entry<String, Spent> e : SPENT.entrySet()) {
                Spent s = e.getValue();
                total += s.nanos;
                ticks += s.ticks;
                by.append(String.format(" %s %.0f us (worst %.1f ms);", e.getKey(), s.nanos / 1000.0 / Math.max(1, s.ticks), s.worst / 1e6));
            }
            double ms = total / 1e6 / MEASURE, folk = ticks / (double) MEASURE;
            Map<Task, Integer> doing = new TreeMap<>();
            for (TownspersonEntity t : level.getEntitiesOfClass(TownspersonEntity.class, new net.minecraft.world.phys.AABB(hall).inflate(SIDE))) {
                doing.merge(Roles.task(t), 1, Integer::sum);
            }
            LOG.info("{} {} townsfolk cost {} ms of CPU a tick; by trade, a tick each:{} doing {}", label, String.format("%.1f", folk),
                    String.format("%.2f", ms), by, doing);
            if (folk < FOLK - 2) h.fail("fifty townsfolk should be up and about, " + folk + " ticked");
            if (ms > BUDGET) h.fail(String.format("fifty townsfolk cost %.2f ms a tick, over their %.0f:%s", ms, BUDGET, by));
            h.succeed();
        });
    }

    /** Four fields, three woodlots, two pastures and three roads, each with its tools on its ground. */
    private static void districts(GameTestHelper h, SettlementData.Town town, BlockPos hall) {
        for (int i = 0; i < 4; i++) {
            int x = 2 + i * 17;
            plot(h, town, hall, DistrictKind.FIELD, x, 6, x + 12, 12, Blocks.DIRT);
            box(h, x, 12, new ItemStack(Items.IRON_HOE), new ItemStack(Items.IRON_HOE), new ItemStack(Items.IRON_HOE), new ItemStack(Items.WHEAT_SEEDS, 64),
                    new ItemStack(Items.WHEAT_SEEDS, 64));
        }
        for (int i = 0; i < 3; i++) {
            int z = 16 + i * 16;
            plot(h, town, hall, DistrictKind.WOODLOT, 1, z, 12, z + 13, Blocks.DIRT);
            box(h, 1, z, new ItemStack(Items.IRON_AXE), new ItemStack(Items.IRON_AXE), new ItemStack(Items.IRON_AXE), new ItemStack(Items.OAK_SAPLING, 32));
            for (int k = 0; k < 9; k++) {
                BlockPos foot = new BlockPos(3 + k % 3 * 4, 1, z + 2 + k / 3 * 4);
                for (int y = 0; y < 4; y++) h.setBlock(foot.above(y), Blocks.OAK_LOG);
                for (var d : net.minecraft.core.Direction.values()) {
                    if (d != net.minecraft.core.Direction.DOWN) h.setBlock(foot.above(3).relative(d), Blocks.OAK_LEAVES.defaultBlockState()
                            .setValue(net.minecraft.world.level.block.LeavesBlock.DISTANCE, 1));
                }
            }
        }
        for (int i = 0; i < 2; i++) {
            int z = 18 + i * 20;
            plot(h, town, hall, DistrictKind.PASTURE, 62, z, 71, z + 12, Blocks.GRASS_BLOCK);
            box(h, 64, z + 2, new ItemStack(Items.SHEARS), new ItemStack(Items.SHEARS), new ItemStack(Items.WHEAT, 64));
            for (int k = 0; k < 8; k++) h.spawn(net.minecraft.world.entity.EntityType.SHEEP, new BlockPos(64 + k % 4 * 2, 1, z + 5 + k / 4 * 3));
        }
        for (int i = 0; i < 3; i++) {
            int z = 16 + i * 5;
            for (int x = 15; x <= 59; x++) for (int w = -1; w <= 1; w++) h.setBlock(x, 0, z + w, Blocks.DIRT);
            BlockPos a = h.absolutePos(new BlockPos(15, 0, z)), b = h.absolutePos(new BlockPos(59, 0, z));
            town.districts.road(List.of(new int[] {a.getX(), a.getZ()}, new int[] {b.getX(), b.getZ()}), 3, (x, y) -> true, hall.getX(), hall.getZ());
            box(h, 15, z + 1, new ItemStack(Items.IRON_SHOVEL), new ItemStack(Items.IRON_SHOVEL), new ItemStack(Items.IRON_SHOVEL));
        }
        for (int i = 0; i < 4; i++) {      // the roads' stone, by the stores
            box(h, 30 + i * 2, 37, new ItemStack(Items.COBBLESTONE, 64), new ItemStack(Items.COBBLESTONE, 64), new ItemStack(Items.OAK_FENCE, 64),
                    new ItemStack(Items.OAK_FENCE_GATE, 8));
        }
    }

    private static void plot(GameTestHelper h, SettlementData.Town town, BlockPos hall, DistrictKind kind, int x0, int z0, int x1, int z1,
                             net.minecraft.world.level.block.Block ground) {
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) h.setBlock(x, 0, z, ground);
        BlockPos a = h.absolutePos(new BlockPos(x0, 1, z0)), b = h.absolutePos(new BlockPos(x1, 1, z1));
        town.districts.paint(kind, a.getX(), a.getZ(), b.getX(), b.getZ(), (x, z) -> true, hall.getX(), hall.getZ());
    }

    private static void box(GameTestHelper h, int x, int z, ItemStack... what) {
        h.setBlock(x, 1, z, Blocks.BARREL);
        BarrelBlockEntity barrel = (BarrelBlockEntity) h.getBlockEntity(new BlockPos(x, 1, z));
        for (int i = 0; i < what.length; i++) barrel.setItem(i, what[i]);
    }

    /** Beds, barrels of goods, and every fitted station twice over with its crates, as a town of fifty has. */
    private static void furnish(GameTestHelper h, ServerLevel level) {
        for (int i = 0; i < FOLK; i++) {   // homes along the edges
            BlockPos foot = new BlockPos(2 + i % 25 * 2, 1, i < 25 ? 2 : SIDE - 4);
            h.setBlock(foot, Blocks.RED_BED.defaultBlockState().setValue(net.minecraft.world.level.block.BedBlock.FACING, net.minecraft.core.Direction.SOUTH));
            h.setBlock(foot.south(), Blocks.RED_BED.defaultBlockState().setValue(net.minecraft.world.level.block.BedBlock.FACING, net.minecraft.core.Direction.SOUTH)
                    .setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD));
        }
        List<Item> goods = new ArrayList<>(List.of(Items.WHEAT, Items.IRON_INGOT, Items.CHARCOAL, Items.STRING, Items.LEATHER, Items.BREAD, Items.STICK, Items.FLINT));
        for (int i = 0; i < 60; i++) {     // the stores
            BlockPos at = new BlockPos(24 + i % 20, 1, 30 + i / 20 * 2);
            h.setBlock(at, Blocks.BARREL);
            BarrelBlockEntity barrel = (BarrelBlockEntity) h.getBlockEntity(at);
            for (int s = 0; s < 18; s++) barrel.setItem(s, new ItemStack(goods.get((i + s) % goods.size()), 48));
        }
        int n = 0;
        for (int round = 0; round < 4; round++) {
            for (WorkGoals.Fitting f : WorkGoals.fittings()) {
                var block = BuiltInRegistries.BLOCK.getOptional(f.station());
                var sample = BuiltInRegistries.ITEM.getOptional(f.sample());
                if (block.isEmpty() || sample.isEmpty()) continue;
                BlockPos at = new BlockPos(18 + n % 9 * 5, 1, 42 + n / 9 * 5);
                n++;
                h.setBlock(at, block.get());
                CoreWork.crate(true).ifPresent(s -> h.setBlock(at.west(), s));
                CoreWork.crate(false).ifPresent(s -> h.setBlock(at.east(), s));
                CoreWork.chalk(level, h.absolutePos(at.west()), new ItemStack(sample.get()));
                f.order().flatMap(BuiltInRegistries.ITEM::getOptional).ifPresent(o -> {
                    CoreWork.chalk(level, h.absolutePos(at.east()), new ItemStack(o));
                    CoreWork.readyFor(level, h.absolutePos(at), new ItemStack(o), new ItemStack(sample.get()));
                });
            }
        }
    }
}
