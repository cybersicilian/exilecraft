package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.storage.Shelf;
import com.cybersicilian.exile_core.storage.StorageConfig;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * A bench's shelf (Ian, 2026-12-02: "storage space underneath and show items on their shelves"): what you hold goes on
 * the place you point at and stands there, the chest rule holds, an empty hand takes it back, and the recipe rack and
 * hoppers reach it as a container; a stump has none.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class BenchShelfGameTest {
    private BenchShelfGameTest() {}

    /** The front face's middle, low: under the top, at the middle place of the front row (texels, facing north). */
    private static final Vec3 FRONT_MIDDLE = new Vec3(8, 5, 0);

    @GameTest(template = "stockpile_ground")
    public static void shelfKeepsShowsAndLends(GameTestHelper h) {
        BlockPos pos = new BlockPos(3, 1, 3), stumpPos = new BlockPos(5, 1, 3);
        h.setBlock(pos, CraftingRegistry.STATIONS.get(StationKind.WORKBENCH).get());
        h.setBlock(stumpPos, CraftingRegistry.STUMPS.get("oak").get());
        if (!(h.getBlockEntity(pos) instanceof CraftingStumpBlockEntity bench) || bench.shelf() == null) {
            throw new GameTestAssertException("a workbench has a shelf");
        }
        if (h.getBlockEntity(stumpPos) instanceof CraftingStumpBlockEntity stump && stump.shelf() != null) {
            throw new GameTestAssertException("a stump has no shelf");
        }
        Shelf shelf = bench.shelf();
        ServerPlayer p = MockPlayers.join(h, "joiner");
        try {
            ItemStack sticks = new ItemStack(Items.STICK, 10);
            if (!shelf.use(p, sticks, FRONT_MIDDLE) || !sticks.isEmpty()) throw new GameTestAssertException("ten sticks go on the shelf");
            int middle = shelf.layout().byNearness(FRONT_MIDDLE).get(0);
            if (middle != 1 || shelf.getItem(1).getCount() != 10) throw new GameTestAssertException("the sticks stand where you pointed: place " + middle);
            if (bench.shown().isEmpty()) throw new GameTestAssertException("what stands on the shelf is shown");

            ItemStack planks = new ItemStack(Items.OAK_PLANKS, 4);
            if (StorageConfig.itemsOnly() && (shelf.use(p, planks, FRONT_MIDDLE) || planks.getCount() != 4)) {
                throw new GameTestAssertException("the chest rule keeps planks off the shelf");
            }

            BlockPos at = h.absolutePos(pos);
            IItemHandler handler = h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, at, null);
            if (handler == null || handler.getSlots() != 6 || handler.getStackInSlot(1).getCount() != 10) {
                throw new GameTestAssertException("hoppers and funnels reach the shelf's six places");
            }
            List<IItemHandler> sources = RecipeRack.sources(p, h.getLevel(), at);
            if (sources.size() < 2 || sources.get(1).getStackInSlot(1).getCount() != 10) {
                throw new GameTestAssertException("the rack reads the bench's own shelf right after the player's inventory");
            }

            if (!shelf.use(p, ItemStack.EMPTY, FRONT_MIDDLE) || !shelf.isEmpty()) throw new GameTestAssertException("an empty hand takes the sticks back");
            if (p.getInventory().countItem(Items.STICK) != 10) throw new GameTestAssertException("the sticks come back to the inventory");
            h.succeed();
        } finally {
            MockPlayers.leave(p);
        }
    }
}
