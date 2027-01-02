package com.cybersicilian.exile_core.latex;

import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import java.util.List;
import java.util.Optional;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * The latex works' done criteria (#2351): the line built from its own file forms when its frame is struck with a
 * forming hammer; with no latex it sets nothing; with latex in the intake but no water it waits for water; with both,
 * the tank hangs one batch a rack cell and bowls return only when sheets are pressed (#2618). They dry; with
 * no charge the press waits, and with FE fed through the power block it puts a plastic sheet a batch into the output
 * barrel, spending its FE; the plate shows the sheets' progress; breaking the frame unforms it and the barrels stand with what they hold.
 * Steps are run directly, as the clock is the master's. Without the definition, a forming hammer, a frame block, the
 * latex or the sheet the test passes as skipped.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class LatexWorksGameTest {
    private LatexWorksGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "latex_works", timeoutTicks = 100)
    public static void aLineFormsCuresLatexIntoPlasticAndUnforms(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Optional<MultiblockPattern> pattern = MultiblockTable.INSTANCE.get(LatexWorks.ID).map(d -> d.pattern());
        Optional<ItemStack> hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value()));
        boolean present = pattern.isPresent() && pattern.get().keys().values().stream()
                .allMatch(ms -> ms.isEmpty() || isOpen(ms) || BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(ms.get(0).value())).isPresent());
        LatexWorks.Spec spec = LatexWorks.Spec.of(LatexWorks.ID);
        if (!present || hammer.isEmpty() || spec.latex() == Items.AIR || spec.sheet() == Items.AIR) {
            ExileCore.LOGGER.warn("Latex works GameTest skipped: definition {}, a hammer, a frame block, the latex or the sheet missing", LatexWorks.ID);
            h.succeed();
            return;
        }
        MultiblockPattern p = pattern.get();
        MultiblockPattern.Bounds b = p.bounds(0);
        BlockPos controller = h.absolutePos(new BlockPos(1 - b.minX(), 1 - b.minY(), 1 - b.minZ()));
        try {
            build(level, p, controller);
            BlockPos frame = controller.offset(0, 0, -1);   // the frame behind the tank
            Player player = h.makeMockPlayer(GameType.SURVIVAL);
            h.assertTrue(FormService.strike(level, frame, player, hammer.get()) == FormService.Outcome.FORMED, "the line didn't form");
            if (!(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity master)) throw new AssertionError("no master at the tank");

            h.assertTrue(LatexWorks.work(master, level, 1) == LatexWorks.Step.NO_LATEX, "no latex, nothing set");
            IItemHandler intake = LatexWorks.items(master, level, LatexWorks.INTAKE);
            int racks = LatexWorks.rackLimit(master);
            h.assertTrue(LatexPanel.flow(master).in().getFirst().stack().isEmpty()
                    && LatexPanel.flow(master).out().getFirst().stack().isEmpty(), "empty buffers invented product");
            h.assertTrue(racks > 0, "the line has drying racks");
            int latex = spec.perSheet() * racks + 1;
            h.assertTrue(intake != null && ItemHandlerHelper.insertItemStacked(intake, new ItemStack(spec.latex(), latex), false).isEmpty(), "latex goes in");
            h.assertTrue(LatexWorks.work(master, level, 1) == LatexWorks.Step.NO_WATER, "no water, no batch");

            BlockPos tankAt = LatexWorks.cell(master, LatexWorks.WATER).orElseThrow();
            var thirsty = LatexPanel.state(master);
            h.assertTrue(thirsty.kind() == MachinePanel.Kind.STARVED && tankAt.equals(thirsty.at())
                    && LatexWorks.count(intake, spec.latex()) == latex, "water refusal and intact latex");
            IFluidHandler water = level.getCapability(Capabilities.FluidHandler.BLOCK, tankAt, null);
            h.assertTrue(water != null && water.fill(new FluidStack(Fluids.WATER, 8000), IFluidHandler.FluidAction.EXECUTE) > 0, "the tank takes water");
            h.assertTrue(LatexPanel.state(master).kind() == MachinePanel.Kind.WORKING
                    && water.getFluidInTank(0).getAmount() == 8000 && LatexWorks.count(intake, spec.latex()) == latex,
                    "the intake simulation consumed supplies");
            h.assertTrue(LatexWorks.work(master, level, 1) == LatexWorks.Step.HUNG, "the tank sets batches on the racks");
            var hung = MachineActivity.events(master.data(), level.getGameTime());
            h.assertTrue(hung.stream().filter(e -> "latex_hang".equals(e.getString("type")))
                    .anyMatch(e -> e.getInt("count") == spec.perSheet() * racks && e.getLong("value") == spec.waterMb() * racks),
                    "latex intake must quote exactly the paid water and bowls");
            h.assertTrue(hung.stream().noneMatch(e -> switch (e.getString("type")) {
                case "side", "bowl_return", "bowl_drop" -> true;
                default -> false;
            }), "hanging released the held bowls");
            h.assertTrue(master.data().getInt(LatexWorks.HANGING) == racks, "one batch a rack cell");
            h.assertTrue(LatexWorks.count(intake, spec.latex()) == 1, "the batches took their latex");
            h.assertTrue(water.getFluidInTank(0).getAmount() == 8000 - spec.waterMb() * racks, "and their water");
            IItemHandler output = LatexWorks.items(master, level, LatexWorks.OUTPUT);
            h.assertTrue(output != null && LatexWorks.count(output, spec.container()) == 0, "pending inputs also released bowls");
            h.assertTrue(LatexWorks.work(master, level, 1) == LatexWorks.Step.DRYING, "wet batches wait");
            h.assertTrue(LatexPanel.gauges(master).get(1).figure().equals(racks + "/" + racks), "wrong rack limit");
            // Read a retained overload as-is. A smaller denominator must never discard paid stock.
            master.data().putInt(LatexWorks.HANGING, racks + 1);
            var retained = LatexPanel.gauges(master).get(1);
            h.assertTrue(retained.share() == 1f && retained.figure().equals((racks + 1) + "/" + racks)
                    && master.data().getInt(LatexWorks.HANGING) == racks + 1, "overage lost during inspection");
            master.data().putInt(LatexWorks.HANGING, racks);

            master.data().putLong(LatexWorks.DRY_AT, level.getGameTime());   // as if the drying time had passed
            MachinePlates.refresh(master);
            Optional<MachinePlates.Plate> plate = MachinePlates.of(master.data());
            h.assertTrue(plate.isPresent() && plate.get().gauges().get(2).share() >= 1f, "the plate shows them dry");
            if (spec.fePerSheet() > 0)
                h.assertTrue(LatexWorks.work(master, level, 1) == LatexWorks.Step.NO_POWER, "with no charge the press waits");
            BlockPos powerAt = LatexWorks.cell(master, LatexWorks.POWER).orElseThrow();
            IEnergyStorage power = level.getCapability(Capabilities.EnergyStorage.BLOCK, powerAt, Direction.NORTH);
            h.assertTrue(power != null && power.canReceive(), "the power block takes FE");
            int need = LatexWorks.feFor(master, spec) * racks, fed = 0;
            while (fed < need) {
                int took = power.receiveEnergy(LatexWorks.MAX_IN, false);
                if (took <= 0) break;
                fed += took;
            }
            BlockPos outlet = LatexWorks.cell(master, LatexWorks.OUTPUT).orElseThrow();
            int filled = -1;
            for (int i = 0; i < output.getSlots(); i++) if (output.getStackInSlot(i).isEmpty()) {
                var plug = new ItemStack(Items.STONE, output.getSlotLimit(i));
                h.assertTrue(output.insertItem(i, plug, false).isEmpty(), "unable to fill test outlet");
                filled = i;
            }
            var blocked = LatexPanel.state(master);
            h.assertTrue(filled >= 0 && blocked.kind() == MachinePanel.Kind.BLOCKED && outlet.equals(blocked.at()),
                    "full barrel was not identified");
            h.assertTrue(LatexWorks.work(master, level, 1) == LatexWorks.Step.OUTPUT_FULL && LatexWorks.charge(master) == fed,
                    "blocked sheets consumed power");
            h.assertTrue(MachineActivity.events(master.data(), level.getGameTime()).stream()
                    .noneMatch(e -> switch (e.getString("type")) {
                        case "latex_press", "side", "bowl_return", "bowl_drop" -> true;
                        default -> false;
                    }) && LatexWorks.count(output, spec.container()) == 0
                    && master.data().contains("latex_paid_inputs"), "blocked press released held stock");
            output.extractItem(filled, output.getSlotLimit(filled), false);
            h.assertTrue(LatexPanel.state(master).kind() == MachinePanel.Kind.WORKING
                    && LatexWorks.charge(master) == fed && LatexWorks.count(output, spec.sheet()) == 0,
                    "a freed outlet must recover without a simulated press");
            for (int i = 0; i < output.getSlots(); i++) if (output.getStackInSlot(i).is(Items.STONE))
                output.extractItem(i, output.getSlotLimit(i), false);
            h.assertTrue(LatexWorks.work(master, level, 1) == LatexWorks.Step.PRESSED, "dry batches are pressed");
            h.assertTrue(LatexWorks.count(output, spec.sheet()) == racks, "a plastic sheet a batch");
            h.assertTrue(LatexWorks.count(output, spec.container()) == spec.perSheet()*racks, "containers returned once on pressing");
            var returned = MachineActivity.events(master.data(), level.getGameTime()).stream()
                    .filter(e -> switch (e.getString("type")) {
                        case "side", "bowl_return", "bowl_drop" -> true;
                        default -> false;
                    }).toList();
            h.assertTrue(returned.size() == 1 && "side".equals(returned.getFirst().getString("type"))
                    && returned.getFirst().getInt("count") == spec.perSheet() * racks, "duplicate or misrouted bowl return");
            h.assertTrue(!master.data().contains("latex_paid_inputs"),"paid ingredients remained redeemable");
            h.assertTrue(LatexWorks.charge(master) == fed - need, "each sheet spent its FE");
            var released = MachineActivity.events(master.data(), level.getGameTime()).stream()
                    .filter(e -> "latex_press".equals(e.getString("type"))).toList();
            h.assertTrue(released.size() == 1 && released.getFirst().getInt("count") == racks
                    && released.getFirst().getLong("value") == need, "press receipt disagrees with actual energy");
            h.assertTrue(master.data().getInt(LatexWorks.HANGING) == 0, "the racks are bare again");

            // An order with a later drying deadline cannot borrow the first batch's dry time.
            var line = LatexWorks.INSTANCE.production(master);
            ItemHandlerHelper.insertItemStacked(intake, new ItemStack(spec.latex(), 2 * spec.perSheet()), false);
            water.fill(new FluidStack(Fluids.WATER, 8000), IFluidHandler.FluidAction.EXECUTE);
            h.assertTrue(line.pass(0, ItemStack.EMPTY, 1, 0, true).units() == 1, "first sheet");
            master.data().putLong(LatexWorks.DRY_AT, level.getGameTime());
            h.assertTrue(line.pass(0, ItemStack.EMPTY, 1, 0, true).units() == 1, "second sheet");
            power.receiveEnergy(LatexWorks.MAX_IN, false);
            h.assertTrue(LatexWorks.work(master, level, 1) == LatexWorks.Step.PRESSED
                    && master.data().getInt(LatexWorks.HANGING) == 1
                    && LatexWorks.work(master, level, 1) == LatexWorks.Step.DRYING, "wet sheet pressed early");
            BlockPos outAt = LatexWorks.cell(master, LatexWorks.OUTPUT).orElseThrow();
            level.destroyBlock(frame, true);
            h.assertFalse(level.getBlockState(controller).is(FormRegistry.MASTER.get()), "breaking the frame unforms the line");
            IItemHandler standing = level.getCapability(Capabilities.ItemHandler.BLOCK, outAt, null);
            h.assertTrue(standing != null && LatexWorks.count(standing, spec.sheet()) == racks + 1, "the output barrel stands with its sheets");
            h.succeed();
        } finally {
            for (BlockPos q : BlockPos.betweenClosed(controller.offset(b.minX() - 1, b.minY(), b.minZ() - 1),
                    controller.offset(b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1))) level.removeBlock(q, false);
        }
    }

    private static boolean isOpen(List<BlockMatcher> ms) {
        for (BlockMatcher m : ms) if (m.kind() == BlockMatcher.Kind.AIR || m.kind() == BlockMatcher.Kind.ANY) return true;
        return false;
    }

    private static void build(ServerLevel level, MultiblockPattern pattern, BlockPos controller) {
        level.setBlockAndUpdate(controller, state(pattern.keys().get(pattern.controller())));
        for (MultiblockPattern.Cell c : pattern.cells(0))
            level.setBlockAndUpdate(controller.offset(c.dx(), c.dy(), c.dz()), state(pattern.keys().get(c.key())));
    }

    private static BlockState state(List<BlockMatcher> ms) {
        if (isOpen(ms)) return Blocks.AIR.defaultBlockState();
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(ms.get(0).value())).orElse(Blocks.AIR).defaultBlockState();
    }
}
