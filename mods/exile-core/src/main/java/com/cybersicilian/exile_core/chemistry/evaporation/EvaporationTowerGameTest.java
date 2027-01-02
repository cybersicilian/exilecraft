package com.cybersicilian.exile_core.chemistry.evaporation;

import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile.rules.work.Evaporation;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.alchemy.Brine;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The evaporation tower's done criteria (#2341): the smallest tower, built from its own file over a magma hearth, forms
 * when its base is struck with a forming hammer; its inlet's fluid face refuses water and takes brine, and a plain
 * stage has no face; with heat at the hearth, four buckets of brine boil down to four salt and a lithium at the outlet,
 * which a funnel can take from and an empty hand empties; breaking the base unforms it and leaves the hearth standing.
 * Without the definition or a forming hammer, the test passes as skipped.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class EvaporationTowerGameTest {
    private EvaporationTowerGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "evaporation_tower", timeoutTicks = 100)
    public static void aTowerBoilsBrineToSaltAndLithium(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ResourceLocation id = EvaporationTower.id(Evaporation.HEIGHTS[0]);
        Optional<MultiblockPattern> pattern = MultiblockTable.INSTANCE.get(id).map(d -> d.pattern());
        Optional<ItemStack> hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value()));
        if (pattern.isEmpty() || hammer.isEmpty()) {
            ExileCore.LOGGER.warn("Evaporation tower GameTest skipped: definition {} or a forming hammer missing", id);
            h.succeed();
            return;
        }
        FormedBehaviour behaviour = FormBehaviours.of(id).orElseThrow(() -> new AssertionError("no tower behaviour"));
        MultiblockPattern p = pattern.get();
        MultiblockPattern.Bounds b = p.bounds(0);
        BlockPos controller = h.absolutePos(new BlockPos(2 - b.minX(), 1 - b.minY(), 2 - b.minZ()));
        try {
            build(level, p, controller);
            BlockPos hearth = p.cells(0).stream().filter(c -> c.key() == 'H').findFirst()
                    .map(c -> controller.offset(c.dx(), c.dy(), c.dz())).orElseThrow(() -> new AssertionError("no hearth cell"));
            level.setBlockAndUpdate(hearth, Blocks.MAGMA_BLOCK.defaultBlockState());   // a steady passive heat
            BlockPos base = controller.offset(-1, 0, 0);
            Player player = h.makeMockPlayer(GameType.SURVIVAL);
            h.assertTrue(FormService.strike(level, base, player, hammer.get()) == FormService.Outcome.FORMED, "the tower didn't form");
            if (!(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity master)) throw new AssertionError("no master at the inlet");

            IFluidHandler inlet = level.getCapability(Capabilities.FluidHandler.BLOCK, controller, Direction.SOUTH);
            h.assertTrue(inlet != null, "the inlet has a fluid face");
            h.assertTrue(level.getCapability(Capabilities.FluidHandler.BLOCK, controller.offset(-1, 1, 0), Direction.SOUTH) == null,
                    "a glass stage has none");
            h.assertTrue(inlet.fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE) == 0, "the inlet takes no water");
            int bucket = Evaporation.SALT_MB;
            int poured = inlet.fill(new FluidStack(Brine.SOURCE.get(), 4 * bucket), IFluidHandler.FluidAction.EXECUTE);
            h.assertTrue(poured == 4 * bucket && EvaporationTower.brine(master) == 4 * bucket, "a pipe pours four buckets of brine in");
            h.assertTrue(inlet.drain(1000, IFluidHandler.FluidAction.EXECUTE).isEmpty(), "nothing drains back out of the inlet");

            int rate = EvaporationTower.rate(master);
            h.assertTrue(rate > 0, "a magma hearth heats a two-stage tower");
            h.assertTrue(EvaporationTower.boil(master, level, 4 * bucket) == 4 * bucket, "the four buckets boil off");
            h.assertTrue(EvaporationTower.brine(master) == 0, "no brine left");
            Optional<ItemStack> salt = EvaporationTower.first(EvaporationTower.SALT, 1);
            Optional<ItemStack> lithium = EvaporationTower.first(EvaporationTower.LITHIUM, 1);
            List<ItemStack> outlet = EvaporationTower.stock(master).table();
            h.assertTrue(salt.isPresent() && count(outlet, salt.get()) == 4, "a salt a bucket");
            h.assertTrue(lithium.isPresent() && count(outlet, lithium.get()) == 1, "a lithium every four buckets");

            BlockPos out = EvaporationTower.cell(master, EvaporationTower.OUTLET).orElseThrow(() -> new AssertionError("no outlet"));
            IItemHandler funnel = level.getCapability(Capabilities.ItemHandler.BLOCK, out, Direction.UP);
            h.assertTrue(funnel != null && funnel.insertItem(0, new ItemStack(Blocks.STONE), false).getCount() == 1, "nothing goes in at the outlet");
            if (salt.isPresent()) h.assertTrue(funnel.extractItem(0, 1, false).getCount() == 1, "a funnel takes from the outlet");
            behaviour.use(master, EvaporationTower.OUTLET, player, InteractionHand.MAIN_HAND, ItemStack.EMPTY,
                    new BlockHitResult(Vec3.atCenterOf(out), Direction.SOUTH, out, false));
            h.assertTrue(EvaporationTower.stock(master).table().isEmpty(), "an empty hand empties the outlet");

            level.destroyBlock(base, true);
            h.assertFalse(level.getBlockState(controller).is(FormRegistry.MASTER.get()), "breaking the base unforms the tower");
            h.assertTrue(level.getBlockState(hearth).is(Blocks.MAGMA_BLOCK), "the kept hearth stands");
            h.succeed();
        } finally {
            for (BlockPos q : BlockPos.betweenClosed(controller.offset(b.minX() - 1, b.minY(), b.minZ() - 1),
                    controller.offset(b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1))) level.removeBlock(q, false);
            h.killAllEntitiesOfClass(ItemEntity.class);
        }
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "evaporation_tower", timeoutTicks = 100)
    public static void towerReportsOnlyTheNextConcentrateBlockage(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ResourceLocation id = EvaporationTower.id(Evaporation.HEIGHTS[0]);
        Optional<MultiblockPattern> pattern = MultiblockTable.INSTANCE.get(id).map(d -> d.pattern());
        Optional<ItemStack> hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value()));
        if (pattern.isEmpty() || hammer.isEmpty()) throw new AssertionError("tower definition and forming hammer required");
        FormedBehaviour behaviour = FormBehaviours.of(id).orElseThrow(() -> new AssertionError("no tower behaviour"));
        MultiblockPattern p = pattern.get();
        MultiblockPattern.Bounds b = p.bounds(0);
        BlockPos controller = h.absolutePos(new BlockPos(2 - b.minX(), 1 - b.minY(), 2 - b.minZ()));
        try {
            build(level, p, controller);
            BlockPos hearth = p.cells(0).stream().filter(c -> c.key() == 'H').findFirst()
                    .map(c -> controller.offset(c.dx(), c.dy(), c.dz())).orElseThrow(() -> new AssertionError("no hearth cell"));
            level.setBlockAndUpdate(hearth, Blocks.MAGMA_BLOCK.defaultBlockState());   // a steady passive heat
            BlockPos base = controller.offset(-1, 0, 0);
            Player player = h.makeMockPlayer(GameType.SURVIVAL);
            h.assertTrue(FormService.strike(level, base, player, hammer.get()) == FormService.Outcome.FORMED, "the tower didn't form");
            if (!(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity master)) throw new AssertionError("no master at the inlet");

            IFluidHandler inlet = level.getCapability(Capabilities.FluidHandler.BLOCK, controller, Direction.SOUTH);
            h.assertTrue(inlet != null, "the inlet has a fluid face");
            h.assertTrue(level.getCapability(Capabilities.FluidHandler.BLOCK, controller.offset(-1, 1, 0), Direction.SOUTH) == null,
                    "a glass stage has none");
            h.assertTrue(inlet.fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE) == 0, "the inlet takes no water");
            int bucket = Evaporation.SALT_MB;
            int poured = inlet.fill(new FluidStack(Brine.SOURCE.get(), 4 * bucket), IFluidHandler.FluidAction.EXECUTE);
            h.assertTrue(poured == 4 * bucket && EvaporationTower.brine(master) == 4 * bucket, "a pipe pours four buckets of brine in");
            h.assertTrue(inlet.drain(1000, IFluidHandler.FluidAction.EXECUTE).isEmpty(), "nothing drains back out of the inlet");

            var full = com.cybersicilian.exile_core.multiblock.form.FormedStock.empty(EvaporationTower.OUTLET_SLOTS);
            for (int i = 0; i < EvaporationTower.OUTLET_SLOTS; i++) full.lay(FormGameTest.fullStack(Blocks.STONE));
            EvaporationTower.save(master, full);
            master.data().putInt(EvaporationTower.BOILED, 0);
            h.assertTrue(TowerPanel.state(master).kind() == com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Kind.WORKING,
                    "a full outlet does not block a cycle producing no crystals");
            int before = EvaporationTower.brine(master);
            h.assertTrue(EvaporationTower.boil(master, level, 1) > 0 && EvaporationTower.brine(master) < before,
                    "a crystal-free cycle consumes brine");
            master.data().putInt(EvaporationTower.BOILED, Evaporation.SALT_MB - 1);
            before = EvaporationTower.brine(master);
            h.assertTrue(TowerPanel.state(master).kind() == com.cybersicilian.exile_core.multiblock.panel.MachinePanel.Kind.BLOCKED,
                    "the next salt cannot fit");
            h.assertTrue(EvaporationTower.boil(master, level, 1) == 0 && EvaporationTower.brine(master) == before,
                    "blocked concentrate spends no brine");

            level.destroyBlock(base, true);
            h.assertFalse(level.getBlockState(controller).is(FormRegistry.MASTER.get()), "breaking the base unforms the tower");
            h.assertTrue(level.getBlockState(hearth).is(Blocks.MAGMA_BLOCK), "the kept hearth stands");
            h.succeed();
        } finally {
            for (BlockPos q : BlockPos.betweenClosed(controller.offset(b.minX() - 1, b.minY(), b.minZ() - 1),
                    controller.offset(b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1))) level.removeBlock(q, false);
            h.killAllEntitiesOfClass(ItemEntity.class);
        }
    }

    private static int count(List<ItemStack> table, ItemStack kind) {
        return table.stream().filter(i -> i.is(kind.getItem())).mapToInt(ItemStack::getCount).sum();
    }

    /** The tower from the file: each key's first exact block, air where the key takes air or anything. */
    private static void build(ServerLevel level, MultiblockPattern pattern, BlockPos controller) {
        level.setBlockAndUpdate(controller, first(pattern.keys().get(pattern.controller())));
        for (MultiblockPattern.Cell c : pattern.cells(0))
            level.setBlockAndUpdate(controller.offset(c.dx(), c.dy(), c.dz()), first(pattern.keys().get(c.key())));
    }

    private static BlockState first(List<BlockMatcher> keys) {
        for (BlockMatcher m : keys) if (m.kind() == BlockMatcher.Kind.AIR || m.kind() == BlockMatcher.Kind.ANY) return Blocks.AIR.defaultBlockState();
        return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(keys.get(0).value())).defaultBlockState();
    }
}
