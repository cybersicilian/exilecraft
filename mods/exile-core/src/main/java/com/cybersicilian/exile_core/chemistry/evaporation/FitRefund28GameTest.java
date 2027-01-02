package com.cybersicilian.exile_core.chemistry.evaporation;

import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile.rules.work.Evaporation;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.alchemy.Brine;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FitRefund28GameTest {
    private FitRefund28GameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "fit_refund_28", timeoutTicks = 100)
    public static void brokenPaidTowerMemberReturnsOnce(GameTestHelper h) {
        var level = h.getLevel();
        var id = EvaporationTower.id(Evaporation.HEIGHTS[0]);
        MultiblockPattern p = MultiblockTable.INSTANCE.get(id).map(d -> d.pattern())
                .orElseThrow(() -> new AssertionError("tower definition required"));
        ItemStack hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value()))
                .orElseThrow(() -> new AssertionError("forming hammer required"));
        var b = p.bounds(0);
        BlockPos controller = h.absolutePos(new BlockPos(2 - b.minX(), 1 - b.minY(), 2 - b.minZ()));
        BlockPos member = controller.offset(-1, 0, 0);
        AABB area = new AABB(controller).inflate(16);
        try {
            level.setBlockAndUpdate(controller, first(p.keys().get(p.controller())));
            for (var c : p.cells(0)) level.setBlockAndUpdate(controller.offset(c.dx(), c.dy(), c.dz()), first(p.keys().get(c.key())));
            BlockPos hearth = p.cells(0).stream().filter(c -> c.key() == 'H').findFirst()
                    .map(c -> controller.offset(c.dx(), c.dy(), c.dz())).orElseThrow();
            level.setBlockAndUpdate(hearth, Blocks.MAGMA_BLOCK.defaultBlockState());
            BlockState paid = level.getBlockState(member);
            Item material = paid.getBlock().asItem();
            h.assertTrue(!paid.isAir() && material != Items.AIR, "member must have a recoverable material item");
            int before = count(level.getEntitiesOfClass(ItemEntity.class, area), material);
            h.assertTrue(FormService.strike(level, member, h.makeMockPlayer(GameType.SURVIVAL), hammer) == FormService.Outcome.FORMED,
                    "paid tower member forms");
            if (!(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity master)) throw new AssertionError("tower master required");
            h.assertTrue(master.originalAt(member.subtract(controller)).equals(paid), "formed member retains its paid block");
            IFluidHandler inlet = level.getCapability(Capabilities.FluidHandler.BLOCK, controller, Direction.SOUTH);
            h.assertTrue(inlet != null, "tower inlet required");
            h.assertTrue(inlet.fill(new FluidStack(Brine.SOURCE.get(), 1000), IFluidHandler.FluidAction.EXECUTE) == 1000,
                    "tower holds brine before unforming");
            h.assertTrue(level.destroyBlock(member, true), "breaking the formed member succeeds");
            h.assertTrue(count(level.getEntitiesOfClass(ItemEntity.class, area), material) == before + 1,
                    "exactly one paid member item is recovered");
            h.assertTrue(level.getBlockState(member).isAir(), "broken member is gone");
            h.assertFalse(level.getBlockState(controller).is(FormRegistry.MASTER.get()), "tower is unformed");
            h.assertTrue(!(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity), "no formed master remains");
            h.assertTrue(!master.data().contains(EvaporationTower.BRINE), "unforming neutralizes stored brine state");
            h.assertFalse(level.destroyBlock(member, true), "repeating recovery on the empty position does nothing");
            h.assertTrue(count(level.getEntitiesOfClass(ItemEntity.class, area), material) == before + 1,
                    "repeated recovery adds no paid material");
            h.succeed();
        } finally {
            for (BlockPos q : BlockPos.betweenClosed(controller.offset(b.minX() - 1, b.minY(), b.minZ() - 1),
                    controller.offset(b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1))) level.removeBlock(q, false);
        }
    }

    private static int count(List<ItemEntity> entities, Item material) {
        return entities.stream().map(ItemEntity::getItem).filter(stack -> stack.is(material)).mapToInt(ItemStack::getCount).sum();
    }

    private static BlockState first(List<BlockMatcher> keys) {
        for (BlockMatcher m : keys) if (m.kind() == BlockMatcher.Kind.AIR || m.kind() == BlockMatcher.Kind.ANY) return Blocks.AIR.defaultBlockState();
        return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(keys.get(0).value())).defaultBlockState();
    }
}
