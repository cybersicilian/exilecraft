package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.alchemy.AlchemyRegistry;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.part.Shows;
import com.cybersicilian.exile_core.storage.Shelf;
import com.cybersicilian.exile_core.storage.TableShelf;
import com.cybersicilian.exile_core.workshop.Workshops;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The tables' shelves (#1863, #2831; {@link TableShelf}), as {@link BenchShelfGameTest} holds the benches': the cook's
 * table, a workshop table and the Alchemy bench each take what the hand holds onto the place pointed at and show it, give
 * it back to an empty hand, are reached as a container, lend it to a workbench's crafting nearby, and spill it when broken.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class TableShelfGameTest {
    private TableShelfGameTest() {}

    /** The front face's middle, low: under the top, at the middle place of the front row (texels, facing north). */
    private static final Vec3 FRONT_MIDDLE = new Vec3(8, 5, 0);
    private static final BlockPos BENCH = new BlockPos(3, 1, 4);

    @GameTest(template = "stockpile_ground")
    public static void tablesKeepShowLendAndSpill(GameTestHelper h) {
        List<Block> tables = List.of(ExileFood.COOKS_TABLE.get(), Workshops.TABLES.values().iterator().next().get(), AlchemyRegistry.BENCH.get());
        List<Item> goods = List.of(Items.STICK, Items.FLINT, Items.FEATHER);
        h.setBlock(BENCH, CraftingRegistry.STATIONS.get(StationKind.WORKBENCH).get());
        ServerPlayer p = MockPlayers.join(h, "joiner");
        try {
            for (int i = 0; i < tables.size(); i++) {
                BlockPos pos = new BlockPos(1 + 2 * i, 1, 1);
                String name = tables.get(i).getDescriptionId();
                h.setBlock(pos, tables.get(i));
                if (!(h.getBlockEntity(pos) instanceof TableShelf.Host host) || host.shelf() == null) {
                    throw new GameTestAssertException(name + " keeps a shelf");
                }
                Shelf shelf = host.shelf();
                ItemStack put = new ItemStack(goods.get(i), 10);
                if (!shelf.use(p, put, FRONT_MIDDLE) || !put.isEmpty()) throw new GameTestAssertException(name + ": ten go on the shelf");
                if (shelf.getItem(1).getCount() != 10) throw new GameTestAssertException(name + ": they stand where you pointed");
                if (host instanceof Shows shows && shows.shown().isEmpty()) throw new GameTestAssertException(name + ": what stands on the shelf is shown");
                if (!shelf.use(p, ItemStack.EMPTY, FRONT_MIDDLE) || !shelf.isEmpty() || p.getInventory().countItem(goods.get(i)) != 10) {
                    throw new GameTestAssertException(name + ": an empty hand takes them back");
                }
                p.getInventory().clearContent();
                put = new ItemStack(goods.get(i), 10);
                shelf.use(p, put, FRONT_MIDDLE);
                IItemHandler handler = h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(pos), null);
                if (handler == null || handler.getSlots() != 6 || handler.getStackInSlot(1).getCount() != 10) {
                    throw new GameTestAssertException(name + ": hoppers and funnels reach the shelf's six places");
                }
            }

            List<IItemHandler> sources = RecipeRack.sources(p, h.getLevel(), h.absolutePos(BENCH));
            for (Item good : goods) {
                if (sources.stream().noneMatch(s -> s.getSlots() == 6 && s.getStackInSlot(1).is(good) && s.getStackInSlot(1).getCount() == 10)) {
                    throw new GameTestAssertException("the workbench's crafting borrows the " + good + " from a table's shelf");
                }
            }

            for (int i = 0; i < tables.size(); i++) h.getLevel().destroyBlock(h.absolutePos(new BlockPos(1 + 2 * i, 1, 1)), false);
            AABB around = new AABB(h.absolutePos(BlockPos.ZERO)).expandTowards(7, 4, 6);
            for (Item good : goods) {
                int dropped = h.getLevel().getEntitiesOfClass(ItemEntity.class, around, e -> e.getItem().is(good)).stream()
                        .mapToInt(e -> e.getItem().getCount()).sum();
                if (dropped != 10) throw new GameTestAssertException("a broken table spills its shelf: " + dropped + " " + good + " dropped, not 10");
            }
            h.succeed();
        } finally {
            MockPlayers.leave(p);
        }
    }
}
