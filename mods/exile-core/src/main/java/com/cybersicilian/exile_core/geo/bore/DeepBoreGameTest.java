package com.cybersicilian.exile_core.geo.bore;

import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile_core.multiblock.form.MeteredOutlet;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.fluids.FluidStack;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import com.cybersicilian.exile_core.multiblock.form.ProcessWork;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile.rules.units.LaserPower;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.bestiary.GemStacks;
import com.cybersicilian.exile_core.compat.ae2.BeamCharge;
import com.cybersicilian.exile_core.gametest.TestMultiblocks;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.cybersicilian.exile_core.power.beam.BeamRecipes;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The Deep Bore's done criteria (#2347): the tower built from its own file forms when its roof is struck with a
 * forming hammer; with no beam charge it cuts nothing; charged (as an Enderic Laser on the port would fill it, through
 * {@code compat/FormedBeams}), a cut of forty rolls with a hematite lens brings up rubble and raw iron into the spoil
 * barrel and spends the cut's charge; the plate shows the spoil; breaking the roof unforms it, the barrel stands with
 * its spoil and the lens drops. Cuts are run directly, as the clock is the master's. Without the definition, a forming
 * hammer, a frame block or Apotheosis's gems, the test passes as skipped. With the Oritech fork loaded it also checks
 * the beam path: the fork's {@code BeamSinks} hands the bore's port its beam (#2609).
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class DeepBoreGameTest {
    private DeepBoreGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "deep_bore", timeoutTicks = 100)
    public static void aBoreFormsCutsByLensAndUnforms(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Optional<MultiblockPattern> pattern = MultiblockTable.INSTANCE.get(DeepBore.ID).map(d -> d.pattern());
        Optional<ItemStack> hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value()));
        boolean present = pattern.isPresent() && TestMultiblocks.canBuild(pattern.get());
        ItemStack hematite = GemStacks.stack("apotheosis:core/ballast");
        if (!present || hammer.isEmpty() || hematite.isEmpty()) {
            ExileCore.LOGGER.warn("Deep Bore GameTest skipped: definition {}, a hammer, a frame block or Apotheosis's gems missing", DeepBore.ID);
            h.succeed();
            return;
        }
        MultiblockPattern p = pattern.get();
        MultiblockPattern.Bounds b = p.bounds(0);
        h.assertTrue(DeepBore.CYCLE_TICKS == 40 && DeepBore.CYCLE_TICKS % DeepBore.CHECK_TICKS == 0,
                "the stock bore cuts every two seconds");
        h.assertTrue(DeepBore.CUT_FE > 0 && DeepBore.CUT_FE <= DeepBore.CYCLE_TICKS * LaserPower.STOCK_LASER_FE_PER_TICK,
                "one stock beam sustains the bore");
        BlockPos controller = h.absolutePos(new BlockPos(1 - b.minX(), 1 - b.minY(), 1 - b.minZ()));
        try {
            TestMultiblocks.build(level, p, controller);
            BlockPos roof = controller.offset(1, 0, 0);
            Player player = h.makeMockPlayer(GameType.SURVIVAL);
            h.assertTrue(FormService.strike(level, roof, player, hammer.get()) == FormService.Outcome.FORMED, "the bore didn't form");
            if (!(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity master)) throw new AssertionError("no master at the port");

            h.assertTrue(DeepBore.cut(master, level, 1).step() == DeepBore.Step.NO_BEAM, "no beam, no cut");
            // The beam path (#2609): with the Oritech fork loaded, what its laser hands BeamSinks for the formed master
            // reaches the bore's charge through compat/FormedBeams. Then emptied, so the steps below start from nothing.
            long beamed = beam(master, DeepBore.CUT_FE);
            if (beamed >= 0) {
                h.assertTrue(beamed > 0 && BeamCharge.get(master) == beamed, "the laser's beam never reached the bore (took " + beamed + ")");
                BeamCharge.drain(master, beamed);
            }
            h.assertTrue(BeamCharge.fill(master, DeepBore.CHARGE_FE, DeepBore.CHARGE_FE) == DeepBore.CHARGE_FE, "the port holds two cuts of charge");
            h.assertTrue(BoreSpec.of(DeepBore.ID).lens(hematite).isPresent(), "a cut hematite is a lens");
            var samples = new ItemStack(Items.NETHERITE_INGOT, 2);
            var lens = BoreSpec.of(DeepBore.ID).lens(samples).orElseThrow();
            h.assertTrue(lens.isSample(samples) && lens.spoil() == Items.ANCIENT_DEBRIS, "netherite finds debris");
            DeepBore.INSTANCE.use(master, DeepBore.LENS, player, InteractionHand.MAIN_HAND, samples,
                    BlockHitResult.miss(controller.getCenter(), Direction.UP, controller));
            h.assertTrue(samples.getCount() == 2 && DeepBore.lens(master).isEmpty(), "no early sample installation");
            h.assertTrue(BeamRecipes.result(level, new ItemStack(lens.spoil())).is(Items.NETHERITE_SCRAP),
                    "the beam blasts debris into plant feed");
            DeepBore.setLens(master, samples.split(1));
            var drilled = DeepBore.cut(master, level, 80);
            h.assertTrue(drilled.items() == 80 && count(DeepBore.items(master, level), Items.ANCIENT_DEBRIS) > 0,
                    "the spoil bin receives debris, got "+drilled+" with "+DeepBore.lens(master)+
                            " and "+count(DeepBore.items(master,level),Items.ANCIENT_DEBRIS)+" debris");
            h.assertTrue(DeepBore.lens(master).is(Items.NETHERITE_INGOT) && DeepBore.lens(master).getCount() == 1,
                    "cutting retains the sample");
            BeamCharge.fill(master, DeepBore.CUT_FE, DeepBore.CHARGE_FE);
            DeepBore.setLens(master, hematite.copy());

            DeepBore.Cut cut = DeepBore.cut(master, level, 40);
            h.assertTrue(cut.step() == DeepBore.Step.CUT && cut.items() == 40, "a cut brings up forty rolls (got " + cut.items() + ")");
            IItemHandler spoil = DeepBore.items(master, level);
            h.assertTrue(spoil != null && count(spoil, Items.RAW_IRON) > 0, "the hematite lens brings up raw iron");
            h.assertTrue(count(spoil, Items.RAW_IRON) < 40, "mixed: rubble comes up too");
            var scene = ProcessWork.Job.read(master.data(), level.registryAccess());
            h.assertTrue(scene.inputs().isEmpty() && scene.outputs().stream().mapToInt(ProcessWork.Goods::units).sum() == drilled.items() + cut.items()
                    && scene.outputs().stream().filter(g -> g.sample().is(Items.RAW_IRON)).mapToInt(ProcessWork.Goods::units).sum()
                    == count(spoil, Items.RAW_IRON), "the cut carries the accepted mix and leaves the lens in place");
            var q = MachineActivity.state(master.data());
            var cuts = q.getList("cuts", Tag.TAG_COMPOUND);
            h.assertTrue(cuts.size() == 2 && cuts.getCompound(0).getInt("items") == drilled.items()
                    && "minecraft:netherite_ingot".equals(cuts.getCompound(0).getString("calibration"))
                    && cuts.getCompound(1).getInt("items") == 40
                    && "apotheosis:core/ballast".equals(cuts.getCompound(1).getString("calibration"))
                    && q.getLong("charge_used") == 2 * DeepBore.CUT_FE, "paid rolls merged across the lens switch");
            var assay = cuts.getCompound(1).getList("goods", Tag.TAG_COMPOUND);
            int iron = 0, total = 0;
            for (int i = 0; i < assay.size(); i++) {
                var part = assay.getCompound(i);
                total += part.getInt("count");
                if ("minecraft:raw_iron".equals(part.getString("item"))) iron += part.getInt("count");
            }
            h.assertTrue(total == 40 && iron == count(spoil, Items.RAW_IRON), "second cut's exact mix");
            h.assertTrue(BeamCharge.get(master) == DeepBore.CHARGE_FE - DeepBore.CUT_FE, "the cut spent its charge");

            MachinePlates.refresh(master);
            Optional<MachinePlates.Plate> plate = MachinePlates.of(master.data());
            h.assertTrue(plate.isPresent() && plate.get().gauges().get(1).share() > 0f, "the plate shows the spoil");

            var water = new FluidStack(Fluids.WATER, 500);
            var well = new FluidTank(920);
            h.assertTrue(MeteredOutlet.quote(well, water, 4, 500, 0) == 500
                    && well.getFluidAmount() == 0, "upgraded bore should fit a single whole dose, nonspending");
            var pos = DeepBore.cell(master, DeepBore.WELL).orElseThrow();
            var port = MeteredOutlet.at(master, pos, well);
            h.assertTrue(port != null && !port.pending(), "kept well missing");
            well.fill(water.copyWithAmount(800), IFluidHandler.FluidAction.EXECUTE);
            h.assertTrue(port.offer(water, true) == 120 && port.held().getAmount() == 380
                    && port.retry().isEmpty(), "the shortfall alone belongs to the kept cell");
            well.drain(500, IFluidHandler.FluidAction.EXECUTE);
            var again = MeteredOutlet.at(master, pos, well);
            h.assertTrue(again != null && again.retry().getAmount() == 380 && !port.pending()
                    && well.getFluidAmount() == 800 && again.retry().isEmpty(), "the well accepted a delivery twice");
            BlockPos spoilAt = DeepBore.cell(master, DeepBore.SPOIL).orElseThrow();
            level.destroyBlock(roof, true);
            h.assertFalse(level.getBlockState(controller).is(FormRegistry.MASTER.get()), "breaking the roof unforms the bore");
            IItemHandler standing = level.getCapability(Capabilities.ItemHandler.BLOCK, spoilAt, null);
            h.assertTrue(standing != null && count(standing, Items.RAW_IRON) > 0, "the bin stands with its spoil");
            boolean lensDropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(controller).inflate(6),
                    e -> GemStacks.gem(e.getItem()).map("apotheosis:core/ballast"::equals).orElse(false)).size() > 0;
            h.assertTrue(lensDropped, "the lens drops");
            h.succeed();
        } finally {
            for (BlockPos q : BlockPos.betweenClosed(controller.offset(b.minX() - 1, b.minY(), b.minZ() - 1),
                    controller.offset(b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1))) level.removeBlock(q, false);
            h.killAllEntitiesOfClass(ItemEntity.class);
        }
    }

    /**
     * FE the Oritech fork's {@code BeamSinks.deliver} gives {@code be}, as the Enderic Laser's fire does on a
     * laser-powered block with no energy store; -1 without the fork (called by reflection, as Core has no compile
     * dependency on it).
     */
    private static long beam(FormedMasterBlockEntity be, long fe) {
        try {
            Object took = Class.forName("rearth.oritech.api.laser.BeamSinks")
                    .getMethod("deliver", net.minecraft.world.level.block.entity.BlockEntity.class, long.class).invoke(null, be, fe);
            return took instanceof Long l ? l : 0;
        } catch (ClassNotFoundException e) {
            return -1;
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("the fork's BeamSinks has no deliver(BlockEntity, long): " + e);
        }
    }

    private static int count(IItemHandler h, Item item) {
        int n = 0;
        for (int i = 0; i < h.getSlots(); i++) if (h.getStackInSlot(i).is(item)) n += h.getStackInSlot(i).getCount();
        return n;
    }
}
