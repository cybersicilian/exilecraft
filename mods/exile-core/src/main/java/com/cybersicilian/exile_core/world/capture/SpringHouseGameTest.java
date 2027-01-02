package com.cybersicilian.exile_core.world.capture;

import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile.rules.WaterCapture;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.gametest.TestMultiblocks;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Spring House's done criteria (#475 step 5): built from its own file round a Rain Cistern, it forms when the curb
 * is struck with a forming hammer; it reads a seep for its place at once (never zero: it never runs dry); the seep fills
 * the basin and stops at its 8,000 mB; a pump's draw at the spout takes water out, but nothing pours in; the spout faces
 * out through the curb; breaking a post unforms it and gives the cistern back.
 * Without the definition, Create's pipe or any hammer the test passes as skipped.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SpringHouseGameTest {
    private SpringHouseGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "spring_house", timeoutTicks = 100)
    public static void aSpringHouseFormsSeepsAndUnforms(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Optional<MultiblockPattern> pattern = MultiblockTable.INSTANCE.get(SpringHouse.ID).map(d -> d.pattern());
        Optional<ItemStack> hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value()));
        if (pattern.isEmpty() || hammer.isEmpty() || !TestMultiblocks.canBuild(pattern.get())) {
            ExileCore.LOGGER.warn("Spring House GameTest skipped: definition {}, Create's pipe or a forming hammer missing", SpringHouse.ID);
            h.succeed();
            return;
        }
        MultiblockPattern p = pattern.get();
        MultiblockPattern.Bounds b = p.bounds(0);
        BlockPos controller = h.absolutePos(new BlockPos(2 - b.minX(), 1 - b.minY(), 2 - b.minZ()));
        try {
            TestMultiblocks.build(level, p, controller);
            BlockPos curb = controller.offset(b.minX(), 0, b.minZ());
            Player player = h.makeMockPlayer(GameType.SURVIVAL);
            h.assertTrue(FormService.strike(level, curb, player, hammer.get()) == FormService.Outcome.FORMED, "the spring house didn't form");
            if (!(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity master)) throw new AssertionError("no master at the basin");

            h.assertTrue(SpringHouse.rate(master) > 0, "a spring house always seeps something");
            h.assertTrue(SpringHouse.facing(master).orElse(null) == Direction.SOUTH, "the spout faces out through the front of the curb");

            h.assertTrue(SpringHouse.fill(master, 1500.5) == 1500, "the seep fills the basin, whole mB at a time");
            h.assertTrue(SpringHouse.fill(master, 0.5) == 1, "the fraction carries to the next pass");
            SpringHouse.fill(master, 100_000);
            h.assertTrue(SpringHouse.held(master) == WaterCapture.SPRING_TANK_MB, "the basin stops at 8,000 mB");
            h.assertTrue(SpringHouse.INSTANCE.state(master).kind() == MachinePanel.Kind.BLOCKED
                    || SpringHouse.frozen(master), "a full basin shows on the panel");

            BlockPos spout = SpringHouse.spout(master).orElseThrow(() -> new AssertionError("no spout cell"));
            IFluidHandler face = level.getCapability(Capabilities.FluidHandler.BLOCK, spout, Direction.SOUTH);
            h.assertTrue(face != null, "the spout is a fluid face");
            h.assertTrue(face.drain(1000,IFluidHandler.FluidAction.SIMULATE).getAmount()==1000
                    && SpringHouse.held(master)==WaterCapture.SPRING_TANK_MB,"pump preview depleted the spring");
            h.assertTrue(face.drain(1000, IFluidHandler.FluidAction.EXECUTE).getAmount() == 1000, "a pump draws water at the spout");
            var draws=MachineActivity.events(master.data(),level.getGameTime()).stream()
                    .filter(e -> e.getString("type").equals("spring_draw")).toList();
            h.assertTrue(draws.size()==1 && draws.getFirst().getInt("count")==1000
                    && draws.getFirst().getLong("from")==MachineActivity.local(master,spout).asLong(),
                    "a pump preview or wrong valve appeared as a real payment");
            h.assertTrue(face.fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE) == 0, "nothing pours back in");

            BlockPos post = controller.offset(b.minX(), 1, b.minZ());
            level.destroyBlock(post, true);
            h.assertFalse(level.getBlockState(controller).is(FormRegistry.MASTER.get()), "breaking a post unforms the house");
            h.assertTrue(level.getBlockState(controller).is(WaterCaptureBlocks.BLOCK.get(CaptureKind.CISTERN).get()), "the cistern comes back");
            h.succeed();
        } finally {
            for (BlockPos q : BlockPos.betweenClosed(controller.offset(b.minX() - 1, b.minY(), b.minZ() - 1),
                    controller.offset(b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1))) level.removeBlock(q, false);
            h.killAllEntitiesOfClass(ItemEntity.class);
        }
    }
}
