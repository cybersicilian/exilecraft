package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.Stockpiles;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.storage.StockpileData;
import com.cybersicilian.exile_core.storage.StockpileRegistry;
import com.cybersicilian.exile_core.storage.StockpileService;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Crafting from nearby at the stump ({@link RecipeRack}): a recipe whose only ingredient lies in a stockpile pile
 * (#270), and a recipe the rack can't read the shape of, Exile Ramps' two-stairs ramp, laid out from a chest (#398;
 * it runs with {@code -PwithRamps}, after {@code ./gradlew :exile-ramps:jar}, and passes trivially without Ramps).
 * The template {@code stockpile_ground} is 7x4x6 of air; the stump stands at (5, 1, 2), its reach 4.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class RecipeRackGameTest {
    private static final BlockPos STUMP = new BlockPos(5, 1, 2);

    private RecipeRackGameTest() {}

    @GameTest(template = "stockpile_ground")
    public static void rackTakesFromAStockpilePile(GameTestHelper h) {
        FakePlayer p = player(h);
        CraftingStumpBlockEntity stump = stump(h);
        // A 3x3 stockpile, 2 high, at x 1..3, z 1..3; one cell of oak planks, topped up into a pile of 6.
        BlockPos min = h.absolutePos(new BlockPos(1, 1, 1)), max = h.absolutePos(new BlockPos(3, 2, 3));
        for (int x = 1; x <= 3; x++) for (int z = 1; z <= 3; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        StockpileData.get(h.getLevel()).add(new Stockpiles.Area(min.getX(), min.getZ(), max.getX(), max.getZ(), min.getY(), 2,
                StockpileData.pos(min), StockpileData.pos(new BlockPos(max.getX(), min.getY(), max.getZ()))));
        BlockPos cell = new BlockPos(3, 1, 2);
        h.setBlock(cell, Blocks.OAK_PLANKS);
        ItemStack left = StockpileService.INSTANCE.put(h.getLevel(), h.absolutePos(cell), h.absolutePos(cell), new ItemStack(Items.OAK_PLANKS, 5), false);
        if (!left.isEmpty() || pile(h, cell) != 6) throw new GameTestAssertException("expected a pile of 6 planks, got " + pile(h, cell));

        int sets = RecipeRack.layOut(p, stump, ResourceLocation.withDefaultNamespace("stick"), 1);
        if (sets != 1) throw new GameTestAssertException("the rack laid out " + sets + " sets of sticks from the pile, expected 1");
        if (pile(h, cell) != 4) throw new GameTestAssertException("the pile should drop to 4, holds " + pile(h, cell));
        if (!stump.item(0, 0).is(Items.OAK_PLANKS) || !stump.item(1, 0).is(Items.OAK_PLANKS)) {
            throw new GameTestAssertException("the planks should lie in the stump's first column");
        }
        if (!stump.result().is(Items.STICK)) throw new GameTestAssertException("the stump should offer sticks, offers " + stump.result());
        h.succeed();
    }

    @GameTest(template = "stockpile_ground")
    public static void rackLaysARampOutFromAChest(GameTestHelper h) {
        if (!ModList.get().isLoaded("exile_ramps")) {
            h.succeed();   // runs with -PwithRamps
            return;
        }
        FakePlayer p = player(h);
        CraftingStumpBlockEntity stump = stump(h);
        BlockPos chestAt = new BlockPos(2, 1, 2);
        h.setBlock(chestAt, Blocks.CHEST);
        if (!(h.getBlockEntity(chestAt) instanceof ChestBlockEntity chest)) throw new GameTestAssertException("no chest");
        chest.setItem(0, new ItemStack(Items.OAK_STAIRS, 1));   // one of a kind: not enough for a ramp
        chest.setItem(1, new ItemStack(Items.STONE_BRICK_STAIRS, 3));

        int sets = RecipeRack.layOut(p, stump, ResourceLocation.fromNamespaceAndPath("exile_ramps", "ramp"), 1);
        if (sets != 1) throw new GameTestAssertException("the rack laid out " + sets + " ramp sets, expected 1");
        if (chest.getItem(0).getCount() != 1 || chest.getItem(1).getCount() != 1) {
            throw new GameTestAssertException("expected two stone brick stairs taken and the oak stairs left");
        }
        ItemStack ramp = stump.result();
        if (!BuiltInRegistries.ITEM.getKey(ramp.getItem()).equals(ResourceLocation.fromNamespaceAndPath("exile_ramps", "ramp"))) {
            throw new GameTestAssertException("the stump should offer a ramp, offers " + ramp);
        }
        boolean stone = ramp.getComponentsPatch().entrySet().stream()
                .anyMatch(e -> e.getValue().isPresent() && e.getValue().get() == Blocks.STONE_BRICK_STAIRS);
        if (!stone) throw new GameTestAssertException("the ramp should be made of stone brick stairs: " + ramp.getComponentsPatch());
        h.succeed();
    }

    /**
     * The card rack's pick as the server takes it (WorldBoard picking, #2147): a plain pick lays one set of the card's
     * recipe from the picker's pack, a sneak (max) pick as many sets as the pack holds, and a pick from farther than
     * eight blocks lays nothing.
     */
    @GameTest(template = "stockpile_ground", batch = "hand_work")
    public static void aPickLaysOneSetAndASneakPickLaysThemAll(GameTestHelper h) {
        FakePlayer p = player(h);
        CraftingStumpBlockEntity stump = stump(h);
        ResourceLocation stick = ResourceLocation.withDefaultNamespace("stick");
        p.getInventory().add(new ItemStack(Items.OAK_PLANKS, 10));
        BlockPos at = h.absolutePos(STUMP);

        RecipeRack.pick(p, new RackPayloads.Pick(at, stick, false, Items.AIR));
        if (laid(stump) != 2 || p.getInventory().countItem(Items.OAK_PLANKS) != 8) {
            throw new GameTestAssertException("a plain pick should lay one set (2 planks), laid " + laid(stump)
                    + ", pack holds " + p.getInventory().countItem(Items.OAK_PLANKS));
        }
        if (!stump.result().is(Items.STICK)) throw new GameTestAssertException("the picked card should offer sticks, offers " + stump.result());

        // a sneak pick hands back what lies there first, then lays every set the pack affords: 10 planks, 5 sets
        RecipeRack.pick(p, new RackPayloads.Pick(at, stick, true, Items.AIR));
        if (laid(stump) != 10 || p.getInventory().countItem(Items.OAK_PLANKS) != 0) {
            throw new GameTestAssertException("a sneak pick should lay all 5 sets (10 planks), laid " + laid(stump)
                    + ", pack holds " + p.getInventory().countItem(Items.OAK_PLANKS));
        }
        h.succeed();
    }

    @GameTest(template = "stockpile_ground", batch = "hand_work")
    public static void aPickFromOutOfReachIsRefused(GameTestHelper h) {
        FakePlayer p = player(h);
        CraftingStumpBlockEntity stump = stump(h);
        p.getInventory().add(new ItemStack(Items.OAK_PLANKS, 10));
        BlockPos at = h.absolutePos(STUMP);
        p.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 12.5);   // 12 blocks off: past the 8 a pick is taken from
        RecipeRack.pick(p, new RackPayloads.Pick(at, ResourceLocation.withDefaultNamespace("stick"), true, Items.AIR));
        if (laid(stump) != 0 || p.getInventory().countItem(Items.OAK_PLANKS) != 10) {
            throw new GameTestAssertException("a pick from 12 blocks off laid " + laid(stump) + " planks");
        }
        h.succeed();
    }

    @GameTest(template = "stockpile_ground", batch = "hand_work")
    public static void aGridSweepChecksTheWholePatternBeforeSpending(GameTestHelper h) {
        FakePlayer p = player(h);
        CraftingStumpBlockEntity grid = stump(h);
        BlockPos at = grid.getBlockPos();
        var oak = BuiltInRegistries.ITEM.getKey(Items.OAK_PLANKS);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.OAK_PLANKS, 10));
        int slot = p.getInventory().selected;
        // Slots 0, 1 and 3 are open. Slot 2 is still locked.
        new GridPlacement(at, slot, oak, 7, 3).apply(p);
        if (laid(grid) != 0 || p.getMainHandItem().getCount() != 10)
            throw new GameTestAssertException("a locked cell must reject the stale sweep without spending");
        grid.setAt(1, 0, new ItemStack(Items.STONE));
        new GridPlacement(at, slot, oak, 11, 3).apply(p);
        if (laid(grid) != 1 || !grid.item(1, 0).is(Items.STONE) || p.getMainHandItem().getCount() != 10)
            throw new GameTestAssertException("a sweep replaced an incompatible stack");
        grid.setAt(1, 0, ItemStack.EMPTY);
        new GridPlacement(at, slot, oak, 11, 3).apply(p);
        if (grid.item(0, 0).getCount() != 3 || grid.item(0, 1).getCount() != 3 || grid.item(1, 0).getCount() != 3
                || p.getMainHandItem().getCount() != 1)
            throw new GameTestAssertException("expected 3 + 3 + 3 on the grid and 1 in hand");
        h.succeed();
    }

    /** How many items lie on the stump's grid. */
    @GameTest(template = "stockpile_ground", batch = "hand_work")
    public static void batchCandidatesPreserveOrdinaryMatches(GameTestHelper h) {
        CraftingStumpBlockEntity stump = stump(h);
        var index = new BatchRecipes();
        var level = h.getLevel();
        var manager = level.getRecipeManager();
        for (var first : java.util.List.of(Items.OAK_PLANKS, Items.BIRCH_PLANKS, Items.IRON_INGOT, Items.OAK_PLANKS)) {
            var candidates = index.candidates(level, first);
            h.assertTrue(candidates == index.candidates(level, first), "batch did not reuse its ordered shortlist");
            for (int count : new int[]{5, 2, 1}) {
                var input = net.minecraft.world.item.crafting.CraftingInput.of(1, 2, java.util.List.of(
                        new ItemStack(first, count), new ItemStack(first, count)));
                var full = manager.getRecipesFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, input, level);
                h.assertTrue(candidates.containsAll(full), "batch discarded a recipe for " + first);
                var hand = StationAssignments.INSTANCE.pick(StationAssignments.HAND, full, level.registryAccess());
                h.assertTrue(java.util.Objects.equals(hand, StationAssignments.INSTANCE.forOwnGrid(level, input).orElse(null)),
                        "indexed hand grid changed the winning recipe");
                var expected = StationAssignments.INSTANCE.pick(stump.station(), full, level.registryAccess());
                h.assertTrue(java.util.Objects.equals(expected, index.match(stump, input)), "batch changed the winning recipe");
                if (first == Items.OAK_PLANKS) h.assertTrue(expected != null, "missing planks fixture");
            }
        }
        h.succeed();
    }

    private static int laid(CraftingStumpBlockEntity stump) {
        int n = 0;
        for (ItemStack s : stump.items()) n += s.getCount();
        return n;
    }

    private static FakePlayer player(GameTestHelper h) {
        UUID id = UUID.randomUUID();
        FakePlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(id, "rack_" + id.toString().substring(0, 8)));
        Vec3 at = Vec3.atCenterOf(h.absolutePos(STUMP.west()));
        p.moveTo(at.x, at.y, at.z);
        return p;
    }

    private static CraftingStumpBlockEntity stump(GameTestHelper h) {
        h.setBlock(STUMP, CraftingRegistry.STUMPS.get("oak").get());
        if (h.getBlockEntity(STUMP) instanceof CraftingStumpBlockEntity be) return be;
        throw new GameTestAssertException("no crafting stump");
    }

    private static int pile(GameTestHelper h, BlockPos rel) {
        StockpileService.Held held = StockpileService.held(h.getLevel(), h.absolutePos(rel), h.getBlockState(rel));
        return held == null ? 0 : held.count();
    }
}
