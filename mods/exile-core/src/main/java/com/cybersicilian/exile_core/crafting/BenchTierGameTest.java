package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.multiblock.form.KeptUse;
import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile_core.worktop.Worktop;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Vector3f;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.crafting.tier.StationTiers;
import com.cybersicilian.exile_core.gametest.Arena;
import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.pottery.KilnGameTest;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The joinery's ladder (docs/crafting-stations.md, exile/station_ladders/joinery.json) from tier 1 to its multiblock:
 * general crafting keeps its grid, and the tier sets the ring the bench works to. Its workroom and carpenter's table raise the
 * workbench, a ring-4 cell waits for that tier and for the skill, and the grand assembly table stands a tier lower
 * until it is formed with its press and arm (#2301). A speed upgrade touching the station cuts the strokes a set takes (#2406).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class BenchTierGameTest {
    private BenchTierGameTest() {}

    /** Where the station stands in {@link #room}. */
    public static final BlockPos BENCH = new BlockPos(3, 2, 3);

    /** Joinery tier 2's part: Chipped's carpenter's table (#2415), air where Chipped isn't loaded. */
    private static Block carpentersTable() {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("chipped", "carpenters_table"));
    }

    /** Tier 2 is the same workbench in its own enclosed room with a carpenter's table at hand; a kitchen's table spoils the room. */
    @GameTest(template = "empty", setupTicks = 1)
    public static void itsWorkroomAndCarpentersTableRaiseTheWorkbench(GameTestHelper h) {
        Block table = carpentersTable();
        if (table == Blocks.AIR) { h.succeed(); return; }   // needs Chipped: run with -PwithChipped (#2415)
        Arena.whenLoaded(h, BlockPos.ZERO, new BlockPos(6, 6, 6), () -> {
            room(h);
            CraftingStumpBlockEntity bench = station(h, StationKind.WORKBENCH);
            expectRing(h, bench, 3, "a bare workbench in its room");
            h.setBlock(BENCH.east(), table);
            expectRing(h, bench, 4, "a workbench with a carpenter's table in its workroom");
            h.setBlock(new BlockPos(1, 2, 1), CraftingRegistry.PREP_TABLE.get());
            expectRing(h, bench, 3, "a prep table makes the room a kitchen's too");
            h.setBlock(new BlockPos(1, 2, 1), Blocks.AIR);
            h.setBlock(new BlockPos(3, 2, 0), Blocks.AIR);   // the door out: no longer enclosed
            h.setBlock(new BlockPos(3, 3, 0), Blocks.AIR);
            expectRing(h, bench, 3, "a workbench with a carpenter's table in the open");
            h.succeed();
        });
    }

    /**
     * A ring 4 cell waits for the workbench's tier 2, then asks for Construction 20 (#723): refused at tier 1 even in
     * creative, refused below the skill at tier 2, inlaid by a creative player there; and it lies idle when the tier falls.
     */
    @GameTest(template = "empty", setupTicks = 1)
    public static void aRingFourCellWaitsForItsTier(GameTestHelper h) {
        Block table = carpentersTable();
        if (table == Blocks.AIR) { h.succeed(); return; }   // needs Chipped: run with -PwithChipped (#2415)
        Arena.whenLoaded(h, BlockPos.ZERO, new BlockPos(6, 6, 6), () -> {
            room(h);
            CraftingStumpBlockEntity bench = station(h, StationKind.WORKBENCH);
            ServerPlayer p = MockPlayers.join(h, "apprentice");
            try {
                p.setGameMode(GameType.CREATIVE);
                bench.buy(p, 2, 0);   // ring 3, so ring 4 can touch it
                if (!bench.owns(2, 0)) throw new GameTestAssertException("a creative player inlays a ring 3 cell");
                bench.buy(p, 3, 0);
                if (bench.owns(3, 0)) throw new GameTestAssertException("a ring 4 cell waits for tier 2");
                h.setBlock(BENCH.east(), table);
                expectRing(h, bench, 4, "a workbench with a carpenter's table in its workroom");
                p.setGameMode(GameType.SURVIVAL);
                bench.buy(p, 3, 0);
                if (bench.owns(3, 0)) throw new GameTestAssertException("a ring 4 cell must refuse a player below Construction 20");
                p.setGameMode(GameType.CREATIVE);
                bench.buy(p, 3, 0);
                if (!bench.owns(3, 0)) throw new GameTestAssertException("a creative player inlays a ring 4 cell at tier 2");
                h.setBlock(BENCH.east(), Blocks.AIR);
                expectRing(h, bench, 3, "the workbench without its carpenter's table");
                if (bench.owns(3, 0) || !bench.grid().owns(3, 0)) {
                    throw new GameTestAssertException("the ring 4 cell stays inlaid but idle below its tier");
                }
                h.succeed();
            } finally {
                MockPlayers.leave(p);
            }
        });
    }

    /** A recipe's pattern size picks its tier on the joinery ladder: a 3x3 is tier 1, a 4x4 tier 2, a 6x6 tier 4. */
    @GameTest(template = "stockpile_ground")
    public static void aBiggerPatternNeedsAHigherTier(GameTestHelper h) {
        BlockPos pos = new BlockPos(3, 1, 3);
        h.setBlock(pos, CraftingRegistry.STATIONS.get(StationKind.WORKBENCH).get());
        if (!(h.getBlockEntity(pos) instanceof CraftingStumpBlockEntity bench)) throw new GameTestAssertException("no workbench entity");
        int[] want = {0, 0, 0, 1, 2, 3, 4};
        for (int n = 3; n <= 6; n++) {
            int rank = TierWork.rank(bench, square(h, n));
            if (rank != want[n]) throw new GameTestAssertException("a " + n + "x" + n + " needs tier " + want[n] + ", not " + rank);
        }
        h.succeed();
    }

    /**
     * The grand assembly table is a formed machine (#2301): in its workroom it works as tier 3 (a 5x5), and a loose press
     * and deployer beside it don't change that. Formed into {@code exile_core:grand_assembly} (iron table ends either
     * side, the press over one, the deployer over the other) it stands at tier 4: a 6x6, so a creative player inlays a
     * ring 6 cell and a 6x6 recipe's tier is the one it stands at. Breaking a table end unforms it: tier 3 again, the ring
     * 6 cell inlaid but idle.
     */
    @GameTest(template = "empty", setupTicks = 1)
    public static void theGrandTableIsAMultiblock(GameTestHelper h) {
        Arena.whenLoaded(h, BlockPos.ZERO, new BlockPos(6, 6, 6), () -> {
            room(h);
            CraftingStumpBlockEntity table = station(h, StationKind.GRAND_ASSEMBLY_TABLE);
            expectRing(h, table, 5, "a grand table without its press and arm");
            if (!ModList.get().isLoaded("create") || !FormGameTest.placeable(GrandAssemblyForm.ID)) { h.succeed(); return; }
            var pattern = MultiblockTable.INSTANCE.get(GrandAssemblyForm.ID).orElseThrow().pattern();
            // Keep the player's actual table, including the inlaid rings and shelf.
            var controller = BENCH.west();
            FormGameTest.place(h,controller,pattern.keys().get(pattern.controller()));
            for (var cell : pattern.cells(0)) {
                var at = controller.offset(cell.dx(),cell.dy(),cell.dz());
                if (!at.equals(BENCH)) FormGameTest.place(h,at,pattern.keys().get(cell.key()));
            }
            expectRing(h, table, 5, "a grand table with a loose press and deployer");
            if (FormGameTest.strikeAt(h, BENCH.west(), FormGameTest.hammer()) != FormService.Outcome.FORMED)
                throw new GameTestAssertException("the grand table with its ends, press and arm did not form");
            expectRing(h, table, 6, "a formed grand table");
            int built = TierWork.standing(table).map(StationTiers.Standing::built).orElse(0);
            if (built != 4 || TierWork.rank(table, square(h, 6)) != built) {
                throw new GameTestAssertException("a formed grand table stands at tier " + built + "; a 6x6 needs tier "
                        + TierWork.rank(table, square(h, 6)));
            }
            ServerPlayer p = MockPlayers.join(h, "assembler");
            try {
                p.setGameMode(GameType.CREATIVE);
                for (int row = 2; row <= 5; row++) table.buy(p, row, 0);   // rings 3 to 6, each touching the last
                if (!table.owns(5, 0)) throw new GameTestAssertException("a creative player inlays a ring 6 cell on the formed table");
                var owner = KeptUse.owner(table).orElseThrow();
                table.setAt(5, 0, new ItemStack(Items.IRON_NUGGET, 2));
                var q = MachineActivity.state(owner.data());
                h.assertTrue(TableWork.table(q).getInt("width") == 6
                        && (TableWork.table(q).getLong("enabled") & (1L << 30)) != 0
                        && TableWork.live(q).stream().anyMatch(c -> c.slot() == 30 && c.count() == 2),
                        "physical grid projection retains the original row and column");
                table.setAt(5, 0, ItemStack.EMPTY);
                h.assertTrue(TableWork.taken(MachineActivity.state(owner.data())).stream()
                        .anyMatch(c -> c.slot() == 30 && c.count() == 2), "only the removed amount leaves");
                var top = table.getBlockPos();
                var seat = new Vector3f(.3f, 0, .3f);
                var first = new ItemStack(Items.IRON_INGOT, 2);
                h.assertTrue(Worktop.placeIfEmpty(h.getLevel(), top, StumpWork.MADE, first, seat)
                        && !Worktop.placeIfEmpty(h.getLevel(), top, StumpWork.MADE, new ItemStack(Items.STICK), seat),
                        "no replacement while a previous set still waits");
                h.assertTrue(ItemStack.matches(first, Worktop.take(h.getLevel(), top, StumpWork.MADE))
                        && Worktop.take(h.getLevel(), top, StumpWork.MADE).isEmpty(), "one accepted set and one collection");
            } finally {
                MockPlayers.leave(p);
            }
            h.getLevel().destroyBlock(h.absolutePos(BENCH.east()), true);
            h.assertBlockNotPresent(FormRegistry.MASTER.get(), BENCH.west());
            expectRing(h, table, 5, "the grand table unformed");
            if (table.owns(5, 0) || !table.grid().owns(5, 0)) {
                throw new GameTestAssertException("the ring 6 cell stays inlaid but idle on the unformed table");
            }
            h.succeed();
        });
    }

    /**
     * Machine upgrades (#2406): a speed upgrade touching a tier 1 Arcana bench (the station block is the footprint: its
     * room grows) cuts the strokes a set takes: the brass speed upgrade, Act 1 like the Arcana bench's first tier (#2404).
     * Not the workbench: its first tier is Act 0 (#2251), so like the stump it takes no upgrade until its joinery.
     */
    @GameTest(template = "stockpile_ground")
    public static void aSpeedUpgradeCutsTheStrokes(GameTestHelper h) {
        BlockPos pos = new BlockPos(3, 1, 3);
        h.setBlock(pos, CraftingRegistry.STATIONS.get(StationKind.ARCANA_BENCH).get());
        if (!(h.getBlockEntity(pos) instanceof CraftingStumpBlockEntity bench)) throw new GameTestAssertException("no Arcana bench entity");
        int units = 1024;   // enough for several strokes at any units-per-stroke
        StationTiers.forget(h.getLevel(), bench.getBlockPos());
        int bare = TierWork.standing(bench).orElseThrow(() -> new GameTestAssertException("an Arcana bench has no ladder")).strokes(units);
        h.setBlock(pos.east(), KilnGameTest.upgrade("brass_speed_upgrade"));
        StationTiers.forget(h.getLevel(), bench.getBlockPos());
        StationTiers.Standing up = TierWork.standing(bench).orElseThrow(() -> new GameTestAssertException("an Arcana bench has no ladder"));
        if (up.upgrades().count() != 1 || bare < 2 || up.strokes(units) >= bare) {
            throw new GameTestAssertException("a brass speed upgrade touching the Arcana bench left " + units + " units at "
                    + up.strokes(units) + " strokes of " + bare + " (" + up.upgrades().count() + " upgrades read)");
        }
        h.succeed();
    }

    // ---- Helpers -------------------------------------------------------------------------------------------

    /**
     * A stone box 7 x 5 x 7 from (0, 1, 0), interior 5 x 3 x 5, with a door and a torch: an enclosed room. Shared by the
     * tray families' ladder tests (PrepTableGameTest, ArcanaStudyGameTest).
     */
    public static void room(GameTestHelper h) {
        for (int x = 0; x < 7; x++) for (int y = 1; y < 6; y++) for (int z = 0; z < 7; z++) {
            boolean shell = x == 0 || x == 6 || y == 1 || y == 5 || z == 0 || z == 6;
            h.setBlock(new BlockPos(x, y, z), shell ? Blocks.STONE : Blocks.AIR);
        }
        h.setBlock(new BlockPos(3, 2, 0), Blocks.OAK_DOOR);
        h.setBlock(new BlockPos(5, 2, 5), Blocks.TORCH);
    }

    private static CraftingStumpBlockEntity station(GameTestHelper h, StationKind kind) {
        Block block = CraftingRegistry.STATIONS.get(kind).get();
        h.setBlock(BENCH, block);
        if (!(h.getBlockEntity(BENCH) instanceof CraftingStumpBlockEntity be)) throw new GameTestAssertException("no " + kind.id() + " entity");
        return be;
    }

    private static void expectRing(GameTestHelper h, CraftingStumpBlockEntity be, int ring, String what) {
        StationTiers.forget(h.getLevel(), be.getBlockPos());
        be.refreshTier();
        if (be.tierRing() != ring) throw new GameTestAssertException(what + ": works to ring " + ring + ", not " + be.tierRing());
    }

    /** A tray station's places as its tier stands now (the kitchen's and Arcana ladders, #2129, #2130). */
    static void expectPlaces(GameTestHelper h, CraftingStumpBlockEntity be, int places, String what) {
        StationTiers.forget(h.getLevel(), be.getBlockPos());
        be.refreshTier();
        if (be.places() != places) throw new GameTestAssertException(what + ": holds " + places + " places, not " + be.places());
    }

    /** An n x n {@code exile_core:shaped} recipe of sticks: only its size matters here. */
    private static CraftingRecipe square(GameTestHelper h, int n) {
        StringBuilder rows = new StringBuilder();
        for (int r = 0; r < n; r++) rows.append(r > 0 ? "," : "").append('"').append("S".repeat(n)).append('"');
        String json = "{\"type\":\"exile_core:shaped\",\"pattern\":[" + rows + "],\"key\":{\"S\":{\"item\":\"minecraft:stick\"}},"
                + "\"result\":{\"id\":\"minecraft:ladder\",\"count\":1}}";
        Recipe<?> r = Recipe.CODEC.parse(RegistryOps.create(JsonOps.INSTANCE, h.getLevel().registryAccess()), JsonParser.parseString(json))
                .getOrThrow(e -> new GameTestAssertException("a test recipe did not parse: " + e));
        return (CraftingRecipe) r;
    }
}
