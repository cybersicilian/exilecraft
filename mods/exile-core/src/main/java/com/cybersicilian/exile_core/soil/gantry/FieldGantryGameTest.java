package com.cybersicilian.exile_core.soil.gantry;

import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.gametest.TestMultiblocks;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * The field gantry's done criteria (#2353): the shortest gantry built from its own file forms when a fence is struck
 * with a forming hammer; with no drive it does nothing; one pass over every row at 64 RPM reaps the one ripe wheat by
 * its own drops and resows it from them, sows bare farmland from the bin's three seeds (and the reaped wheat's spare ones), and leaves the
 * wheat in the bin; the head's plate shows the bin; breaking a fence unforms it and leaves the bin standing with the
 * harvest. Passes are run directly with a given speed, as the clock and the drive are the master's. Without the
 * definition, a forming hammer or Create's blocks, the test passes as skipped.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FieldGantryGameTest {
    private FieldGantryGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "field_gantry", timeoutTicks = 100)
    public static void aGantryFormsReapsResowsAndUnforms(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Optional<MultiblockPattern> pattern = MultiblockTable.INSTANCE.get(FieldGantry.id(5)).map(d -> d.pattern());
        Optional<ItemStack> hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value()));
        boolean present = pattern.isPresent() && TestMultiblocks.canBuild(pattern.get());
        if (!present || hammer.isEmpty()) {
            ExileCore.LOGGER.warn("Field gantry GameTest skipped: definition {}, a hammer or a frame block missing", FieldGantry.id(5));
            h.succeed();
            return;
        }
        MultiblockPattern p = pattern.get();
        MultiblockPattern.Bounds b = p.bounds(0);
        BlockPos controller = h.absolutePos(new BlockPos(1 - b.minX(), 1 - b.minY(), 1 - b.minZ()));
        try {
            TestMultiblocks.build(level, p, controller);
            int top = p.cells(0).stream().filter(c -> TestMultiblocks.isOpen(p.keys().get(c.key()))).mapToInt(MultiblockPattern.Cell::dy).max().orElse(0);
            List<BlockPos> plot = p.cells(0).stream().filter(c -> TestMultiblocks.isOpen(p.keys().get(c.key())) && c.dy() == top)
                    .map(c -> controller.offset(c.dx(), c.dy(), c.dz())).toList();
            for (BlockPos q : plot) level.setBlockAndUpdate(q.below(), Blocks.FARMLAND.defaultBlockState());
            BlockPos ripe = plot.get(0);
            level.setBlockAndUpdate(ripe, ((CropBlock) Blocks.WHEAT).getStateForAge(7));

            BlockPos fence = controller.offset(2, 0, 0);
            Player player = h.makeMockPlayer(GameType.SURVIVAL);
            h.assertTrue(FormService.strike(level, fence, player, hammer.get()) == FormService.Outcome.FORMED, "the gantry didn't form");
            if (!(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity master)) throw new AssertionError("no master at the head");
            h.assertTrue(FieldGantry.rows(master).size() == 5, "a plot of five rows");

            IItemHandler bin = FieldGantry.bin(master, level);
            h.assertTrue(bin != null, "the bin is a real barrel");
            h.assertTrue(ItemHandlerHelper.insertItemStacked(bin, new ItemStack(Items.WHEAT_SEEDS, 3), false).isEmpty(), "seed goes in the bin");

            h.assertTrue(FieldGantry.pass(master, level, 0f, 5).step() == FieldGantry.Step.NO_DRIVE, "no drive, no pass");
            FieldGantry.Pass pass = FieldGantry.pass(master, level, 64f, plot.size());
            h.assertTrue(pass.reaped() == 1, "the ripe wheat is reaped (got " + pass.reaped() + ")");
            h.assertTrue(pass.sown() >= 3, "bare cells are sown from the bin: its three seeds and the reaped wheat's spare ones (got " + pass.sown() + ")");
            BlockState after = level.getBlockState(ripe);
            h.assertTrue(after.is(Blocks.WHEAT) && !((CropBlock) Blocks.WHEAT).isMaxAge(after), "the reaped cell is resown from its own seed");
            h.assertTrue(count(bin, Items.WHEAT) >= 1, "the wheat is in the bin");
            var scene = ProcessWork.Job.read(master.data(), level.registryAccess());
            h.assertTrue(scene.legs().stream().anyMatch(l -> l.outward() && l.cargo().sample().is(Items.WHEAT)
                    && l.offset().equals(MachineActivity.local(master, ripe)))
                    && scene.legs().stream().filter(l -> !l.outward()).mapToInt(l -> l.cargo().units()).sum() >= pass.sown(),
                    "the picked crop and seed deliveries follow their actual cells " + ripe.subtract(controller) + " sow " + pass.sown() + " rotation " + master.rotation() + " " + scene.legs());

            var targets = GantryPass.targets(MachineActivity.state(master.data()));
            h.assertTrue(targets.size() == pass.reaped() + pass.sown() && targets.stream()
                    .anyMatch(t -> t.at().equals(MachineActivity.local(master, ripe))
                            && t.tool().equals("replant") && t.crop().equals("minecraft:wheat")),
                    "actual crop cell and successful sowing only");
            int cursor = master.data().getInt(FieldGantry.ROW);
            int column = master.data().getInt(FieldGantry.COLUMN);
            int beforeRetry = count(bin, Items.WHEAT);
            new GantryLoad(master).keep(ripe, new ItemStack(Items.WHEAT, 2));
            FieldGantry.pass(master, level, 0f, 1);
            h.assertTrue(GantryLoad.pending(master) && count(bin, Items.WHEAT) == beforeRetry,
                    "no drive cannot move held goods");
            FieldGantry.Pass retry = FieldGantry.pass(master, level, -64f, 1);
            h.assertTrue(!GantryLoad.pending(master) && count(bin, Items.WHEAT) == beforeRetry + 2
                    && retry.reaped() == 0 && retry.sown() == 0 && master.data().getInt(FieldGantry.ROW) == cursor
                    && master.data().getInt(FieldGantry.COLUMN) == column
                    && GantryPass.targets(MachineActivity.state(master.data())).isEmpty(),
                    "recovered goods arrive once, without a second crop action or an advance");
            MachinePlates.refresh(master);
            Optional<MachinePlates.Plate> plate = MachinePlates.of(master.data());
            h.assertTrue(plate.isPresent() && plate.get().gauges().get(1).share() > 0f, "the head's plate shows the bin");

            BlockPos binAt = FieldGantry.cell(master, FieldGantry.BIN).orElseThrow();
            level.destroyBlock(fence, true);
            h.assertFalse(level.getBlockState(controller).is(FormRegistry.MASTER.get()), "breaking a fence unforms the gantry");
            IItemHandler standing = level.getCapability(Capabilities.ItemHandler.BLOCK, binAt, null);
            h.assertTrue(standing != null && count(standing, Items.WHEAT) >= 1, "the bin stands with the harvest");
            h.succeed();
        } finally {
            for (BlockPos q : BlockPos.betweenClosed(controller.offset(b.minX() - 1, b.minY(), b.minZ() - 1),
                    controller.offset(b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1))) level.removeBlock(q, false);
            h.killAllEntitiesOfClass(ItemEntity.class);
        }
    }

    /**
     * The other crop kinds (#2606), worked cell by cell into a plain bin: ripe nether wart is reaped and resown from its
     * own drops, a ripe berry bush is picked and stays, a pumpkin stem gives its fruit and stays, nether wart is sown on
     * bare soul sand from the bin, and a cell beside a stem is left bare for its fruit.
     */
    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "field_gantry", timeoutTicks = 60)
    public static void theGantryWorksOtherCropKinds(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        IItemHandler bin = new ItemStackHandler(9);
        BlockPos wart = h.absolutePos(new BlockPos(1, 2, 1)), bush = h.absolutePos(new BlockPos(3, 2, 1));
        BlockPos stem = h.absolutePos(new BlockPos(1, 2, 3)), pumpkin = stem.east(), bare = h.absolutePos(new BlockPos(5, 2, 1));
        BlockPos besideStem = stem.west();
        level.setBlockAndUpdate(wart.below(), Blocks.SOUL_SAND.defaultBlockState());
        level.setBlockAndUpdate(wart, Blocks.NETHER_WART.defaultBlockState().setValue(NetherWartBlock.AGE, 3));
        level.setBlockAndUpdate(bush.below(), Blocks.GRASS_BLOCK.defaultBlockState());
        level.setBlockAndUpdate(bush, Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(SweetBerryBushBlock.AGE, 3));
        for (BlockPos q : List.of(stem, pumpkin, besideStem)) level.setBlockAndUpdate(q.below(), Blocks.FARMLAND.defaultBlockState());
        level.setBlockAndUpdate(pumpkin, Blocks.PUMPKIN.defaultBlockState());
        level.setBlockAndUpdate(stem, Blocks.ATTACHED_PUMPKIN_STEM.defaultBlockState().setValue(AttachedStemBlock.FACING, Direction.EAST));
        level.setBlockAndUpdate(bare.below(), Blocks.SOUL_SAND.defaultBlockState());

        h.assertTrue(GantryCrops.reap(level, wart, bin), "ripe nether wart is reaped");
        BlockState w = level.getBlockState(wart);
        h.assertTrue(w.is(Blocks.NETHER_WART) && w.getValue(NetherWartBlock.AGE) == 0, "the wart is resown from its own drops");
        h.assertTrue(count(bin, Items.NETHER_WART) >= 1, "the spare wart is in the bin");
        h.assertFalse(GantryCrops.reap(level, wart, bin), "young wart is left alone");

        ItemEntity lying = new ItemEntity(level, bush.getX() + 0.5, bush.getY() + 0.2, bush.getZ() + 0.5, new ItemStack(Items.COBBLESTONE));
        level.addFreshEntity(lying);
        h.assertTrue(GantryCrops.reap(level, bush, bin), "the ripe berry bush is picked");
        h.assertTrue(lying.isAlive() && count(bin, Items.COBBLESTONE) == 0, "an item already lying by the bush is not swept into the bin");
        h.assertTrue(level.getBlockState(bush).is(Blocks.SWEET_BERRY_BUSH) && level.getBlockState(bush).getValue(SweetBerryBushBlock.AGE) == 1, "the bush stays, picked");
        h.assertTrue(count(bin, Items.SWEET_BERRIES) >= 1, "the berries are gathered into the bin");

        h.assertTrue(GantryCrops.reap(level, stem, bin), "the stem gives its pumpkin");
        h.assertTrue(level.getBlockState(pumpkin).isAir() && count(bin, Items.PUMPKIN) == 1, "the pumpkin is in the bin");
        h.assertFalse(level.getBlockState(stem).isAir(), "the stem stays to fruit again");

        // The 1x1 template leaves the cells round it to the grid, where the batch's other gantry test builds its field:
        // the bare cell and its sides are cleared here, just before the sowing (#2917).
        level.setBlockAndUpdate(bare.below(), Blocks.SOUL_SAND.defaultBlockState());
        for (BlockPos q : List.of(bare, bare.north(), bare.south(), bare.east(), bare.west())) level.setBlockAndUpdate(q, Blocks.AIR.defaultBlockState());
        h.assertTrue(GantryCrops.sow(level, bare, bin) && level.getBlockState(bare).is(Blocks.NETHER_WART), "bare soul sand is sown with wart from the bin");
        h.assertFalse(GantryCrops.sow(level, besideStem, bin), "a cell beside a stem is left bare for its fruit");
        h.killAllEntitiesOfClass(ItemEntity.class);
        h.succeed();
    }

    private static int count(IItemHandler h, Item item) {
        int n = 0;
        for (int i = 0; i < h.getSlots(); i++) if (h.getStackInSlot(i).is(item)) n += h.getStackInSlot(i).getCount();
        return n;
    }
}
