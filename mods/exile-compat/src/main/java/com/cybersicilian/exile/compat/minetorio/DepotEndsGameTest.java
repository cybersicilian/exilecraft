package com.cybersicilian.exile.compat.minetorio;

import com.cybersicilian.exile.compat.ExileCompat;
import com.projectreddog.minetorio.logistics.LogisticRole;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.logistics.depot.DepotBlockEntity;
import java.util.List;
import net.minecraft.world.item.component.ItemContainerContents;
import com.simibubi.create.content.logistics.funnel.AbstractDirectionalFunnelBlock;
import com.simibubi.create.content.logistics.funnel.FunnelBlock;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.filtering.FilteringBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Create depots as MineTorio's robot ends (#3399), run with {@code -PwithMinetorio}: an unfiltered depot provides what
 * sits on it and gives it up to a robot's pickup; a depot with a filtered brass funnel taking from it requests one
 * stack of the funnel's item, and robots' deliveries stack onto it; a broken depot leaves the network. A full flight
 * (roboport, power, robot) is checked in game (Ian's build). Registered by {@code ExileCompat} only when MineTorio and
 * Create load.
 */
@PrefixGameTestTemplate(false)
public final class DepotEndsGameTest {
    private static final BlockPos PROVIDER = new BlockPos(1, 2, 1);
    private static final BlockPos REQUESTER = new BlockPos(3, 2, 1);
    private static final BlockPos FUNNEL = new BlockPos(3, 2, 2);

    private DepotEndsGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCompat.MOD_ID, timeoutTicks = 60)
    public static void depotsAreTheRobotsEnds(GameTestHelper h) {
        for (int x = 0; x <= 4; x++) {
            for (int z = 0; z <= 4; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        }
        ServerLevel level = h.getLevel();
        h.setBlock(PROVIDER, create("depot"));
        h.setBlock(REQUESTER, create("depot"));
        h.setBlock(FUNNEL, create("brass_funnel")
                .setValue(AbstractDirectionalFunnelBlock.FACING, Direction.SOUTH).setValue(FunnelBlock.EXTRACTING, true));
        h.setBlock(FUNNEL.south(), Blocks.STONE);  // nothing for the funnel to drop into
        h.startSequence()
                .thenExecute(() -> {
                    BlockPos provider = h.absolutePos(PROVIDER);
                    BlockPos requester = h.absolutePos(REQUESTER);
                    ((DepotBlockEntity) level.getBlockEntity(provider)).setHeldItem(new ItemStack(Items.IRON_INGOT, 5));
                    FilteringBehaviour filter = BlockEntityBehaviour.get(level, h.absolutePos(FUNNEL), FilteringBehaviour.TYPE);
                    h.assertTrue(filter != null, "a brass funnel filters");
                    ItemStack iron = new ItemStack(Items.IRON_INGOT);

                    DepotEnd from = DepotEnds.at(level, provider);
                    h.assertTrue(from != null && from.role() == LogisticRole.PROVIDER, "an unfiltered depot provides");
                    h.assertTrue(from.plainCount(Items.IRON_INGOT) == 5, "the network counts what sits on it");
                    h.assertTrue(DepotEnds.at(level, provider) == from, "one end per depot, so overlapping roboports list it once");
                    ItemStack taken = from.menuItems().extractItem(0, 2, false);
                    h.assertTrue(taken.getCount() == 2 && from.plainCount(Items.IRON_INGOT) == 3, "a robot's pickup takes from the depot");

                    // Re-read the same funnel after changing only the stack limit, then restore the pack default.
                    for (int limit : new int[] {64, 16}) {
                        ItemStack sized = iron.copy();
                        sized.set(DataComponents.MAX_STACK_SIZE, limit);
                        checkRequest(h, level, requester, filter, sized, limit);
                    }
                    DepotEnd to = checkRequest(h, level, requester, filter, iron, iron.getMaxStackSize());
                    to.expect(new ItemStack(Items.IRON_INGOT), 4);
                    h.assertTrue(to.expected(0) == 4, "deliveries on the way are counted");
                    to.automationItems().insertItem(0, new ItemStack(Items.IRON_INGOT, 2), false);
                    to.automationItems().insertItem(0, new ItemStack(Items.IRON_INGOT, 2), false);
                    h.assertTrue(to.plainCount(Items.IRON_INGOT) == 4, "robots' deliveries stack on the depot");
                    h.assertTrue(to.automationItems().insertItem(0, new ItemStack(Items.GOLD_INGOT), false).getCount() == 1,
                            "a depot holding iron takes no gold");

                    to.takeContents();
                    ItemStack list = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("create:filter")));
                    list.set(AllDataComponents.FILTER_ITEMS, ItemContainerContents.fromItems(List.of(iron)));
                    h.assertTrue(filter.setFilter(list), "the funnel accepts a list");
                    DepotEnd matching = DepotEnds.at(level, requester);
                    h.assertTrue(matching != null && matching.requestsUsed() == 0, "never order the filter itself");
                    DepotEnd.resolveOrders(level, List.of(matching, from));
                    h.assertTrue(matching.request().is(Items.IRON_INGOT), "resolve against provider stock");
                    matching.expect(iron, 1);
                    from.takeContents();
                    DepotEnd.resolveOrders(level, List.of(matching, from));
                    h.assertTrue(matching.expected(0) == 1 && matching.request().is(Items.IRON_INGOT),
                            "the last piece is in flight");
                    matching.expect(iron, -1);
                    from.menuItems().setStackInSlot(0, new ItemStack(Items.GOLD_INGOT));
                    DepotEnd.resolveOrders(level, List.of(matching, from));
                    h.assertTrue(matching.requestsUsed() == 0 && matching.role() == LogisticRole.REQUESTER,
                            "no match waits without offering stock");
                    list.set(AllDataComponents.FILTER_ITEMS_BLACKLIST, true);
                    h.assertTrue(filter.setFilter(list), "change to deny iron");
                    DepotEnd denied = DepotEnds.at(level, requester);
                    DepotEnd.resolveOrders(level, List.of(denied, from));
                    h.assertTrue(matching.isRemoved() && denied.request().is(Items.GOLD_INGOT),
                            "changing only the mode retires the old order");
                    level.removeBlock(provider, false);
                    h.assertTrue(from.isRemoved() && DepotEnds.at(level, provider) == null, "a broken depot leaves the network");
                })
                .thenSucceed();
    }

    private static DepotEnd checkRequest(GameTestHelper h, ServerLevel level, BlockPos pos,
                                         FilteringBehaviour filter, ItemStack iron, int limit) {
        h.assertTrue(filter.setFilter(iron), "the funnel accepts an iron filter with stack limit " + limit);
        DepotEnd to = DepotEnds.at(level, pos);
        h.assertTrue(to != null && to.role() == LogisticRole.REQUESTER, "a depot with a filtered funnel taking from it requests");
        h.assertTrue(ItemStack.isSameItemSameComponents(to.request(0), iron), "the request keeps the funnel's item and components");
        h.assertTrue(to.requestCount(0) == limit, "expected one stack of " + limit + ", got " + to.requestCount(0));
        return to;
    }

    // By registry id, not AllBlocks: its entries are Registrate's BlockEntry, which exile-compat does not compile against.
    private static BlockState create(String id) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("create", id)).defaultBlockState();
    }
}
