package com.cybersicilian.exile_core.power.digester;

import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.food.ExileFood;
import com.cybersicilian.exile_core.gametest.TestMultiblocks;
import com.cybersicilian.exile_core.multiblock.MultiblockTable;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The biogas digester's done criteria (#2356): the tank built from its own file forms when its shell is struck with a
 * forming hammer; rot put in the feed hatch (a real barrel) is drawn in and digested, one unit a cycle, into 250 mB of
 * methane in the dome (a real Create tank) and, after four units, one bone meal in the outlet (a real barrel); the plate
 * shows the load; breaking the shell unforms it and leaves the hatch, dome and outlet standing with what they hold,
 * and the tank's undigested load comes out as rot (#2600).
 * Cycles are run directly, as the clock is the master's. Without the definition, a forming hammer, Create's tank or
 * ChemLib's methane, the test passes as skipped.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class BiogasDigesterGameTest {
    private BiogasDigesterGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "biogas_digester", timeoutTicks = 100)
    public static void aDigesterFormsRotsAndUnforms(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Optional<MultiblockPattern> pattern = MultiblockTable.INSTANCE.get(BiogasDigester.ID).map(d -> d.pattern());
        Optional<ItemStack> hammer = BuiltInRegistries.ITEM.getTag(FormRegistry.FORMING_HAMMERS)
                .flatMap(set -> set.stream().findFirst()).map(item -> new ItemStack(item.value()));
        boolean present = pattern.isPresent() && TestMultiblocks.canBuild(pattern.get());
        if (!present || hammer.isEmpty() || DigesterFeed.Spec.of(BiogasDigester.ID).gas(1).isEmpty()) {
            ExileCore.LOGGER.warn("Biogas digester GameTest skipped: definition {}, a hammer, a frame block or the gas missing", BiogasDigester.ID);
            h.succeed();
            return;
        }
        MultiblockPattern p = pattern.get();
        MultiblockPattern.Bounds b = p.bounds(0);
        BlockPos controller = h.absolutePos(new BlockPos(2 - b.minX(), 1 - b.minY(), 2 - b.minZ()));
        try {
            TestMultiblocks.build(level, p, controller);
            BlockPos shell = controller.offset(-1, 0, 0);
            Player player = h.makeMockPlayer(GameType.SURVIVAL);
            h.assertTrue(FormService.strike(level, shell, player, hammer.get()) == FormService.Outcome.FORMED, "the tank didn't form");
            if (!(level.getBlockEntity(controller) instanceof FormedMasterBlockEntity master)) throw new AssertionError("no master at the valve");

            IItemHandler hatch = BiogasDigester.items(master, level, BiogasDigester.HATCH);
            h.assertTrue(hatch != null, "the feed hatch is a real barrel");
            h.assertTrue(ItemHandlerHelper.insertItemStacked(hatch, new ItemStack(ExileFood.ROT.get(), 8), false).isEmpty(), "rot goes in the hatch");
            h.assertTrue(ItemHandlerHelper.insertItemStacked(hatch, new ItemStack(Items.IRON_INGOT, 2), false).isEmpty(), "iron goes in the hatch too");

            float cap = BiogasDigester.loadCap(master);
            var offer = new ItemStack(ExileFood.ROT.get(), 3);
            for (float held : new float[]{cap + 4, cap - .25f}) {
                master.data().putFloat(BiogasDigester.LOAD_TAG, held);
                BiogasDigester.intake(master, level);
                h.assertTrue(BiogasDigester.feed(master, offer) == 0 && offer.getCount() == 3
                        && BiogasDigester.load(master) == held && hatch.getStackInSlot(0).getCount() == 8,
                        "shrink or fractional space consumed unaccepted feed");
            }
            h.assertTrue(BiogasDigester.fitting(8, 64, 62.75f, .5f) == 2, "only whole portions fit");
            master.data().putFloat(BiogasDigester.LOAD_TAG, 0);
            h.assertTrue(BiogasDigester.cycle(master, level, 1) == BiogasDigester.Step.DIGESTED, "a cycle digests a unit");
            IFluidHandler dome = BiogasDigester.dome(master, level);
            h.assertTrue(dome != null && dome.getFluidInTank(0).getAmount() == 250, "250 mB of methane rise into the dome");
            var update = MachineActivity.state(master.data());
            h.assertTrue(update.getInt("gas_added") == 250 && update.getInt("completed") == 1
                    && update.getInt("stored_mb") == 250 && update.getInt("sludge_items") == 0,
                    "charge, settlement and dome meter refer to the same accepted unit");
            var small = new net.neoforged.neoforge.fluids.capability.templates.FluidTank(420);
            var sample = dome.getFluidInTank(0).copyWithAmount(1);
            h.assertTrue(DigesterWork.quote(small, sample, 4, 250, 0) == 250
                    && DigesterWork.quote(small, sample, 4, 250, 80) == 420
                    && DigesterWork.quote(small, sample, 1, 250, 80) == 170
                    && small.getFluidAmount() == 0, "quote a smaller batch and credit a previous short delivery");
            h.assertTrue(Math.round(BiogasDigester.load(master)) == 7, "the tank drew the rot and digested one");
            h.assertTrue(hatch.getStackInSlot(0).isEmpty() || !hatch.getStackInSlot(0).is(ExileFood.ROT.get()), "the hatch gave up its rot");
            boolean ironLeft = false;
            for (int i = 0; i < hatch.getSlots(); i++) ironLeft |= hatch.getStackInSlot(i).is(Items.IRON_INGOT);
            h.assertTrue(ironLeft, "what won't rot stays in the hatch");

            for (int i = 0; i < 3; i++) BiogasDigester.cycle(master, level, 1);
            IItemHandler outlet = BiogasDigester.items(master, level, BiogasDigester.OUTLET);
            boolean meal = false;
            if (outlet != null) for (int i = 0; i < outlet.getSlots(); i++) meal |= outlet.getStackInSlot(i).is(Items.BONE_MEAL);
            h.assertTrue(meal, "four units of sludge leave the outlet as bone meal");

            h.assertTrue(MachineActivity.state(master.data()).getInt("sludge_items") == 1,
                    "only the accepted fourth-unit solid appears on the chute");
            MachinePlates.refresh(master);
            Optional<MachinePlates.Plate> plate = MachinePlates.of(master.data());
            h.assertTrue(plate.isPresent() && plate.get().gauges().get(0).share() > 0f, "the valve's plate shows the load");

            BlockPos domeAt = BiogasDigester.cell(master, BiogasDigester.DOME).orElseThrow();
            // Simulate residue that could not enter a blocked outlet before dismantling.
            master.data().putFloat(BiogasDigester.SLUDGE, 8);
            level.destroyBlock(shell, true);
            h.assertFalse(level.getBlockState(controller).is(FormRegistry.MASTER.get()), "breaking the shell unforms the tank");
            IFluidHandler standing = level.getCapability(Capabilities.FluidHandler.BLOCK, domeAt, null);
            h.assertTrue(standing != null && standing.getFluidInTank(0).getAmount() == 4 * 250, "the dome stands with its gas");
            int rot = level.getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(controller).inflate(3))
                    .stream().filter(e -> e.getItem().is(ExileFood.ROT.get())).mapToInt(e -> e.getItem().getCount()).sum();
            int residue = level.getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(controller).inflate(3))
                    .stream().filter(e -> e.getItem().is(Items.BONE_MEAL)).mapToInt(e -> e.getItem().getCount()).sum();
            h.assertTrue(residue == 2, "whole buffered residue must survive unforming");
            h.assertTrue(rot == 4 && rot + standing.getFluidInTank(0).getAmount()/250 == 8,
                    "eight inputs must equal four digested and four released, found " + rot);
            h.assertTrue(BiogasDigester.warmth(35) == 1 && BiogasDigester.warmth(-10) == 0.1
                    && Math.abs(BiogasDigester.warmth(17.5) - 0.5) < 1e-9, "a cold tank digests slower");
            h.succeed();
        } finally {
            for (BlockPos q : BlockPos.betweenClosed(controller.offset(b.minX() - 1, b.minY(), b.minZ() - 1),
                    controller.offset(b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1))) level.removeBlock(q, false);
            h.killAllEntitiesOfClass(ItemEntity.class);
        }
    }
}
